package uz.bydauto.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeps the offline map current from the GitHub release made by tools/offline-map. Runs only over Wi-Fi: by
 * itself on unmetered networks, once a day, and on request on any Wi-Fi. The old map stays until the new
 * file is complete and verified.
 */
final class MapUpdater {
    private static final String TAG = "MapUpdater";
    private static final String BASE = "https://github.com/jorabekyusupov/byd-auto/releases/download/offline-map/";
    private static final long CHECK_EVERY_MS = TimeUnit.DAYS.toMillis(1);
    private static final long SPACE_MARGIN = 500_000_000L;
    private static final String LAST_CHECK = "checked_at";

    private final Context context;
    private final OfflineTiles tiles;
    private final SharedPreferences preferences;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean busy = new AtomicBoolean();
    private volatile boolean closed;
    private volatile String state = "idle";
    private volatile int percent;

    MapUpdater(Context context, OfflineTiles tiles) {
        this.context = context.getApplicationContext();
        this.tiles = tiles;
        this.preferences = this.context.getSharedPreferences("map_updates", Context.MODE_PRIVATE);
        // Starting later keeps the network free while the launcher itself loads.
        worker.scheduleWithFixedDelay(this::automatic, 1, 15, TimeUnit.MINUTES);
    }

    /** {@code state}: idle, checking, downloading, updated, current, or an error name for the settings text. */
    String statusJson() {
        try {
            return new JSONObject().put("state", state).put("percent", percent).put("busy", busy.get()).toString();
        } catch (JSONException impossible) {
            return "{}";
        }
    }

    void updateNow() {
        if (busy.get()) return;
        state = "checking";
        try {
            worker.execute(() -> run(true));
        } catch (RejectedExecutionException closing) {
            state = "idle";
        }
    }

    void close() {
        closed = true;
        worker.shutdownNow();
    }

    private void automatic() {
        long since = System.currentTimeMillis() - preferences.getLong(LAST_CHECK, 0);
        // A clock set back must not stop the checks.
        if (since >= 0 && since < CHECK_EVERY_MS) return;
        if (wifi(false) != null) run(false);
    }

    private void run(boolean requested) {
        if (!busy.compareAndSet(false, true)) return;
        try {
            state = "checking";
            state = update(requested);
            if (!state.equals("noWifi")) {
                preferences.edit().putLong(LAST_CHECK, System.currentTimeMillis()).apply();
            }
        } catch (MapPackage.CorruptException | JSONException invalid) {
            Log.w(TAG, "map release rejected", invalid);
            state = "invalid";
        } catch (IOException | RuntimeException failure) {
            // No detail for the user beyond "try later"; the finished part of the download is kept.
            Log.w(TAG, "map update failed", failure);
            state = "network";
        } finally {
            busy.set(false);
        }
    }

    private String update(boolean requested) throws IOException, JSONException {
        Network network = wifi(requested);
        if (network == null) return "noWifi";
        File directory = context.getExternalFilesDir("maps");
        if (directory == null) return "noSpace";

        HttpURLConnection manifest = open(network, new URL(BASE + "map.json"));
        if (manifest.getResponseCode() == HttpURLConnection.HTTP_NOT_FOUND) return "notPublished";
        List<MapPackage.Item> wanted = new ArrayList<>();
        long total = 0;
        long missing = 0;
        for (MapPackage.Item item : MapPackage.parse(MapPackage.readText(manifest))) {
            if (!MapPackage.isNewer(item.version(), tiles.version(item.dark()))) continue;
            wanted.add(item);
            total += item.size();
            missing += Math.max(0, item.size() - part(directory, item).length());
        }
        dropStaleParts(directory, wanted);
        if (wanted.isEmpty()) return "current";
        if (directory.getUsableSpace() < missing + SPACE_MARGIN) return "noSpace";

        percent = 0;
        state = "downloading";
        long before = 0;
        for (MapPackage.Item item : wanted) {
            File part = part(directory, item);
            long base = before;
            long all = total;
            MapPackage.download(item, new URL(BASE + item.file()), part, url -> open(network, url),
                    done -> percent = (int) (100 * (base + done) / all), () -> closed);
            if (!item.version().equals(OfflineTiles.versionOf(part))) {
                MapPackage.delete(part);
                throw new MapPackage.CorruptException("not a usable map: " + item.file());
            }
            // Atomic on the same volume: readers see either the old map or the new one.
            if (!part.renameTo(new File(directory, OfflineTiles.fileName(item.dark())))) {
                throw new IOException("cannot install " + item.file());
            }
            before += item.size();
        }
        return "updated";
    }

    private static File part(File directory, MapPackage.Item item) {
        return new File(directory, item.file() + ".part");
    }

    private static void dropStaleParts(File directory, List<MapPackage.Item> wanted) throws IOException {
        File[] parts = directory.listFiles((folder, name) -> name.matches("offline-(light|dark)-[0-9-]+\\.mbtiles\\.part"));
        if (parts == null) return;
        for (File file : parts) {
            if (wanted.stream().noneMatch(item -> file.equals(part(directory, item)))) MapPackage.delete(file);
        }
    }

    private Network wifi(boolean allowMetered) {
        ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
        Network network = manager == null ? null : manager.getActiveNetwork();
        NetworkCapabilities abilities = network == null ? null : manager.getNetworkCapabilities(network);
        if (abilities == null || !abilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null;
        return allowMetered || abilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ? network : null;
    }

    /** Bound to the Wi-Fi network, so losing it stops the download instead of moving to mobile data. */
    private static HttpURLConnection open(Network network, URL url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(url);
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(30_000);
        connection.setUseCaches(false);
        connection.setRequestProperty("Accept-Encoding", "identity");
        return connection;
    }
}
