package uz.bydauto.launcher;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finding map files on a USB disk and bringing one into the launcher's folder.
 *
 * <p>On Android 10 an app usually cannot read the top of a removable disk, so the disk is listed and
 * the file copied by the UID 2000 shell. The shell connection gives up after a few seconds, far less
 * than a 470 MB copy needs, so the copy runs detached and leaves its exit code in a small file.
 */
final class MapImport {
    /** @param version build date from the file name, null when the name carries none */
    record Found(File file, boolean dark, String version, long size) {}

    private static final Pattern NAME = Pattern.compile("offline-(light|dark)(?:-(\\d{4}-\\d{2}-\\d{2}))?\\.mbtiles");
    private static final Pattern LISTED = Pattern.compile("^(\\d+) (/.+)$");
    /** Folders looked at on each disk, besides its top. */
    static final String[] FOLDERS = {"", "maps", "byd-maps", "Download", "release"};

    private MapImport() {}

    /** A map file by its name, or null: nothing else on the disk is of interest. */
    static Found describe(File file, long size) {
        Matcher name = NAME.matcher(file.getName());
        if (!name.matches() || size <= 0) return null;
        return new Found(file, name.group(1).equals("dark"), name.group(2), size);
    }

    /** Prints {@code <bytes> <path>} for every map file in the folders this launcher looks at. */
    static String listCommand(File root) {
        StringBuilder folders = new StringBuilder();
        for (String folder : FOLDERS) {
            folders.append(' ').append(ReportSaver.quote(folder.isEmpty() ? root.getPath() : new File(root, folder).getPath()));
        }
        return "for d in" + folders + "; do for f in \"$d\"/offline-*.mbtiles; do"
                + " [ -f \"$f\" ] && echo \"$(stat -c %s \"$f\") $f\"; done; done";
    }

    static List<Found> parseListing(String output) {
        List<Found> found = new ArrayList<>();
        if (output == null) return found;
        for (String line : output.split("\\R")) {
            Matcher listed = LISTED.matcher(line.trim());
            if (!listed.matches()) continue;
            Found map = describe(new File(listed.group(2)), Long.parseLong(listed.group(1)));
            if (map != null) found.add(map);
        }
        return found;
    }

    /** The files this app can see itself, for disks it is allowed to read. */
    static List<Found> listDirectly(File root) {
        List<Found> found = new ArrayList<>();
        for (String folder : FOLDERS) {
            File[] files = (folder.isEmpty() ? root : new File(root, folder)).listFiles();
            if (files == null) continue;
            for (File file : files) {
                Found map = file.isFile() ? describe(file, file.length()) : null;
                if (map != null) found.add(map);
            }
        }
        return found;
    }

    /** One file per theme: the newest dated one, or an undated one when nothing is dated. */
    static List<Found> newest(List<Found> all) {
        Found light = null;
        Found dark = null;
        for (Found map : all) {
            if (map.dark()) dark = newer(dark, map);
            else light = newer(light, map);
        }
        List<Found> chosen = new ArrayList<>();
        if (light != null) chosen.add(light);
        if (dark != null) chosen.add(dark);
        return chosen;
    }

    private static Found newer(Found current, Found candidate) {
        if (current == null) return candidate;
        if (candidate.version() == null) return current;
        return current.version() == null || candidate.version().compareTo(current.version()) > 0 ? candidate : current;
    }

    /**
     * The checksum published for {@code fileName} in a manifest lying next to it, or null when the
     * manifest is missing, unreadable or does not mention that file.
     */
    static String publishedSha256(String manifest, String fileName) {
        if (manifest == null || manifest.isEmpty()) return null;
        try {
            for (MapPackage.Item item : MapPackage.parse(manifest)) {
                if (item.file().equals(fileName)) return item.sha256();
            }
        } catch (org.json.JSONException unreadable) {
            // A stray map.json must not block a file that proves itself by opening.
        }
        return null;
    }

    /** Starts the copy and returns at once; {@code result} appears with the exit code when it ends. */
    static String copyCommand(File from, File part, File result) {
        String copy = "cp " + ReportSaver.quote(from.getPath()) + " " + ReportSaver.quote(part.getPath())
                + "; echo $? > " + ReportSaver.quote(result.getPath());
        return "if command -v nohup >/dev/null 2>&1; then NOHUP=nohup; else NOHUP=''; fi; "
                + "$NOHUP sh -c " + ReportSaver.quote(copy) + " >/dev/null 2>&1 & echo STARTED";
    }

    static void copyDirectly(File from, File part, LongConsumer progress, BooleanSupplier cancelled)
            throws IOException {
        byte[] buffer = new byte[65_536];
        long total = 0;
        try (InputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(part, false)) {
            for (int read; (read = in.read(buffer)) != -1; ) {
                if (cancelled.getAsBoolean()) throw new IOException("cancelled");
                out.write(buffer, 0, read);
                total += read;
                progress.accept(total);
            }
            out.getFD().sync();
        }
    }
}
