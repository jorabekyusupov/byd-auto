package uz.bydauto.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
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

    private WebView page;
    private NotificationManager notifications;
    private VehicleTelemetry telemetry;
    private final ExecutorService diagnostics = Executors.newSingleThreadExecutor();
    private AlertDialog diagnosticsDialog;
    private boolean diagnosticsRunning;

    @Override
    @SuppressWarnings("SetJavaScriptEnabled")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        notifications = getSystemService(NotificationManager.class);
        telemetry = new VehicleTelemetry(getApplicationContext());
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }
        page = new WebView(this);
        page.setBackgroundColor(0xff0e1318);
        page.setWebViewClient(new LauncherAssets(getAssets()));
        WebSettings settings = page.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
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
    }

    @Override
    protected void onPause() {
        telemetry.pause();
        page.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        telemetry.close();
        if (diagnosticsDialog != null) diagnosticsDialog.dismiss();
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
            showReturnNotification();
            startActivity(launch);
        } catch (ActivityNotFoundException | SecurityException error) {
            notifications.cancel(RETURN_NOTIFICATION);
            showAppError("android-auto", R.string.diauto_failed);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == NOTIFICATION_PERMISSION && !isFinishing()) openDiAuto(false);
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

    private void showAppError(String service, int message) {
        page.evaluateJavascript("showLauncherAppError(" + JSONObject.quote(service) + ","
                + JSONObject.quote(getString(message)) + ")", null);
    }

    private void showDiagnostics() {
        if (isFinishing() || isDestroyed() || diagnosticsRunning || diagnosticsDialog != null) return;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.adb_title)
                .setMessage(R.string.adb_intro)
                .setNegativeButton(R.string.adb_close, null)
                .setPositiveButton(R.string.adb_start, null)
                .create();
        dialog.setOnDismissListener(ignored -> diagnosticsDialog = null);
        diagnosticsDialog = dialog;
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            if (diagnosticsRunning) return;
            diagnosticsRunning = true;
            button.setEnabled(false);
            dialog.setMessage(getString(R.string.adb_wait));
            diagnostics.execute(() -> {
                String access = DeviceDiagnostics.report(getApplicationContext());
                runOnUiThread(() -> {
                    if (!dialog.isShowing() || isFinishing() || isDestroyed()) {
                        diagnosticsRunning = false;
                        return;
                    }
                    dialog.setMessage(access + "\n\n" + getString(R.string.adb_reading_sdk));
                    telemetry.probe(result -> {
                        diagnosticsRunning = false;
                        if (!dialog.isShowing() || isFinishing() || isDestroyed()) return;
                        dialog.setMessage(DeviceDiagnostics.withTelemetry(getApplicationContext(), access, result));
                        button.setEnabled(true);
                    });
                });
            });
        });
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
        public void showDiagnostics() {
            runOnUiThread(MainActivity.this::showDiagnostics);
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
    }
}
