package uz.bydauto.launcher;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Read-only access to the raster OpenStreetMap tiles built by tools/offline-map.
 * Files live in {@code getExternalFilesDir("maps")} as {@code offline-light.mbtiles} and
 * {@code offline-dark.mbtiles}; either one is enough. A missing or damaged file only means "no offline map".
 */
final class OfflineTiles {
    private static final String TAG = "OfflineTiles";
    private static final String UNAVAILABLE = "{\"available\":false}";
    private static final int TILE_SIZE = 256;
    static final int MAX_ZOOM = 18;
    /** Enlarging a tile more than 16 times shows nothing useful. */
    static final int MAX_OVERZOOM = 4;
    private static final Pattern PATH = Pattern.compile("(light|dark)/(\\d{1,2})/(\\d{1,6})/(\\d{1,6})");

    private final Context context;
    private final Source light = new Source(fileName(false));
    private final Source dark = new Source(fileName(true));

    OfflineTiles(Context context) {
        this.context = context.getApplicationContext();
    }

    static String fileName(boolean dark) {
        return dark ? "offline-dark.mbtiles" : "offline-light.mbtiles";
    }

    /** Build date of the installed file, or null when that theme is missing or unusable. */
    String version(boolean wantDark) {
        File directory = context.getExternalFilesDir("maps");
        Source source = wantDark ? dark : light;
        if (directory == null || !source.open(directory) || source.info == null) return null;
        return versionIn(source.info);
    }

    /** Opens a downloaded file once to prove it is a map; null when it is not. */
    static String versionOf(File file) {
        Source source = new Source(file.getName());
        try {
            return source.open(file.getParentFile()) ? versionIn(source.info) : null;
        } finally {
            source.close();
        }
    }

    private static String versionIn(String info) {
        try {
            return new JSONObject(info).getString("version");
        } catch (JSONException impossible) {
            return null;
        }
    }

    record Request(boolean dark, int z, int x, int y) {}

    /** The tile to read and the square inside it that covers the requested tile. */
    record Crop(int z, int x, int y, int left, int top, int size) {}

    /** Parses {@code theme/z/x/y}; anything else, including out-of-range numbers, is null. */
    static Request parse(String path) {
        Matcher match = PATH.matcher(path);
        if (!match.matches()) return null;
        int z = Integer.parseInt(match.group(2));
        int x = Integer.parseInt(match.group(3));
        int y = Integer.parseInt(match.group(4));
        if (z > MAX_ZOOM || x >= 1 << z || y >= 1 << z) return null;
        return new Request(match.group(1).equals("dark"), z, x, y);
    }

    /** MBTiles counts rows from the south. */
    static int tmsRow(int z, int y) {
        return (1 << z) - 1 - y;
    }

    static Crop ancestor(int z, int x, int y, int levels) {
        int size = TILE_SIZE >> levels;
        int mask = (1 << levels) - 1;
        return new Crop(z - levels, x >> levels, y >> levels, (x & mask) * size, (y & mask) * size, size);
    }

    /** Image bytes for {@code theme/z/x/y}, or null when the offline map does not cover it. */
    byte[] read(String path) {
        Request request = parse(path);
        if (request == null) return null;
        Source source = pick(request.dark());
        if (source == null) return null;
        try {
            for (int levels = 0; levels <= Math.min(MAX_OVERZOOM, request.z()); levels++) {
                Crop crop = ancestor(request.z(), request.x(), request.y(), levels);
                byte[] data = source.tile(crop.z(), crop.x(), tmsRow(crop.z(), crop.y()));
                if (data != null) return levels == 0 ? data : enlarge(data, crop);
            }
        } catch (SQLiteException | IllegalStateException failure) {
            Log.w(TAG, "tile read failed", failure);
            source.fail();
        }
        return null;
    }

    /** Coverage for the web map. Also picks up files copied while the launcher was running. */
    String infoJson() {
        Source source = pick(false);
        String info = source == null ? null : source.info;
        return info == null ? UNAVAILABLE : info;
    }

    void close() {
        light.close();
        dark.close();
    }

    private Source pick(boolean wantDark) {
        File directory = context.getExternalFilesDir("maps");
        if (directory == null) return null;
        Source first = wantDark ? dark : light;
        Source second = wantDark ? light : dark;
        if (first.open(directory)) return first;
        return second.open(directory) ? second : null;
    }

    private static byte[] enlarge(byte[] data, Crop crop) {
        Bitmap whole = BitmapFactory.decodeByteArray(data, 0, data.length);
        if (whole == null || whole.getWidth() != TILE_SIZE || whole.getHeight() != TILE_SIZE) return null;
        Bitmap tile = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(tile);
        canvas.drawBitmap(whole,
                new Rect(crop.left(), crop.top(), crop.left() + crop.size(), crop.top() + crop.size()),
                new Rect(0, 0, TILE_SIZE, TILE_SIZE), new Paint(Paint.FILTER_BITMAP_FLAG));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        tile.compress(Bitmap.CompressFormat.PNG, 100, out);
        whole.recycle();
        tile.recycle();
        return out.toByteArray();
    }

    /** Coverage JSON, or null when the metadata cannot describe a usable raster map. */
    static String describe(String bounds, String minZoom, String maxZoom, String version) {
        if (bounds == null || minZoom == null || maxZoom == null) return null;
        try {
            String[] parts = bounds.split(",");
            if (parts.length != 4) return null;
            JSONArray box = new JSONArray();
            double[] edge = new double[4];
            for (int i = 0; i < 4; i++) {
                edge[i] = Double.parseDouble(parts[i].trim());
                box.put(edge[i]);
            }
            int min = Integer.parseInt(minZoom);
            int max = Integer.parseInt(maxZoom);
            if (!(edge[0] < edge[2] && edge[1] < edge[3]) || min < 0 || min > max) return null;
            return new JSONObject().put("available", true).put("bounds", box)
                    .put("minZoom", min).put("maxZoom", max)
                    .put("version", version == null ? "" : version).toString();
        } catch (NumberFormatException | JSONException invalid) {
            return null;
        }
    }

    private static final class Source {
        private final String name;
        private SQLiteDatabase database;
        private long openedSize = -1;
        private long openedAt = -1;
        private volatile String info;

        Source(String name) {
            this.name = name;
        }

        /** Opens the file, or reopens it after it was replaced. A bad file is retried only once it changes. */
        synchronized boolean open(File directory) {
            File file = new File(directory, name);
            long size = file.length();
            long modified = file.lastModified();
            if (size == openedSize && modified == openedAt) return database != null;
            close();
            openedSize = size;
            openedAt = modified;
            if (size == 0) return false;
            try {
                // The default error handler deletes a damaged database; the owner's map file must stay.
                database = SQLiteDatabase.openDatabase(file.getPath(), null,
                        SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                        damaged -> Log.w(TAG, name + " is damaged"));
                info = describe(metadata("bounds"), metadata("minzoom"), metadata("maxzoom"), metadata("version"));
                if (info == null) fail();
            } catch (SQLiteException failure) {
                Log.w(TAG, "cannot open " + name, failure);
                fail();
            }
            return database != null;
        }

        private String metadata(String key) {
            try (Cursor cursor = database.rawQuery("SELECT value FROM metadata WHERE name = ?", new String[]{key})) {
                return cursor.moveToFirst() ? cursor.getString(0) : null;
            }
        }

        synchronized byte[] tile(int z, int x, int row) {
            if (database == null) return null;
            // Only validated integers reach the statement.
            try (Cursor cursor = database.rawQuery("SELECT tile_data FROM tiles WHERE zoom_level = " + z
                    + " AND tile_column = " + x + " AND tile_row = " + row, null)) {
                return cursor.moveToFirst() ? cursor.getBlob(0) : null;
            }
        }

        /** Closes the file but remembers it, so a damaged map is not reopened for every tile. */
        synchronized void fail() {
            if (database != null) database.close();
            database = null;
            info = null;
        }

        synchronized void close() {
            fail();
            openedSize = -1;
            openedAt = -1;
        }
    }
}
