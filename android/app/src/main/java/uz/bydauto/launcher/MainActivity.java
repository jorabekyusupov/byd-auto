package uz.bydauto.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final String DIAUTO_PACKAGE = "com.andrerinas.headunitrevived";
    private static final String BYD_HOME_PACKAGE = "com.android.launcher3";
    private static final String RETURN_CHANNEL = "diauto_return";
    private static final int RETURN_NOTIFICATION = 1;
    private static final int NOTIFICATION_PERMISSION = 2;
    private static final int LOCATION_PERMISSION = 3;
    private static final int MIC_PERMISSION = 4;

    private WebView page;
    private NotificationManager notifications;
    private VehicleTelemetry telemetry;
    private MediaBridge media;
    private AppCatalog appCatalog;
    private LocationBridge location;
    private final ExecutorService diagnostics = Executors.newSingleThreadExecutor();
    private AlertDialog diagnosticsDialog;
    private boolean diagnosticsRunning;
    private static final int REQUEST_SAVE_REPORT = 41;
    /** The report waiting for the place chosen in the system's own window. */
    private String pendingReport;
    private AlertDialog micDialog;
    private boolean micBusy;
    private AlertDialog keyDialog;

    @Override
    @SuppressWarnings("SetJavaScriptEnabled")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        notifications = getSystemService(NotificationManager.class);
        telemetry = VehicleTelemetry.shared(getApplicationContext());
        try {
            WakeService.sync(getApplicationContext());
        } catch (RuntimeException refused) {
            Log.w("AutoStart", "wake service refused", refused);
        }
        media = new MediaBridge(getApplicationContext());
        appCatalog = new AppCatalog(getApplicationContext());
        location = new LocationBridge(getApplicationContext());
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }
        page = new WebView(this);
        page.setBackgroundColor(0xff10131c);
        page.setWebViewClient(new LauncherAssets(getAssets()));
        WebSettings settings = page.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(false);
        settings.setTextZoom(100);
        page.addJavascriptInterface(new LauncherActions(), "BydLauncher");
        setContentView(page);
        showImmersiveWindow();
        page.loadUrl(LauncherAssets.HOME_URL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        notifications.cancel(RETURN_NOTIFICATION);
        page.onResume();
        telemetry.resume();
        DriveOverlayService.stop(this);
        location.resume();
    }

    @Override
    protected void onPause() {
        location.pause();
        telemetry.pause();
        page.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        telemetry.pause();
        if (diagnosticsDialog != null) diagnosticsDialog.dismiss();
        if (micDialog != null) micDialog.dismiss();
        if (keyDialog != null) keyDialog.dismiss();
        diagnostics.shutdownNow();
        page.removeJavascriptInterface("BydLauncher");
        if (page.getParent() instanceof ViewGroup parent) parent.removeView(page);
        page.destroy();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) showImmersiveWindow();
    }

    @SuppressWarnings("deprecation")
    private void showImmersiveWindow() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        page.evaluateJavascript("typeof handleLauncherBack === 'function' && handleLauncherBack()", handled -> {
            if (!"true".equals(handled) && !isFinishing() && !isDestroyed()) {
                super.onBackPressed();
            }
        });
    }

    private void openDiAuto(boolean requestNotificationPermission) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(DIAUTO_PACKAGE);
        if (launch == null) {
            showAppError("android-auto", R.string.diauto_unavailable);
            return;
        }
        if (requestNotificationPermission && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !getPreferences(MODE_PRIVATE).getBoolean("notification_prompt_shown", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("notification_prompt_shown", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION);
            return;
        }
        try {
            // Started first, so the readings carry on when this screen goes to the background.
            DriveOverlayService.start(this);
            startActivity(launch);
        } catch (ActivityNotFoundException | SecurityException | IllegalStateException error) {
            DriveOverlayService.stop(this);
            showAppError("android-auto", R.string.diauto_failed);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == NOTIFICATION_PERMISSION && !isFinishing()) openDiAuto(false);
        if (requestCode == LOCATION_PERMISSION && !isFinishing()) location.resume();
        if (requestCode == MIC_PERMISSION && micDialog != null) {
            boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) micDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            else micDialog.setMessage(getString(R.string.mic_denied));
        }
    }

    private void requestLocationPermission() {
        if (location.hasPermission()) {
            location.resume();
            return;
        }
        requestPermissions(
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                LOCATION_PERMISSION);
    }

    private void showReturnNotification() {
        if (!notifications.areNotificationsEnabled()) return;
        notifications.createNotificationChannel(new NotificationChannel(
                RETURN_CHANNEL, getString(R.string.return_channel), NotificationManager.IMPORTANCE_LOW));
        Intent home = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent returnToLauncher = PendingIntent.getActivity(this, 0, home, PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, RETURN_CHANNEL)
                .setSmallIcon(R.drawable.ic_return)
                .setContentTitle(getString(R.string.return_title))
                .setContentText(getString(R.string.return_description))
                .setContentIntent(returnToLauncher)
                .setOngoing(true)
                .build();
        notifications.notify(RETURN_NOTIFICATION, notification);
    }

    private void openBydHome() {
        Intent home = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent byd = new Intent(home).setComponent(new ComponentName(BYD_HOME_PACKAGE, BYD_HOME_PACKAGE + ".Launcher"));
        try {
            startActivity(byd);
        } catch (ActivityNotFoundException | SecurityException missingBydHome) {
            try {
                startActivity(home);
            } catch (ActivityNotFoundException | SecurityException missingSystemHome) {
                showAppError("byd", R.string.home_failed);
            }
        }
    }

    private void openMap(String query, double lat, double lon) {
        Intent launch = appCatalog.buildMapLaunchIntent(query, lat, lon);
        if (launch == null) {
            showAppError("map", R.string.map_unavailable);
            return;
        }
        try {
            showReturnNotification();
            startActivity(launch);
        } catch (ActivityNotFoundException | SecurityException error) {
            notifications.cancel(RETURN_NOTIFICATION);
            showAppError("map", R.string.map_failed);
        }
    }

    private void launchApp(String packageName) {
        Intent launch = appCatalog.buildAppLaunchIntent(packageName);
        if (launch == null) {
            Toast.makeText(this, Texts.of(this, R.string.app_launch_failed), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            showReturnNotification();
            startActivity(launch);
        } catch (ActivityNotFoundException | SecurityException error) {
            notifications.cancel(RETURN_NOTIFICATION);
            Toast.makeText(this, Texts.of(this, R.string.app_launch_failed), Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * The launcher's own ADB shell can give these two permissions, which spares the driver a
     * system screen DiLink may not even have. Where the shell is refused, {@code fallback}
     * opens that screen instead.
     */
    private void grantOverAdb(String command, java.util.function.BooleanSupplier granted, Runnable fallback) {
        if (granted.getAsBoolean()) {
            Toast.makeText(this, Texts.of(this, R.string.permission_already), Toast.LENGTH_SHORT).show();
            return;
        }
        diagnostics.execute(() -> {
            LoopbackAdb.exec(command);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (granted.getAsBoolean()) {
                    Toast.makeText(this, Texts.of(this, R.string.permission_granted), Toast.LENGTH_SHORT).show();
                    page.evaluateJavascript("typeof refreshPermissionLabels === 'function' && refreshPermissionLabels()", null);
                } else {
                    fallback.run();
                }
            });
        });
    }

    private void requestNotificationAccess() {
        grantOverAdb("cmd notification allow_listener " + getPackageName() + "/"
                        + LauncherNotificationListener.class.getName(),
                () -> LauncherNotificationListener.isEnabled(this), this::openNotificationAccessSettings);
    }

    private void openNotificationAccessSettings() {
        Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            showReturnNotification();
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException fallback) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException | SecurityException ignored) {
                notifications.cancel(RETURN_NOTIFICATION);
            }
        }
    }

    private void requestOverlayPermission() {
        grantOverAdb("appops set " + getPackageName() + " SYSTEM_ALERT_WINDOW allow",
                () -> Settings.canDrawOverlays(this), this::openOverlaySettings);
    }

    private void openOverlaySettings() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            showReturnNotification();
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException missing) {
            // DiLink may have no such screen; the settings sheet keeps saying the permission is absent.
            notifications.cancel(RETURN_NOTIFICATION);
            Toast.makeText(this, Texts.of(this, R.string.overlay_no_screen), Toast.LENGTH_LONG).show();
        }
    }

    private void showAppError(String service, int message) {
        page.evaluateJavascript("showLauncherAppError(" + JSONObject.quote(service) + ","
                + JSONObject.quote(getString(message)) + ")", null);
    }

    private void showDiagnostics() {
        if (isFinishing() || isDestroyed() || diagnosticsRunning || diagnosticsDialog != null) return;
        final String[] latestReport = {null};
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.adb_title)
                .setMessage(R.string.adb_intro)
                .setNegativeButton(R.string.adb_close, null)
                .setNeutralButton(R.string.adb_save, null)
                .setPositiveButton(R.string.adb_start, null)
                .create();
        dialog.setOnDismissListener(ignored -> diagnosticsDialog = null);
        diagnosticsDialog = dialog;
        dialog.show();
        View copyButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        copyButton.setEnabled(false);
        copyButton.setOnClickListener(ignored -> {
            String text = latestReport[0];
            if (text != null && !text.isEmpty()) askWhereToSave(text);
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            if (diagnosticsRunning) return;
            diagnosticsRunning = true;
            button.setEnabled(false);
            copyButton.setEnabled(false);
            latestReport[0] = null;
            dialog.setMessage(getString(R.string.adb_wait));
            diagnostics.execute(() -> {
                String access = DeviceDiagnostics.report(getApplicationContext());
                runOnUiThread(() -> {
                    if (!dialog.isShowing() || isFinishing() || isDestroyed()) {
                        diagnosticsRunning = false;
                        return;
                    }
                    dialog.setMessage(access + "\n\n" + getString(R.string.adb_reading_sdk));
                    telemetry.probe(probe -> {
                        String probed = DeviceDiagnostics.withTelemetry(
                                getApplicationContext(), access, probe.telemetry(),
                                probe.climateChecks(), probe.sdkProbe())
                                + "\n\n" + launcherState();
                        // The page times its own 3D car: only this head unit's GPU can say how fast it draws.
                        runOnUiThread(() -> page.evaluateJavascript("carPanel.report()", car -> diagnostics.execute(() -> {
                            String report = probed + "\n\n[3D avtomobil]\n" + javascriptText(car);
                            File saved = BydSdkProbe.export(getApplicationContext(), report);
                            String finalText = saved != null
                                    ? report + "\n\n" + getString(R.string.adb_saved_file, saved.getAbsolutePath())
                                    : report;
                            runOnUiThread(() -> {
                                diagnosticsRunning = false;
                                if (!dialog.isShowing() || isFinishing() || isDestroyed()) return;
                                latestReport[0] = finalText;
                                dialog.setMessage(finalText);
                                button.setEnabled(true);
                                copyButton.setEnabled(true);
                            });
                        })));
                    });
                });
            });
        });
    }

    /** A string as evaluateJavascript hands it back: a JSON literal, or "null" when the script failed. */
    private static String javascriptText(String literal) {
        try {
            Object value = new org.json.JSONTokener(literal == null ? "null" : literal).nextValue();
            return value instanceof String text ? text : "Sahifa javob bermadi";
        } catch (org.json.JSONException invalid) {
            return "Sahifa javob bermadi";
        }
    }

    /** What the launcher itself holds, so one file answers "what did it see" without a second visit. */
    private String launcherState() {
        boolean hasFix = false;
        try {
            hasFix = new JSONObject(location.snapshotJson()).optBoolean("hasFix", false);
        } catch (org.json.JSONException ignored) {
            // Reported as no fix.
        }
        File files = getExternalFilesDir(null);
        String version = "?";
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = info.versionName + " (" + info.getLongVersionCode() + ")";
        } catch (PackageManager.NameNotFoundException impossible) {
            // The launcher is running, so its package exists.
        }
        return DeviceDiagnostics.launcherState(version,
                Build.MANUFACTURER + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE
                        + " (API " + Build.VERSION.SDK_INT + ") · " + String.join(",", Build.SUPPORTED_ABIS),
                files != null ? files.getUsableSpace() : -1,
                LauncherNotificationListener.isEnabled(this), hasFix,
                new String[][]{
                        {"Telemetriya", telemetry.snapshot()}, {"Holat", telemetry.statusSnapshot()},
                        {"Iqlim", telemetry.climateSnapshot()}, {"Diagnostika xulosasi", telemetry.healthSnapshot()},
                        {"Safarlar", telemetry.tripsSnapshot()}, {"Jurnal", telemetry.journalSnapshot()},
                        {"DiAuto ustidagi panel", DriveOverlayService.stateJson(this)},
                        {"Media sessiyalar", media.sessionsReport()},
                        {"Avtomatik ishga tushish", AutoStart.stateJson(this)},
                        {"Til", Texts.language(this)},
                        {"O‘qish vaqtlari", telemetry.pollTimings()},
                });
    }

    private void askWhereToSave(String text) {
        if (isFinishing() || isDestroyed()) return;
        java.util.List<ReportSaver.Target> targets = ReportSaver.targets(this);
        String[] labels = new String[targets.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = targets.get(i).label();
        new AlertDialog.Builder(this)
                .setTitle(R.string.report_where)
                .setItems(labels, (ignored, which) -> saveReport(targets.get(which), text))
                .setNegativeButton(R.string.adb_close, null)
                .show();
    }

    private void saveReport(ReportSaver.Target target, String text) {
        String name = ReportSaver.fileName(System.currentTimeMillis());
        switch (target.kind()) {
            case CLIPBOARD -> {
                ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("BYD Launcher", text));
                    Toast.makeText(this, Texts.of(this, R.string.adb_copied), Toast.LENGTH_SHORT).show();
                }
            }
            case PICKER -> {
                pendingReport = text;
                try {
                    startActivityForResult(ReportSaver.pickerIntent(name), REQUEST_SAVE_REPORT);
                } catch (ActivityNotFoundException missing) {
                    pendingReport = null;
                    showSaved(new ReportSaver.Saved(null, false));
                }
            }
            case DOWNLOADS, DISK -> {
                Toast.makeText(this, Texts.of(this, R.string.report_saving), Toast.LENGTH_SHORT).show();
                diagnostics.execute(() -> {
                    ReportSaver.Saved saved = target.kind() == ReportSaver.Kind.DISK
                            ? ReportSaver.toDisk(target, name, text)
                            : ReportSaver.toDownloads(getApplicationContext(), name, text);
                    runOnUiThread(() -> showSaved(saved));
                });
            }
        }
    }

    private void showSaved(ReportSaver.Saved saved) {
        if (isFinishing() || isDestroyed()) return;
        String message = saved.path() == null ? getString(R.string.report_failed)
                : getString(saved.inAppFolder() ? R.string.report_saved_app_folder : R.string.report_saved, saved.path());
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton(android.R.string.ok, null).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SAVE_REPORT) return;
        String text = pendingReport;
        pendingReport = null;
        if (resultCode != RESULT_OK || data == null || data.getData() == null || text == null) return;
        android.net.Uri uri = data.getData();
        diagnostics.execute(() -> {
            boolean written = ReportSaver.write(getContentResolver(), uri, text);
            String shown = uri.getLastPathSegment() != null ? uri.getLastPathSegment() : uri.toString();
            runOnUiThread(() -> showSaved(new ReportSaver.Saved(written ? shown : null, false)));
        });
    }

    private void showKeyTest() {
        if (isFinishing() || isDestroyed() || keyDialog != null) return;
        WheelKeyLog log = new WheelKeyLog();
        String intro = getString(R.string.keys_intro);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.keys_title)
                .setMessage(intro)
                .setNegativeButton(R.string.adb_close, null)
                .create();
        dialog.setOnDismissListener(ignored -> keyDialog = null);
        // Nothing is consumed: the test must also show what the system does with the same press.
        dialog.setOnKeyListener((ignored, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK) return false;
            boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
            if (!down && event.getAction() != KeyEvent.ACTION_UP) return false;
            if (log.key(keyCode, KeyEvent.keyCodeToString(keyCode), event.getScanCode(), down,
                    event.getRepeatCount(), event.getEventTime())) {
                Log.i("WheelKeys", (down ? "down " : "up ") + keyCode + " scan " + event.getScanCode());
                dialog.setMessage(intro + "\n\n" + log.text());
            }
            return false;
        });
        keyDialog = dialog;
        dialog.show();
        View decor = dialog.getWindow() != null ? dialog.getWindow().getDecorView() : null;
        if (decor != null) {
            boolean[] focused = {true};
            decor.getViewTreeObserver().addOnWindowFocusChangeListener(hasFocus -> {
                if (hasFocus == focused[0] || !dialog.isShowing()) return;
                focused[0] = hasFocus;
                log.note(getString(hasFocus ? R.string.keys_focus_back : R.string.keys_focus_lost));
                dialog.setMessage(intro + "\n\n" + log.text());
            });
        }
    }

    private void showMicTest() {
        if (isFinishing() || isDestroyed() || micDialog != null) return;
        final short[][] recorded = {null};
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.mic_title)
                .setMessage(R.string.mic_intro)
                .setNegativeButton(R.string.adb_close, null)
                .setNeutralButton(R.string.mic_play, null)
                .setPositiveButton(R.string.mic_start, null)
                .create();
        dialog.setOnDismissListener(ignored -> micDialog = null);
        micDialog = dialog;
        dialog.show();
        View play = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        View start = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        play.setEnabled(false);
        start.setOnClickListener(ignored -> {
            if (micBusy) return;
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_PERMISSION);
                return;
            }
            micBusy = true;
            start.setEnabled(false);
            play.setEnabled(false);
            recorded[0] = null;
            dialog.setMessage(getString(R.string.mic_recording));
            diagnostics.execute(() -> {
                MicTest.Recording result = MicTest.record();
                String text = micReport(result);
                Log.i("MicTest", text.replace('\n', ' '));
                runOnUiThread(() -> {
                    micBusy = false;
                    if (!dialog.isShowing()) return;
                    recorded[0] = result.samples();
                    dialog.setMessage(text);
                    start.setEnabled(true);
                    play.setEnabled(result.samples() != null);
                });
            });
        });
        play.setOnClickListener(ignored -> {
            short[] samples = recorded[0];
            if (micBusy || samples == null) return;
            micBusy = true;
            start.setEnabled(false);
            play.setEnabled(false);
            dialog.setTitle(R.string.mic_playing);
            diagnostics.execute(() -> {
                boolean played = MicTest.play(samples);
                runOnUiThread(() -> {
                    micBusy = false;
                    if (!dialog.isShowing()) return;
                    dialog.setTitle(R.string.mic_title);
                    if (!played) Toast.makeText(this, Texts.of(this, R.string.mic_play_failed), Toast.LENGTH_SHORT).show();
                    start.setEnabled(true);
                    play.setEnabled(true);
                });
            });
        });
    }

    private String micReport(MicTest.Recording result) {
        if (result.samples() == null) return getString(R.string.mic_failed, result.source());
        MicTest.Level level = result.level();
        int verdict = switch (level.verdict()) {
            case SILENT -> R.string.mic_silent;
            case QUIET -> R.string.mic_quiet;
            case CLIPPED -> R.string.mic_clipped;
            case GOOD -> R.string.mic_good;
        };
        return getString(R.string.mic_result, result.source(), level.peakPercent(), level.rmsText(),
                getString(verdict));
    }

    private void commandClimate(Function<BydClimate, BydClimate.CommandResult> command) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            telemetry.commandClimate(command, result -> {
                if (isFinishing() || isDestroyed()) return;
                page.evaluateJavascript("window.finishClimateCommand(" + JSONObject.quote(result.name()) + ")", null);
            });
        });
    }

    private void commandVehicle(Function<BydVehicleControl, BydClimate.CommandResult> command) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            telemetry.commandVehicle(command, result -> {
                if (isFinishing() || isDestroyed()) return;
                page.evaluateJavascript("window.finishVehicleCommand(" + JSONObject.quote(result.name()) + ")", null);
            });
        });
    }

    private final class LauncherActions {
        @JavascriptInterface
        public String vehicleTelemetry() {
            return telemetry.snapshot();
        }

        @JavascriptInterface
        public String vehicleClimate() {
            return telemetry.climateSnapshot();
        }

        @JavascriptInterface
        public String vehicleStatus() {
            return telemetry.statusSnapshot();
        }

        @JavascriptInterface
        public String vehicleHealth() {
            return telemetry.healthSnapshot();
        }

        @JavascriptInterface
        public String vehicleTrips() {
            return telemetry.tripsSnapshot();
        }

        @JavascriptInterface
        public String vehicleJournal() {
            return telemetry.journalSnapshot();
        }

        @JavascriptInterface
        public boolean resetTrip(int slot) {
            return telemetry.resetTrip(slot);
        }

        @JavascriptInterface
        public void setClimatePower(boolean on) {
            commandClimate(climate -> climate.setPower(on));
        }

        @JavascriptInterface
        public void stepClimateTemperature(int step) {
            commandClimate(climate -> climate.stepTemperature(step));
        }

        @JavascriptInterface
        public void setSeatClimate(int position, boolean heat, int level) {
            commandClimate(climate -> climate.setSeat(position, heat, level));
        }

        @JavascriptInterface
        public void setClimateWindLevel(int level) {
            commandClimate(climate -> climate.setWindLevel(level));
        }

        @JavascriptInterface
        public void setClimateWindMode(String mode) {
            commandClimate(climate -> climate.setWindMode(mode));
        }

        @JavascriptInterface
        public void setClimateCycleMode(String mode) {
            commandClimate(climate -> climate.setCycleMode(mode));
        }

        @JavascriptInterface
        public void setClimateDefrost(int area, boolean on) {
            commandClimate(climate -> climate.setDefrost(area, on));
        }

        @JavascriptInterface
        public void setClimateSync(boolean synced) {
            commandClimate(climate -> climate.setSync(synced));
        }

        @JavascriptInterface
        public void setVehicleRegen(String mode) {
            commandVehicle(control -> control.setEnergyFeedback(mode));
        }

        @JavascriptInterface
        public void setVehicleChargeLimit(int pct) {
            commandVehicle(control -> control.setChargeLimit(pct));
        }

        @JavascriptInterface
        public void showDiagnostics() {
            runOnUiThread(MainActivity.this::showDiagnostics);
        }

        @JavascriptInterface
        public void showMicTest() {
            runOnUiThread(MainActivity.this::showMicTest);
        }

        @JavascriptInterface
        public void showKeyTest() {
            runOnUiThread(MainActivity.this::showKeyTest);
        }

        @JavascriptInterface
        public void openDiAuto() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) MainActivity.this.openDiAuto(true);
            });
        }

        @JavascriptInterface
        public void openBydHome() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) MainActivity.this.openBydHome();
            });
        }

        @JavascriptInterface
        public String autoStartState() {
            return AutoStart.stateJson(getApplicationContext());
        }

        @JavascriptInterface
        public void setAutoStart(boolean enabled) {
            AutoStart.setEnabled(getApplicationContext(), enabled);
            try {
                WakeService.sync(getApplicationContext());
            } catch (RuntimeException refused) {
                Log.w("AutoStart", "wake service refused", refused);
            }
        }

        @JavascriptInterface
        public void setLanguage(String code) {
            Texts.setLanguage(getApplicationContext(), code);
        }

        @JavascriptInterface
        public String overlayState() {
            return DriveOverlayService.stateJson(getApplicationContext());
        }

        @JavascriptInterface
        public void setOverlayEnabled(boolean enabled) {
            DriveOverlayService.setEnabled(getApplicationContext(), enabled);
        }

        @JavascriptInterface
        public void requestOverlayPermission() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) MainActivity.this.requestOverlayPermission();
            });
        }

        @JavascriptInterface
        public String mediaSnapshot() {
            return media.snapshot();
        }

        @JavascriptInterface
        public boolean mediaControl(String action, long seekMs) {
            return media.control(action, seekMs);
        }

        @JavascriptInterface
        public String locationSnapshot() {
            return location.snapshotJson();
        }

        @JavascriptInterface
        public void requestLocationPermission() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) MainActivity.this.requestLocationPermission();
            });
        }

        @JavascriptInterface
        public String installedApps() {
            return appCatalog.snapshotJson();
        }

        @JavascriptInterface
        public void openMap(String query, double lat, double lon) {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    MainActivity.this.openMap(query, lat, lon);
                }
            });
        }

        @JavascriptInterface
        public void launchApp(String packageName) {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) MainActivity.this.launchApp(packageName);
            });
        }

        @JavascriptInterface
        public void openNotificationAccessSettings() {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    MainActivity.this.requestNotificationAccess();
                }
            });
        }
    }
}
