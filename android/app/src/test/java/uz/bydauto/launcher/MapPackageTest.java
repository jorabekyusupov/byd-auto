package uz.bydauto.launcher;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import org.json.JSONException;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class MapPackageTest {
    private static final String SHA = "a".repeat(64);
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private final byte[] map = new byte[300_000];
    private final List<String> ranges = new CopyOnWriteArrayList<>();
    private ServerSocket server;
    private volatile boolean honourRange = true;
    private volatile int sendAtMost = Integer.MAX_VALUE;
    private File part;

    @Before
    public void startServer() throws IOException {
        new Random(7).nextBytes(map);
        part = new File(folder.getRoot(), "map.part");
        server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread thread = new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket socket = server.accept()) {
                    serve(socket);
                } catch (IOException closed) {
                    // The test ended or the client hung up.
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    @After
    public void stopServer() throws IOException {
        server.close();
    }

    private void serve(Socket socket) throws IOException {
        InputStream in = socket.getInputStream();
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        while (!head.toString("US-ASCII").endsWith("\r\n\r\n")) {
            int next = in.read();
            if (next < 0) return;
            head.write(next);
        }
        int from = 0;
        for (String line : head.toString("US-ASCII").split("\r\n")) {
            if (line.startsWith("Range: ")) {
                ranges.add(line.substring(7));
                if (honourRange) from = Integer.parseInt(line.replaceAll("\\D", ""));
            }
        }
        String status = from > 0 ? "206 Partial Content\r\nContent-Range: bytes " + from + "-" + (map.length - 1)
                + "/" + map.length : "200 OK";
        socket.getOutputStream().write(("HTTP/1.1 " + status + "\r\nConnection: close\r\nContent-Length: "
                + (map.length - from) + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        socket.getOutputStream().write(map, from, Math.min(sendAtMost, map.length - from));
        socket.getOutputStream().flush();
    }

    private MapPackage.Item item(byte[] expected) throws Exception {
        StringBuilder hash = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(expected)) hash.append(String.format("%02x", b));
        return new MapPackage.Item(false, "2027-01-01", "offline-light-2027-01-01.mbtiles", expected.length, hash.toString());
    }

    private void download(MapPackage.Item item) throws IOException {
        URL url = new URL("http://127.0.0.1:" + server.getLocalPort() + "/map");
        MapPackage.download(item, url, part, u -> (HttpURLConnection) u.openConnection(), done -> {}, () -> false);
    }

    @Test
    public void downloadsWholeFile() throws Exception {
        download(item(map));
        assertArrayEquals(map, Files.readAllBytes(part.toPath()));
    }

    @Test
    public void continuesAfterInterruption() throws Exception {
        sendAtMost = 100_000;
        assertThrows(IOException.class, () -> download(item(map)));
        long kept = part.length();
        assertTrue(kept > 0 && kept <= 100_000);
        sendAtMost = Integer.MAX_VALUE;
        download(item(map));
        assertEquals(List.of("bytes=" + kept + "-"), ranges);
        assertArrayEquals(map, Files.readAllBytes(part.toPath()));
    }

    @Test
    public void restartsWhenServerIgnoresRange() throws Exception {
        Files.write(part.toPath(), new byte[1000]);
        honourRange = false;
        download(item(map));
        assertArrayEquals(map, Files.readAllBytes(part.toPath()));
    }

    @Test
    public void wrongBytesAreDeleted() throws Exception {
        byte[] other = map.clone();
        other[5]++;
        assertThrows(MapPackage.CorruptException.class, () -> download(item(other)));
        assertFalse(part.exists());
    }

    @Test
    public void finishedPartNeedsNoNetwork() throws Exception {
        Files.write(part.toPath(), map);
        server.close();
        download(item(map));
        assertEquals(map.length, part.length());
    }

    @Test
    public void cancelKeepsThePart() throws Exception {
        URL url = new URL("http://127.0.0.1:" + server.getLocalPort() + "/map");
        assertThrows(IOException.class, () -> MapPackage.download(item(map), url, part,
                u -> (HttpURLConnection) u.openConnection(), done -> {}, () -> part.length() > 0));
        assertTrue(part.length() > 0);
    }

    @Test
    public void bundledMapIsCopiedAndVerified() throws Exception {
        MapPackage.unpack(item(map), new java.io.ByteArrayInputStream(map), part, done -> {}, () -> false);
        assertArrayEquals(map, java.nio.file.Files.readAllBytes(part.toPath()));
    }

    @Test
    public void damagedBundledMapIsDeleted() throws Exception {
        byte[] other = map.clone();
        other[10]++;
        assertThrows(MapPackage.CorruptException.class, () -> MapPackage.unpack(item(map),
                new java.io.ByteArrayInputStream(other), part, done -> {}, () -> false));
        assertThrows(MapPackage.CorruptException.class, () -> MapPackage.unpack(item(map),
                new java.io.ByteArrayInputStream(map, 0, 1000), part, done -> {}, () -> false));
        org.junit.Assert.assertFalse(part.exists());
    }

    private static String manifest(String theme, String version, String file, long size, String sha) {
        return "{\"files\":[{\"theme\":\"" + theme + "\",\"version\":\"" + version + "\",\"file\":\"" + file
                + "\",\"size\":" + size + ",\"sha256\":\"" + sha + "\"}]}";
    }

    @Test
    public void readsManifest() throws Exception {
        MapPackage.Item item = MapPackage.parse(
                manifest("dark", "2027-01-01", "offline-dark-2027-01-01.mbtiles", 42, SHA)).get(0);
        assertTrue(item.dark());
        assertEquals(42, item.size());
    }

    @Test
    public void rejectsUnexpectedManifest() {
        String good = "offline-dark-2027-01-01.mbtiles";
        for (String bad : new String[]{"{\"files\":[]}", "[]", "<html>",
                manifest("dark", "2027-01-01", "../../evil", 42, SHA),
                manifest("dark", "2027-01-01", "https://example.com/x.mbtiles", 42, SHA),
                manifest("light", "2027-01-01", good, 42, SHA), manifest("dark", "latest", good, 42, SHA),
                manifest("dark", "2027-01-01", good, 0, SHA), manifest("dark", "2027-01-01", good, 42, "abc")}) {
            assertThrows(bad, JSONException.class, () -> MapPackage.parse(bad));
        }
    }

    @Test
    public void onlyNewerMapsAreInstalled() {
        assertTrue(MapPackage.isNewer("2027-01-01", "2026-12-22"));
        assertTrue(MapPackage.isNewer("2027-01-01", null));
        assertTrue(MapPackage.isNewer("2027-01-01", ""));
        assertFalse(MapPackage.isNewer("2026-12-22", "2026-12-22"));
        assertFalse(MapPackage.isNewer("2026-11-01", "2026-12-22"));
    }
}
