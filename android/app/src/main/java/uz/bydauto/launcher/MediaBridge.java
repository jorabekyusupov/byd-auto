package uz.bydauto.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.util.Base64;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * Live Android MediaSession reader and transport controller for whatever plays on
 * DiLink 3.0 (Android 10): the phone over DiAuto, the radio, Bluetooth or a local player.
 *
 * <p>Uses {@link MediaSessionManager#getActiveSessions(ComponentName)} when Notification
 * Access is granted to {@link LauncherNotificationListener}. If Notification Access is not
 * yet granted, transport controls still fall back cleanly to standard
 * {@link AudioManager#dispatchMediaKeyEvent(KeyEvent)} so Play/Pause/Next/Prev work immediately.
 */
final class MediaBridge {
    private static final int ART_MAX_PX = 128;
    private static final int ART_JPEG_QUALITY = 72;

    private final Context appContext;
    private final MediaSessionManager sessionManager;
    private final AudioManager audioManager;
    private final PackageManager packageManager;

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
                // DiAuto does not share track details unless its own setting is on.
                title = playing ? "Telefondan ijro" : "Android Auto";
                artist = playing
                        ? "Qo‘shiq nomi uchun DiAuto’da «AA now playing on media session» ni yoqing"
                        : "Pauzada";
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

    /** Every media session the system lists, for the diagnostic report. */
    String sessionsReport() {
        JSONObject root = new JSONObject();
        try {
            boolean granted = LauncherNotificationListener.isEnabled(appContext);
            root.put("permissionGranted", granted);
            org.json.JSONArray list = new org.json.JSONArray();
            if (granted && sessionManager != null) {
                try {
                    for (MediaController c : sessionManager.getActiveSessions(
                            LauncherNotificationListener.componentName(appContext))) {
                        MediaMetadata meta = c.getMetadata();
                        PlaybackState pb = c.getPlaybackState();
                        String title = metaString(meta, MediaMetadata.METADATA_KEY_TITLE);
                        String artist = metaString(meta, MediaMetadata.METADATA_KEY_ARTIST);
                        boolean playing = pb != null && (pb.getState() == PlaybackState.STATE_PLAYING
                                || pb.getState() == PlaybackState.STATE_BUFFERING);
                        int rank = rankSession(c.getPackageName(), playing, title, artist);
                        list.put(new JSONObject()
                                .put("package", c.getPackageName())
                                .put("state", decodePlaybackState(pb != null ? pb.getState() : PlaybackState.STATE_NONE))
                                .put("title", title != null ? title : "")
                                .put("artist", artist != null ? artist : "")
                                .put("rank", rank == RANK_IGNORE ? "e’tiborsiz" : String.valueOf(rank)));
                    }
                } catch (SecurityException denied) {
                    root.put("error", "SecurityException");
                }
            }
            root.put("sessions", list);
        } catch (JSONException impossible) {
            return "{}";
        }
        return root.toString();
    }

    private void dispatchMediaKey(int keyCode) {
        long now = SystemClock.uptimeMillis();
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
        dispatchMediaKey(keyCode);
        return true;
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
     * Orders media sessions for the home screen; lower wins, {@link #RANK_IGNORE} is skipped.
     *
     * <p>DiAuto (the phone over Android Auto) comes first while it plays, then any other playing
     * player. A paused DiAuto session still wins over other paused players once it carries a real
     * track, which it does only with DiAuto's "AA now playing on media session" setting enabled.
     * DiAuto's stopped placeholder session ("Android Auto") comes last, so the transport buttons
     * still reach the phone; empty system sessions such as BYD MediaCenter are ignored.
     */
    static int rankSession(String pkg, boolean playing, String title, String artist) {
        boolean diAuto = AppCatalog.DIAUTO.equals(pkg);
        boolean hasTrack = title != null && !title.isEmpty()
                || artist != null && !artist.isEmpty();
        if (diAuto) {
            if (playing) return 0;
            if (hasTrack && !DIAUTO_PLACEHOLDER_TITLE.equals(title)) return 2;
            return 4;
        }
        if (playing) return 1;
        return hasTrack ? 3 : RANK_IGNORE;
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
