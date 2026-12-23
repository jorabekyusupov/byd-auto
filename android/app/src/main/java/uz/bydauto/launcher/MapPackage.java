package uz.bydauto.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.regex.Pattern;

/** The published map release: reading its manifest and downloading one file so that it can be resumed. */
final class MapPackage {
    static final Pattern VERSION = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
    private static final long MAX_SIZE = 2_000_000_000L;
    private static final int MANIFEST_LIMIT = 16_384;

    private MapPackage() {}

    record Item(boolean dark, String version, String file, long size, String sha256) {}

    /** The downloaded bytes are not the published ones; trying to resume would not help. */
    static final class CorruptException extends IOException {
        CorruptException(String message) {
            super(message);
        }
    }

    interface Opener {
        HttpURLConnection open(URL url) throws IOException;
    }

    /** Accepts only names this app builds itself, so the manifest cannot choose a path or address. */
    static List<Item> parse(String json) throws JSONException {
        JSONArray files = new JSONObject(json).getJSONArray("files");
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < files.length(); i++) {
            JSONObject entry = files.getJSONObject(i);
            String theme = entry.getString("theme");
            String version = entry.getString("version");
            String file = entry.getString("file");
            String sha256 = entry.getString("sha256");
            long size = entry.getLong("size");
            if (!(theme.equals("light") || theme.equals("dark")) || !VERSION.matcher(version).matches()
                    || !file.equals("offline-" + theme + "-" + version + ".mbtiles")
                    || !SHA256.matcher(sha256).matches() || size <= 0 || size > MAX_SIZE) {
                throw new JSONException("invalid map entry");
            }
            items.add(new Item(theme.equals("dark"), version, file, size, sha256));
        }
        if (items.isEmpty()) throw new JSONException("no map files");
        return items;
    }

    /** Versions are ISO dates, so they compare as text. An unknown installed version is always older. */
    static boolean isNewer(String published, String installed) {
        return installed == null || !VERSION.matcher(installed).matches() || published.compareTo(installed) > 0;
    }

    static String readText(HttpURLConnection connection) throws IOException {
        try {
            return readText(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    /** Reads a manifest and closes the stream. */
    static String readText(InputStream source) throws IOException {
        try (InputStream in = source) {
            ByteArrayOutputStream text = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int read; (read = in.read(buffer)) != -1; ) {
                text.write(buffer, 0, read);
                if (text.size() > MANIFEST_LIMIT) throw new IOException("manifest too large");
            }
            return new String(text.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Leaves the complete, checksum-verified file in {@code part}. An interrupted download stays there and
     * continues from the same byte next time.
     */
    static void download(Item item, URL url, File part, Opener opener, LongConsumer progress,
            BooleanSupplier cancelled) throws IOException {
        if (part.length() > item.size()) delete(part);
        MessageDigest digest = sha256();
        long have = part.length();
        if (have > 0) {
            try (InputStream in = new FileInputStream(part)) {
                pump(in, null, digest, 0, item.size(), ignored -> {}, cancelled);
            }
        }
        if (have < item.size()) {
            HttpURLConnection connection = opener.open(url);
            try {
                if (have > 0) connection.setRequestProperty("Range", "bytes=" + have + "-");
                int status = connection.getResponseCode();
                boolean resumed = status == HttpURLConnection.HTTP_PARTIAL
                        && String.valueOf(connection.getHeaderField("Content-Range")).startsWith("bytes " + have + "-");
                if (!resumed && status != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + status);
                if (!resumed) {
                    have = 0;
                    digest.reset();
                }
                try (InputStream in = connection.getInputStream();
                        FileOutputStream out = new FileOutputStream(part, resumed)) {
                    have = pump(in, out, digest, have, item.size(), progress, cancelled);
                    out.getFD().sync();
                }
            } finally {
                connection.disconnect();
            }
        }
        if (have < item.size()) throw new IOException("connection closed early");
        if (!hex(digest.digest()).equals(item.sha256())) {
            delete(part);
            throw new CorruptException("checksum mismatch");
        }
    }

    /** Copies a map shipped inside the APK into {@code part} and verifies it like a download. */
    static void unpack(Item item, InputStream source, File part, LongConsumer progress,
            BooleanSupplier cancelled) throws IOException {
        MessageDigest digest = sha256();
        long have;
        try (InputStream in = source; FileOutputStream out = new FileOutputStream(part, false)) {
            have = pump(in, out, digest, 0, item.size(), progress, cancelled);
            out.getFD().sync();
        }
        if (have != item.size() || !hex(digest.digest()).equals(item.sha256())) {
            delete(part);
            throw new CorruptException("bundled map does not match its manifest");
        }
    }

    private static long pump(InputStream in, FileOutputStream out, MessageDigest digest, long total, long limit,
            LongConsumer progress, BooleanSupplier cancelled) throws IOException {
        byte[] buffer = new byte[65_536];
        for (int read; (read = in.read(buffer)) != -1; ) {
            if (cancelled.getAsBoolean()) throw new IOException("cancelled");
            total += read;
            if (total > limit) throw new CorruptException("longer than published");
            if (out != null) out.write(buffer, 0, read);
            digest.update(buffer, 0, read);
            progress.accept(total);
        }
        return total;
    }

    /** Checksum of a whole file, in the form the manifest uses. */
    static String sha256Of(File file, BooleanSupplier cancelled) throws IOException {
        MessageDigest digest = sha256();
        try (InputStream in = new FileInputStream(file)) {
            pump(in, null, digest, 0, Long.MAX_VALUE, ignored -> {}, cancelled);
        }
        return hex(digest.digest());
    }

    static void delete(File file) throws IOException {
        if (file.exists() && !file.delete()) throw new IOException("cannot delete " + file.getName());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (byte value : bytes) text.append(Character.forDigit(value >> 4 & 15, 16)).append(Character.forDigit(value & 15, 16));
        return text.toString();
    }
}
