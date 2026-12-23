package uz.bydauto.launcher;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.MediaStore;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Where the diagnostic report can be written, and the writing itself.
 *
 * <p>The head unit may ship without Android's own "save as" window, and an app cannot write to the
 * top of a USB stick on Android 10. So the places are listed here: Downloads through MediaStore, and
 * every removable disk, where the UID 2000 shell copies the file to the top folder. If that copy is
 * refused the report still lands in the launcher's own folder on the same disk.
 */
final class ReportSaver {
    enum Kind { PICKER, DOWNLOADS, DISK, CLIPBOARD }

    /** @param root top folder of a removable disk, null for the other kinds */
    record Target(Kind kind, String label, File root, File appDir) {}

    /** @param path where the file is, null when nothing was written */
    record Saved(String path, boolean inAppFolder) {}

    private static final String TAG = "ReportSaver";
    private static final String MIME = "text/plain";

    private ReportSaver() {}

    static String fileName(long nowMs) {
        return "byd-launcher-hisobot-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(new Date(nowMs))
                + ".txt";
    }

    static Intent pickerIntent(String fileName) {
        return new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(MIME).putExtra(Intent.EXTRA_TITLE, fileName);
    }

    static List<Target> targets(Context context) {
        List<Target> found = new ArrayList<>();
        StorageManager storage = context.getSystemService(StorageManager.class);
        for (File dir : context.getExternalFilesDirs(null)) {
            if (dir == null || !Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(dir))) continue;
            StorageVolume volume = storage != null ? storage.getStorageVolume(dir) : null;
            if (volume == null || !volume.isRemovable()) continue;
            File root = volumeRoot(dir);
            if (root == null) continue;
            String name = volume.getDescription(context);
            found.add(new Target(Kind.DISK, context.getString(R.string.report_disk,
                    name != null && !name.isEmpty() ? name : root.getName()), root, dir));
        }
        found.add(new Target(Kind.DOWNLOADS, context.getString(R.string.report_downloads), null, null));
        if (pickerIntent("x.txt").resolveActivity(context.getPackageManager()) != null) {
            found.add(new Target(Kind.PICKER, context.getString(R.string.report_picker), null, null));
        }
        found.add(new Target(Kind.CLIPBOARD, context.getString(R.string.report_clipboard), null, null));
        return found;
    }

    /** {@code /storage/XXXX-XXXX} for {@code /storage/XXXX-XXXX/Android/data/<package>/files}. */
    static File volumeRoot(File appDir) {
        String path = appDir.getAbsolutePath();
        int cut = path.indexOf("/Android/data/");
        return cut > 0 ? new File(path.substring(0, cut)) : null;
    }

    static Saved toDownloads(Context context, String fileName, String text) {
        ContentValues row = new ContentValues();
        row.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        row.put(MediaStore.MediaColumns.MIME_TYPE, MIME);
        row.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        ContentResolver resolver = context.getContentResolver();
        try {
            Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, row);
            if (uri == null || !write(resolver, uri, text)) return new Saved(null, false);
            return new Saved(Environment.DIRECTORY_DOWNLOADS + "/" + fileName, false);
        } catch (RuntimeException refused) {
            Log.w(TAG, "Downloads refused the report", refused);
            return new Saved(null, false);
        }
    }

    static boolean write(ContentResolver resolver, Uri uri, String text) {
        try (OutputStream out = resolver.openOutputStream(uri)) {
            if (out == null) return false;
            out.write(text.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException | RuntimeException failure) {
            Log.w(TAG, "Report was not written", failure);
            return false;
        }
    }

    /** Runs off the main thread: the shell copy waits for the loopback ADB connection. */
    static Saved toDisk(Target target, String fileName, String text) {
        File local = new File(target.appDir(), fileName);
        try {
            Files.write(local.toPath(), text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            Log.w(TAG, "Disk refused the report", failure);
            return new Saved(null, false);
        }
        File top = new File(target.root(), fileName);
        LoopbackAdb.Result copy = LoopbackAdb.exec(copyCommand(local, top));
        boolean copied = copy.status() == LoopbackAdb.Status.CONNECTED && copy.details() != null
                && copy.details().contains("SAVED_OK");
        if (!copied) return new Saved(local.getAbsolutePath(), true);
        // The copy in the launcher's folder is only a stepping stone.
        if (!local.delete()) Log.d(TAG, "Left a second copy at " + local);
        return new Saved(top.getAbsolutePath(), false);
    }

    static String copyCommand(File from, File to) {
        return "cp " + quote(from.getAbsolutePath()) + " " + quote(to.getAbsolutePath())
                + " && [ -s " + quote(to.getAbsolutePath()) + " ] && sync && echo SAVED_OK";
    }

    /** Single quotes stop the shell from reading anything in a disk's name as a command. */
    static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }
}
