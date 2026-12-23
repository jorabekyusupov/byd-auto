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
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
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
    private static final long UNPACK_MARGIN = 100_000_000L;
    private static final String BUNDLED = "maps/";
    private static final long COPY_STALL_MS = 60_000L;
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
        // The map shipped inside the APK needs no network; unpack it before any update check.
        worker.execute(this::unpackBundled);
        // Starting later keeps the network free while the launcher itself loads.
        worker.scheduleWithFixedDelay(this::automatic, 1, 15, TimeUnit.MINUTES);
    }

    /**
     * {@code state}: idle, checking, downloading, unpacking, importing, updated, current, or an error name for the
     * settings text.
     */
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

    /** Map files on the connected USB disks, newest per theme. Slow: call it off the main thread. */
    List<MapImport.Found> findOnDisks() {
        List<MapImport.Found> all = new ArrayList<>();
        for (File root : removableRoots()) {
            List<MapImport.Found> seen = MapImport.listDirectly(root);
            if (seen.isEmpty()) {
                LoopbackAdb.Result listing = LoopbackAdb.exec(MapImport.listCommand(root));
                if (listing.status() == LoopbackAdb.Status.CONNECTED) seen = MapImport.parseListing(listing.details());
            }
            all.addAll(seen);
        }
        return MapImport.newest(all);
    }

    private List<File> removableRoots() {
        List<File> roots = new ArrayList<>();
        android.os.storage.StorageManager storage = context.getSystemService(android.os.storage.StorageManager.class);
        for (File dir : context.getExternalFilesDirs(null)) {
            if (dir == null || storage == null) continue;
            android.os.storage.StorageVolume volume = storage.getStorageVolume(dir);
            File root = ReportSaver.volumeRoot(dir);
            if (volume != null && volume.isRemovable() && root != null) roots.add(root);
        }
        return roots;
    }

    void importFromDisk(List<MapImport.Found> maps) {
        if (maps.isEmpty() || !busy.compareAndSet(false, true)) return;
        percent = 0;
        state = "importing";
        try {
            worker.execute(() -> {
                try {
                    state = importAll(maps);
                } catch (MapPackage.CorruptException invalid) {
                    Log.w(TAG, "imported map rejected", invalid);
                    state = "invalid";
                } catch (IOException | RuntimeException failure) {
                    Log.w(TAG, "map import failed", failure);
                    state = "importFailed";
                } finally {
                    busy.set(false);
                }
            });
        } catch (RejectedExecutionException closing) {
            busy.set(false);
            state = "idle";
        }
    }

    private String importAll(List<MapImport.Found> maps) throws IOException {
        File directory = context.getExternalFilesDir("maps");
        if (directory == null) return "noSpace";
        long total = 0;
        for (MapImport.Found map : maps) total += map.size();
        long before = 0;
        for (MapImport.Found map : maps) {
            if (directory.getUsableSpace() < map.size() + UNPACK_MARGIN) return "noSpace";
            File part = new File(directory, "import-" + (map.dark() ? "dark" : "light") + ".mbtiles.part");
            MapPackage.delete(part);
            long base = before;
            long all = total;
            copy(map, part, done -> percent = (int) Math.min(99, 100 * (base + done) / all));
            String published = MapImport.publishedSha256(manifestNextTo(map.file()), map.file().getName());
            boolean intact = part.length() == map.size()
                    && (published == null || published.equals(MapPackage.sha256Of(part, () -> closed)));
            if (!intact || OfflineTiles.versionOf(part) == null) {
                MapPackage.delete(part);
                throw new MapPackage.CorruptException("not a usable map: " + map.file().getName());
            }
            // The user chose this file, so it replaces the installed one even when it is older.
            if (!part.renameTo(new File(directory, OfflineTiles.fileName(map.dark())))) {
                throw new IOException("cannot install " + map.file().getName());
            }
            before += map.size();
        }
        percent = 100;
        return "updated";
    }

    private static String manifestNextTo(File map) {
        File manifest = new File(map.getParentFile(), "map.json");
        try {
            if (manifest.canRead()) return MapPackage.readText(new java.io.FileInputStream(manifest));
        } catch (IOException unreadable) {
            return null;
        }
        LoopbackAdb.Result shown = LoopbackAdb.exec("head -c 16384 " + ReportSaver.quote(manifest.getPath()));
        return shown.status() == LoopbackAdb.Status.CONNECTED ? shown.details() : null;
    }

    /** For the diagnostic report: what is installed and what the USB disks offer. */
    String filesReport() {
        StringBuilder text = new StringBuilder();
        File directory = context.getExternalFilesDir("maps");
        File[] installed = directory == null ? null : directory.listFiles();
        if (installed == null || installed.length == 0) text.append("O‘rnatilgan · yo‘q\n");
        else for (File file : installed) {
            text.append("O‘rnatilgan · ").append(file.getName()).append(" · ").append(file.length() / 1_000_000).append(" MB\n");
        }
        List<File> roots = removableRoots();
        text.append("USB disklar · ").append(roots.isEmpty() ? "ulanmagan" : roots.toString()).append('\n');
        for (MapImport.Found map : findOnDisks()) {
            text.append("Fleshkada · ").append(map.file().getPath()).append(" · ").append(map.size() / 1_000_000)
                    .append(" MB · o‘qish: ").append(map.file().canRead() ? "to‘g‘ridan-to‘g‘ri" : "shell orqali").append('\n');
        }
        return text.toString().trim();
    }

    private void copy(MapImport.Found map, File part, java.util.function.LongConsumer progress) throws IOException {
        if (map.file().canRead()) {
            MapImport.copyDirectly(map.file(), part, progress, () -> closed);
            return;
        }
        File result = new File(part.getPath() + ".rc");
        MapPackage.delete(result);
        LoopbackAdb.Result started = LoopbackAdb.exec(MapImport.copyCommand(map.file(), part, result));
        if (started.status() != LoopbackAdb.Status.CONNECTED || !String.valueOf(started.details()).contains("STARTED")) {
            throw new IOException("shell copy did not start");
        }
        long seen = -1;
        long stalledSince = System.currentTimeMillis();
        try {
            while (!result.exists()) {
                if (closed) throw new IOException("cancelled");
                long size = part.length();
                if (size != seen) {
                    seen = size;
                    stalledSince = System.currentTimeMillis();
                    progress.accept(size);
                } else if (System.currentTimeMillis() - stalledSince > COPY_STALL_MS) {
                    throw new IOException("shell copy stalled");
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("cancelled");
                }
            }
            String code = new String(java.nio.file.Files.readAllBytes(result.toPath()),
                    java.nio.charset.StandardCharsets.UTF_8).trim();
            if (!code.equals("0")) throw new IOException("shell copy failed: " + code);
        } finally {
            MapPackage.delete(result);
        }
    }

    void close() {
        closed = true;
        worker.shutdownNow();
    }

    /**
     * Installs the map files built into this APK when they are newer than the installed ones. The copy is
     * needed because SQLite cannot open a file inside the APK.
     */
    private void unpackBundled() {
        if (!busy.compareAndSet(false, true)) return;
        try {
            String result = unpack();
            if (result != null) state = result;
        } catch (MapPackage.CorruptException | JSONException invalid) {
            Log.w(TAG, "bundled map rejected", invalid);
            state = "invalid";
        } catch (IOException | RuntimeException failure) {
            Log.w(TAG, "bundled map not installed", failure);
            state = "unpackFailed";
        } finally {
            busy.set(false);
        }
    }

    /** Null when this APK carries no map or the installed one is not older. */
    private String unpack() throws IOException, JSONException {
        InputStream bundled;
        try {
            bundled = context.getAssets().open(BUNDLED + "map.json");
        } catch (FileNotFoundException none) {
            return null;
        }
        String manifest = MapPackage.readText(bundled);
        File directory = context.getExternalFilesDir("maps");
        if (directory == null) return "noSpace";
        List<MapPackage.Item> wanted = new ArrayList<>();
        long total = 0;
        for (MapPackage.Item item : MapPackage.parse(manifest)) {
            if (!MapPackage.isNewer(item.version(), tiles.version(item.dark()))) continue;
            wanted.add(item);
            total += item.size();
        }
        if (wanted.isEmpty()) return null;
        dropStaleParts(directory, List.of());
        percent = 0;
        state = "unpacking";
        long before = 0;
        for (MapPackage.Item item : wanted) {
            // One file at a time: the old map of this theme is replaced right after its copy.
            if (directory.getUsableSpace() < item.size() + UNPACK_MARGIN) return "noSpace";
            File part = part(directory, item);
            long base = before;
            long all = total;
            MapPackage.unpack(item, context.getAssets().open(BUNDLED + item.file()), part,
                    done -> percent = (int) (100 * (base + done) / all), () -> closed);
            install(directory, item, part);
            before += item.size();
        }
        return "updated";
    }

    private static void install(File directory, MapPackage.Item item, File part) throws IOException {
        if (!item.version().equals(OfflineTiles.versionOf(part))) {
            MapPackage.delete(part);
            throw new MapPackage.CorruptException("not a usable map: " + item.file());
        }
        // Atomic on the same volume: readers see either the old map or the new one.
        if (!part.renameTo(new File(directory, OfflineTiles.fileName(item.dark())))) {
            throw new IOException("cannot install " + item.file());
        }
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
            install(directory, item, part);
            before += item.size();
        }
        return "updated";
    }

    private static File part(File directory, MapPackage.Item item) {
        return new File(directory, item.file() + ".part");
    }

    private static void dropStaleParts(File directory, List<MapPackage.Item> wanted) throws IOException {
        File[] parts = directory.listFiles((folder, name) -> name.matches("(offline-(light|dark)-[0-9-]+|import-(light|dark))\\.mbtiles\\.part(\\.rc)?"));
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
