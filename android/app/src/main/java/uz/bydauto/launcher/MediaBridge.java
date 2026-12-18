package uz.bydauto.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.media.MediaBrowserService;
import android.util.Base64;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * Live Android MediaSession reader and transport controller for Yandex Music and
 * any other active media player on DiLink 3.0 (Android 10).
 *
 * <p>Uses {@link MediaSessionManager#getActiveSessions(ComponentName)} when Notification
 * Access is granted to {@link LauncherNotificationListener}. If Notification Access is not
 * yet granted, transport controls still fall back cleanly to standard
 * {@link AudioManager#dispatchMediaKeyEvent(KeyEvent)} so Play/Pause/Next/Prev work immediately.
 */
final class MediaBridge {
    static final String YANDEX_MUSIC_PACKAGE = "ru.yandex.music";
    private static final int ART_MAX_PX = 128;
    private static final int ART_JPEG_QUALITY = 72;

    private final Context appContext;
    private final MediaSessionManager sessionManager;
    private final AudioManager audioManager;
    private final PackageManager packageManager;

    private static final long BROWSER_CONNECT_TIMEOUT_MS = 4_000L;
    private static final long PLAY_CONFIRM_TIMEOUT_MS = 3_500L;
    private static final long PLAY_POLL_MS = 250L;

    /** Result of {@link #playInBackground}: true once the player reports PLAYING/BUFFERING. */
    interface PlayResult {
        void done(boolean playing);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaBrowser browser;
    private int playAttempt;

    private String cachedArtKey = "";
    private String cachedArtDataUrl = "";

    MediaBridge(Context context) {
        this.appContext = context.getApplicationContext();
        this.sessionManager = appContext.getSystemService(MediaSessionManager.class);
        this.audioManager = appContext.getSystemService(AudioManager.class);
        this.packageManager = appContext.getPackageManager();
    }

    String snapshot() {
        boolean permissionGranted = LauncherNotificationListener.isEnabled(appContext);
        JSONObject root = new JSONObject();
        try {
            root.put("permissionGranted", permissionGranted);
            MediaController controller = permissionGranted ? selectActiveController() : null;
            if (controller == null) {
                root.put("active", false);
                root.put("playing", false);
                root.put("state", "none");
                return root.toString();
            }

            String pkg = controller.getPackageName();
            MediaMetadata meta = controller.getMetadata();
            PlaybackState pb = controller.getPlaybackState();

            String title = firstNonEmpty(
                    metaString(meta, MediaMetadata.METADATA_KEY_TITLE),
                    metaString(meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
            String artist = firstNonEmpty(
                    metaString(meta, MediaMetadata.METADATA_KEY_ARTIST),
                    metaString(meta, MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
                    metaString(meta, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE));
            String album = metaString(meta, MediaMetadata.METADATA_KEY_ALBUM);
            long durationMs = meta != null ? Math.max(0L, meta.getLong(MediaMetadata.METADATA_KEY_DURATION)) : 0L;

            int rawState = pb != null ? pb.getState() : PlaybackState.STATE_NONE;
            boolean playing = rawState == PlaybackState.STATE_PLAYING;
            long actions = pb != null ? pb.getActions() : 0L;
            long positionMs = interpolatePositionMs(pb, durationMs, SystemClock.elapsedRealtime());

            if (AppCatalog.DIAUTO.equals(pkg) && (title == null || DIAUTO_PLACEHOLDER_TITLE.equals(title))) {
                // DiAuto plays from the phone but does not share track details.
                title = "Telefondan ijro";
                artist = "Qo‘shiq nomi uchun DiAuto’da «AA now playing on media session» ni yoqing";
            }

            root.put("active", true);
            root.put("packageName", pkg != null ? pkg : "");
            root.put("appLabel", resolveAppLabel(pkg));
            root.put("title", title != null ? title : "");
            root.put("artist", artist != null ? artist : "");
            root.put("album", album != null ? album : "");
            root.put("playing", playing);
            root.put("state", decodePlaybackState(rawState));
            root.put("positionSec", (int) (positionMs / 1000L));
            root.put("durationSec", (int) (durationMs / 1000L));
            root.put("canSeek", durationMs > 0 && (actions & PlaybackState.ACTION_SEEK_TO) != 0);
            root.put("canSkipNext", (actions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0);
            root.put("canSkipPrev", (actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0);

            String artUrl = encodeTrackArt(pkg, title, artist, album, meta);
            if (!artUrl.isEmpty()) {
                root.put("artDataUrl", artUrl);
            }
            return root.toString();
        } catch (JSONException impossible) {
            return "{\"permissionGranted\":false,\"active\":false,\"playing\":false,\"state\":\"none\"}";
        }
    }

    /**
     * Starts playback in {@code pkg} without bringing its UI to the front.
     *
     * <p>First connects to the player's {@link MediaBrowserService} (the same entry point
     * Android Auto uses), which starts the player's service and hands back its session token,
     * then calls {@code play()}. If the player refuses the browser connection, an explicit
     * {@code MEDIA_BUTTON} broadcast to its receiver is tried. The callback runs on the main
     * thread exactly once; {@code false} means playback could not be confirmed.
     */
    void playInBackground(String pkg, PlayResult result) {
        main.post(() -> {
            int attempt = ++playAttempt;
            disconnectBrowser();
            PlayResult once = new PlayResult() {
                private boolean delivered;

                @Override
                public void done(boolean playing) {
                    if (delivered || attempt != playAttempt) return;
                    delivered = true;
                    result.done(playing);
                }
            };
            ComponentName service = findBrowserService(pkg);
            if (service == null) {
                playWithMediaButton(pkg, once);
                return;
            }
            MediaBrowser[] holder = new MediaBrowser[1];
            Runnable timeout = () -> {
                if (browser == holder[0]) disconnectBrowser();
                playWithMediaButton(pkg, once);
            };
            holder[0] = new MediaBrowser(appContext, service, new MediaBrowser.ConnectionCallback() {
                @Override
                public void onConnected() {
                    main.removeCallbacks(timeout);
                    if (attempt != playAttempt) return;
                    try {
                        MediaController controller = new MediaController(appContext, holder[0].getSessionToken());
                        if (isPlaying(controller)) {
                            once.done(true);
                            return;
                        }
                        controller.getTransportControls().play();
                        awaitPlaying(() -> isPlaying(controller), attempt, playing -> {
                            if (playing) once.done(true);
                            else playWithMediaButton(pkg, once);
                        });
                    } catch (RuntimeException failed) {
                        playWithMediaButton(pkg, once);
                    }
                }

                @Override
                public void onConnectionFailed() {
                    main.removeCallbacks(timeout);
                    if (browser == holder[0]) browser = null;
                    playWithMediaButton(pkg, once);
                }

                @Override
                public void onConnectionSuspended() {
                    if (browser == holder[0]) browser = null;
                }
            }, null);
            browser = holder[0];
            main.postDelayed(timeout, BROWSER_CONNECT_TIMEOUT_MS);
            try {
                holder[0].connect();
            } catch (RuntimeException failed) {
                main.removeCallbacks(timeout);
                browser = null;
                playWithMediaButton(pkg, once);
            }
        });
    }

    private void playWithMediaButton(String pkg, PlayResult result) {
        int attempt = playAttempt;
        long now = SystemClock.uptimeMillis();
        ComponentName receiver = findMediaButtonReceiver(pkg);
        if (receiver != null) {
            for (int action : new int[] {KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
                Intent intent = new Intent(Intent.ACTION_MEDIA_BUTTON)
                        .setComponent(receiver)
                        .putExtra(Intent.EXTRA_KEY_EVENT,
                                new KeyEvent(now, now, action, KeyEvent.KEYCODE_MEDIA_PLAY, 0));
                try {
                    appContext.sendBroadcast(intent);
                } catch (RuntimeException ignored) {
                    // Confirmation below reports the failure.
                }
            }
        }
        if (!LauncherNotificationListener.isEnabled(appContext)) {
            // Without session access the result cannot be verified.
            result.done(false);
            return;
        }
        awaitPlaying(() -> isPlaying(findController(pkg)), attempt, result);
    }

    private interface PlayingCheck {
        boolean playing();
    }

    private void awaitPlaying(PlayingCheck check, int attempt, PlayResult result) {
        long deadline = SystemClock.uptimeMillis() + PLAY_CONFIRM_TIMEOUT_MS;
        Runnable poll = new Runnable() {
            @Override
            public void run() {
                if (attempt != playAttempt) return;
                boolean playing;
                try {
                    playing = check.playing();
                } catch (RuntimeException failed) {
                    playing = false;
                }
                if (playing) {
                    result.done(true);
                } else if (SystemClock.uptimeMillis() >= deadline) {
                    result.done(false);
                } else {
                    main.postDelayed(this, PLAY_POLL_MS);
                }
            }
        };
        main.postDelayed(poll, PLAY_POLL_MS);
    }

    private static boolean isPlaying(MediaController controller) {
        if (controller == null) return false;
        PlaybackState pb = controller.getPlaybackState();
        if (pb == null) return false;
        int state = pb.getState();
        return state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
                || state == PlaybackState.STATE_CONNECTING;
    }

    private MediaController findController(String pkg) {
        if (sessionManager == null) return null;
        try {
            List<MediaController> sessions = sessionManager.getActiveSessions(
                    LauncherNotificationListener.componentName(appContext));
            if (sessions == null) return null;
            for (MediaController c : sessions) {
                if (c != null && pkg.equals(c.getPackageName())) return c;
            }
        } catch (SecurityException denied) {
            return null;
        }
        return null;
    }

    private ComponentName findBrowserService(String pkg) {
        Intent query = new Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg);
        List<ResolveInfo> found = packageManager.queryIntentServices(query, 0);
        if (found == null || found.isEmpty() || found.get(0).serviceInfo == null) return null;
        return new ComponentName(pkg, found.get(0).serviceInfo.name);
    }

    private ComponentName findMediaButtonReceiver(String pkg) {
        Intent query = new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg);
        List<ResolveInfo> found = packageManager.queryBroadcastReceivers(query, 0);
        if (found == null || found.isEmpty() || found.get(0).activityInfo == null) return null;
        return new ComponentName(pkg, found.get(0).activityInfo.name);
    }

    private void disconnectBrowser() {
        MediaBrowser current = browser;
        browser = null;
        if (current != null) {
            try {
                current.disconnect();
            } catch (RuntimeException ignored) {
                // Already gone.
            }
        }
    }

    void close() {
        main.post(() -> {
            playAttempt++;
            disconnectBrowser();
        });
    }

    boolean hasActiveController() {
        return LauncherNotificationListener.isEnabled(appContext) && selectActiveController() != null;
    }

    void dispatchMediaKey(int keyCode, String targetPackage) {
        long now = SystemClock.uptimeMillis();
        if (targetPackage != null && !targetPackage.isEmpty()) {
            Intent down = new Intent(Intent.ACTION_MEDIA_BUTTON)
                    .setPackage(targetPackage)
                    .putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
            Intent up = new Intent(Intent.ACTION_MEDIA_BUTTON)
                    .setPackage(targetPackage)
                    .putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
            try {
                appContext.sendBroadcast(down);
                appContext.sendBroadcast(up);
            } catch (RuntimeException ignored) {
                // Fall through to AudioManager dispatch.
            }
        }
        if (audioManager != null) {
            audioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
            audioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
        }
    }

    boolean control(String action, long seekMs) {
        if (action == null) return false;
        MediaController controller = LauncherNotificationListener.isEnabled(appContext)
                ? selectActiveController() : null;
        if (controller != null) {
            MediaController.TransportControls controls = controller.getTransportControls();
            PlaybackState pb = controller.getPlaybackState();
            boolean isPlaying = pb != null && pb.getState() == PlaybackState.STATE_PLAYING;
            return switch (action) {
                case "toggle" -> {
                    if (isPlaying) controls.pause();
                    else controls.play();
                    yield true;
                }
                case "play" -> { controls.play(); yield true; }
                case "pause" -> { controls.pause(); yield true; }
                case "next" -> { controls.skipToNext(); yield true; }
                case "previous" -> { controls.skipToPrevious(); yield true; }
                case "seek" -> {
                    if (seekMs >= 0) {
                        controls.seekTo(seekMs);
                        yield true;
                    }
                    yield false;
                }
                default -> false;
            };
        }

        // Standard Android media key fallback works even before Notification Access is enabled.
        int keyCode = switch (action) {
            case "toggle" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            case "play" -> KeyEvent.KEYCODE_MEDIA_PLAY;
            case "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE;
            case "next" -> KeyEvent.KEYCODE_MEDIA_NEXT;
            case "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            default -> -1;
        };
        if (keyCode < 0) return false;
        dispatchMediaKey(keyCode, YANDEX_MUSIC_PACKAGE);
        return true;
    }

    String activePackageName() {
        if (!LauncherNotificationListener.isEnabled(appContext)) return null;
        MediaController controller = selectActiveController();
        return controller != null ? controller.getPackageName() : null;
    }

    private MediaController selectActiveController() {
        if (sessionManager == null) return null;
        List<MediaController> sessions;
        try {
            sessions = sessionManager.getActiveSessions(LauncherNotificationListener.componentName(appContext));
        } catch (SecurityException denied) {
            return null;
        }
        if (sessions == null || sessions.isEmpty()) return null;

        MediaController best = null;
        int bestRank = RANK_IGNORE;
        for (MediaController c : sessions) {
            if (c == null) continue;
            PlaybackState pb = c.getPlaybackState();
            boolean isPlaying = pb != null && (pb.getState() == PlaybackState.STATE_PLAYING
                    || pb.getState() == PlaybackState.STATE_BUFFERING);
            MediaMetadata meta = c.getMetadata();
            String title = meta == null ? null : firstNonEmpty(
                    metaString(meta, MediaMetadata.METADATA_KEY_TITLE),
                    metaString(meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
            String artist = meta == null ? null : metaString(meta, MediaMetadata.METADATA_KEY_ARTIST);
            int rank = rankSession(c.getPackageName(), isPlaying, title, artist);
            if (rank < bestRank) {
                best = c;
                bestRank = rank;
            }
        }
        return best;
    }

    static final int RANK_IGNORE = Integer.MAX_VALUE;

    /**
     * Orders media sessions for the Launcher card; lower wins, {@link #RANK_IGNORE} is skipped.
     *
     * <p>DiAuto (the phone over Android Auto) comes first while it plays, then local Yandex
     * Music. A paused DiAuto session still wins over idle players once it carries a real track,
     * which it does only with DiAuto's "AA now playing on media session" setting enabled.
     * DiAuto keeps an idle placeholder session ("Android Auto") before the first connection;
     * that one, and empty system sessions such as BYD MediaCenter, are ignored.
     */
    static int rankSession(String pkg, boolean playing, String title, String artist) {
        boolean diAuto = AppCatalog.DIAUTO.equals(pkg);
        boolean yandex = YANDEX_MUSIC_PACKAGE.equals(pkg);
        boolean hasTrack = title != null && !title.isEmpty()
                || artist != null && !artist.isEmpty();
        if (diAuto) {
            if (playing) return 0;
            if (hasTrack && !DIAUTO_PLACEHOLDER_TITLE.equals(title)) return 2;
            return RANK_IGNORE;
        }
        if (yandex) return playing ? 1 : 4;
        if (playing) return 3;
        return hasTrack ? 5 : RANK_IGNORE;
    }

    /** Title DiAuto puts on its session when no phone track metadata is available. */
    static final String DIAUTO_PLACEHOLDER_TITLE = "Android Auto";

    static long interpolatePositionMs(PlaybackState pb, long durationMs, long nowElapsedMs) {
        if (pb == null) return 0L;
        long pos = pb.getPosition();
        if (pos < 0L) return 0L;
        if (pb.getState() == PlaybackState.STATE_PLAYING && pb.getLastPositionUpdateTime() > 0L) {
            long delta = Math.max(0L, nowElapsedMs - pb.getLastPositionUpdateTime());
            float speed = pb.getPlaybackSpeed();
            if (!Float.isFinite(speed) || speed <= 0f) speed = 1f;
            pos += (long) (delta * speed);
        }
        if (durationMs > 0L && pos > durationMs) return durationMs;
        return pos;
    }

    static String decodePlaybackState(int state) {
        return switch (state) {
            case PlaybackState.STATE_PLAYING -> "playing";
            case PlaybackState.STATE_PAUSED -> "paused";
            case PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> "buffering";
            case PlaybackState.STATE_STOPPED -> "stopped";
            default -> "none";
        };
    }

    private String resolveAppLabel(String packageName) {
        if (packageName == null || packageName.isEmpty()) return "Musiqa";
        if (YANDEX_MUSIC_PACKAGE.equals(packageName)) return "Yandex Music";
        if (AppCatalog.DIAUTO.equals(packageName)) return "DiAuto · Telefon";
        try {
            ApplicationInfo info = packageManager.getApplicationInfo(packageName, 0);
            CharSequence label = packageManager.getApplicationLabel(info);
            if (label != null && label.length() > 0) return label.toString();
        } catch (PackageManager.NameNotFoundException ignored) {
            // Fall through to package name.
        }
        return packageName;
    }

    private synchronized String encodeTrackArt(String pkg, String title, String artist,
                                               String album, MediaMetadata meta) {
        if (meta == null) return "";
        String key = (pkg != null ? pkg : "") + "|" + (title != null ? title : "")
                + "|" + (artist != null ? artist : "") + "|" + (album != null ? album : "");
        if (key.equals(cachedArtKey)) return cachedArtDataUrl;

        Bitmap bitmap = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (bitmap == null) bitmap = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (bitmap == null) bitmap = meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (bitmap == null || bitmap.isRecycled() || bitmap.getWidth() <= 0 || bitmap.getHeight() <= 0) {
            cachedArtKey = key;
            cachedArtDataUrl = "";
            return "";
        }

        Bitmap scaled = scaleDown(bitmap, ART_MAX_PX);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!scaled.compress(Bitmap.CompressFormat.JPEG, ART_JPEG_QUALITY, out)) {
                return "";
            }
            String url = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            cachedArtKey = key;
            cachedArtDataUrl = url;
            return url;
        } finally {
            if (scaled != bitmap) scaled.recycle();
        }
    }

    private static Bitmap scaleDown(Bitmap src, int maxDim) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxDim && h <= maxDim) return src;
        float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
        int nw = Math.max(1, Math.round(w * ratio));
        int nh = Math.max(1, Math.round(h * ratio));
        return Bitmap.createScaledBitmap(src, nw, nh, true);
    }

    private static String metaString(MediaMetadata meta, String key) {
        if (meta == null) return null;
        CharSequence value = meta.getText(key);
        if (value == null) return null;
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.isEmpty()) return v;
        }
        return null;
    }
}
