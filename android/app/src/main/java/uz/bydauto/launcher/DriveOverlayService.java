package uz.bydauto.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Runs while DiAuto is in front. It keeps the car's values being read, so trips driven with
 * Android Auto on the screen are still counted, and draws a thin bar over DiAuto with the speed,
 * the charge, an open door and a way back to the home screen. DiAuto itself is not changed; its
 * "Custom Margin" setting leaves the bar's height free at the bottom of the picture.
 */
public final class DriveOverlayService extends Service {
    static final String CHANNEL = "diauto_return";
    static final int NOTIFICATION = 1;
    private static final String TAG = "DriveOverlay";
    private static final String PREFS = "drive_overlay";
    private static final String ENABLED = "enabled";
    private static final int BAR_HEIGHT_DP = 56;
    private static final long TICK_MS = 1_000;
    private static final int TEXT = 0xfff2f5fa;
    private static final int MUTED = 0xff9aa6b8;
    private static final int WARN = 0xffffc857;

    private static volatile boolean running;
    private static volatile String barState = "ko‘rsatilmagan";
    /** Where the bar last sat on the screen, to compare with the margin set in DiAuto. */
    private static volatile String barPlace = "";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private VehicleTelemetry telemetry;
    private WindowManager windows;
    private View bar;
    private TextView speed;
    private TextView gear;
    private TextView charge;
    private TextView range;
    private TextView alert;

    static void start(Context context) {
        context.startForegroundService(new Intent(context, DriveOverlayService.class));
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, DriveOverlayService.class));
    }

    static boolean enabled(Context context) {
        return prefs(context).getBoolean(ENABLED, true);
    }

    static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(ENABLED, enabled).apply();
    }

    static int barHeightPx(Context context) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, BAR_HEIGHT_DP,
                context.getResources().getDisplayMetrics()));
    }

    /** For the settings sheet and the diagnostic report. */
    static String stateJson(Context context) {
        try {
            return new JSONObject()
                    .put("enabled", enabled(context))
                    .put("permission", Settings.canDrawOverlays(context))
                    .put("heightPx", barHeightPx(context))
                    .put("serviceRunning", running)
                    .put("bar", barState)
                    .put("barOnScreen", barPlace)
                    .toString();
        } catch (JSONException impossible) {
            return "{}";
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        startForeground(NOTIFICATION, returnNotification());
        telemetry = VehicleTelemetry.shared(this);
        telemetry.keepInBackground(true);
        showBar();
        main.post(tick);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (bar == null) showBar();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        main.removeCallbacks(tick);
        hideBar("yopilgan");
        if (telemetry != null) telemetry.keepInBackground(false);
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification returnNotification() {
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(
                CHANNEL, getString(R.string.return_channel), NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_return)
                .setContentTitle(Texts.of(this, R.string.return_title))
                .setContentText(Texts.of(this, R.string.return_description))
                .setContentIntent(PendingIntent.getActivity(this, 0, homeIntent(), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build();
    }

    private Intent homeIntent() {
        return new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    private void showBar() {
        if (!enabled(this)) {
            barState = "sozlamada o‘chirilgan";
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            barState = "ruxsat berilmagan";
            return;
        }
        windows = getSystemService(WindowManager.class);
        View view = buildBar();
        WindowManager.LayoutParams place = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, barHeightPx(this),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        place.gravity = Gravity.BOTTOM;
        try {
            windows.addView(view, place);
            bar = view;
            barState = "ko‘rsatilgan";
        } catch (RuntimeException refused) {
            // Some head units grant the permission and still refuse the window.
            Log.w(TAG, "overlay refused", refused);
            barState = "tizim rad etdi: " + refused.getClass().getSimpleName();
        }
    }

    private void hideBar(String state) {
        if (bar != null) {
            try {
                windows.removeView(bar);
            } catch (RuntimeException gone) {
                // Already removed by the system.
            }
            bar = null;
            barState = state;
        }
    }

    private View buildBar() {
        int pad = dp(10);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(0xf210131c);
        row.setPadding(pad, 0, pad, 0);

        TextView home = button(Texts.of(this, R.string.overlay_home));
        home.setOnClickListener(ignored -> {
            try {
                startActivity(homeIntent());
            } catch (RuntimeException refused) {
                Log.w(TAG, "home refused", refused);
            }
        });
        row.addView(home, wrap(0));

        speed = label(26, TEXT, true);
        row.addView(speed, wrap(18));
        row.addView(fixed(Texts.of(this, R.string.overlay_kmh)), wrap(5));
        gear = label(20, MUTED, true);
        row.addView(gear, wrap(14));
        charge = label(22, TEXT, true);
        row.addView(charge, wrap(22));
        range = label(18, MUTED, false);
        row.addView(range, wrap(8));

        alert = label(18, WARN, true);
        alert.setSingleLine(true);
        alert.setEllipsize(android.text.TextUtils.TruncateAt.END);
        alert.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rest.setMarginStart(dp(18));
        rest.setMarginEnd(dp(12));
        row.addView(alert, rest);

        TextView close = button("✕");
        close.setContentDescription(getString(R.string.overlay_close));
        // The bar goes, the readings and the way back in the notification stay.
        close.setOnClickListener(ignored -> hideBar("haydovchi yopgan"));
        row.addView(close, wrap(0));
        return row;
    }

    private TextView label(int sizeSp, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT_BOLD);
        return text;
    }

    private TextView fixed(String value) {
        TextView text = label(14, MUTED, false);
        text.setText(value);
        return text;
    }

    private TextView button(String value) {
        TextView text = label(17, TEXT, true);
        text.setText(value);
        text.setGravity(Gravity.CENTER);
        text.setMinWidth(dp(48));
        text.setMinHeight(dp(44));
        text.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0xff252c3d);
        shape.setCornerRadius(dp(12));
        text.setBackground(shape);
        return text;
    }

    private LinearLayout.LayoutParams wrap(int startDp) {
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        place.setMarginStart(dp(startDp));
        return place;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }

    private void refresh() {
        main.removeCallbacks(tick);
        if (bar != null) {
            int[] at = new int[2];
            bar.getLocationOnScreen(at);
            android.graphics.Point screen = new android.graphics.Point();
            windows.getDefaultDisplay().getRealSize(screen);
            barPlace = "y=" + at[1] + " h=" + bar.getHeight() + " ekran=" + screen.x + "x" + screen.y;
            OverlayReadout now = OverlayReadout.from(telemetry.statusSnapshot(), telemetry.snapshot());
            speed.setText(now.speed());
            gear.setText(now.gear());
            charge.setText(now.charge());
            range.setText(now.range());
            alert.setText(Texts.tr(this, now.alert()));
        }
        main.postDelayed(tick, TICK_MS);
    }
}
