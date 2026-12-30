package uz.bydauto.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Opens the launcher when the head unit starts, if the owner turned that on in the settings.
 *
 * <p>Android 10 lets a background receiver open an activity only for an app that may draw over
 * others, which is the permission the bar over Android Auto already uses. The head unit usually
 * wakes from sleep instead of starting; {@link WakeService} covers that. Every event is noted for
 * the diagnostic report, whether the launcher was opened or not.
 */
public final class AutoStart extends BroadcastReceiver {
    private static final String TAG = "AutoStart";
    private static final String PREFS = "autostart";
    private static final String ENABLED = "enabled";
    private static final String LAST_AT = "lastAt";
    private static final String LAST_ACTION = "lastAction";
    private static final String LAST_RESULT = "lastResult";

    static boolean enabled(Context context) {
        return prefs(context).getBoolean(ENABLED, false);
    }

    static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(ENABLED, enabled).apply();
    }

    /** For the settings sheet and the diagnostic report. */
    static String stateJson(Context context) {
        SharedPreferences prefs = prefs(context);
        try {
            return new JSONObject()
                    .put("enabled", prefs.getBoolean(ENABLED, false))
                    .put("permission", Settings.canDrawOverlays(context))
                    .put("lastAt", prefs.getLong(LAST_AT, 0))
                    .put("lastAction", prefs.getString(LAST_ACTION, ""))
                    .put("lastResult", prefs.getString(LAST_RESULT, "hali qayd etilmagan"))
                    .put("bootedMinutesAgo", android.os.SystemClock.elapsedRealtime() / 60_000)
                    .toString();
        } catch (JSONException impossible) {
            return "{}";
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null && intent.getAction() != null ? intent.getAction() : "";
        open(context, action.substring(action.lastIndexOf('.') + 1));
        // The head unit sleeps far more often than it starts: keep waiting for the screen.
        try {
            WakeService.sync(context);
        } catch (RuntimeException refused) {
            Log.w(TAG, "wake service refused", refused);
        }
    }

    /** Opens the launcher if the owner asked for it, and notes what happened for the report. */
    static void open(Context context, String action) {
        String result;
        if (!enabled(context)) {
            result = "sozlamada o‘chirilgan";
        } else {
            try {
                context.startActivity(new Intent(context, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                result = Settings.canDrawOverlays(context) ? "launcher ochildi"
                        : "so‘rov yuborildi, lekin «Ilovalar ustidan ko‘rsatish» ruxsati yo‘q";
            } catch (RuntimeException refused) {
                Log.w(TAG, "start refused", refused);
                result = "ochilmadi: " + refused.getClass().getSimpleName();
            }
        }
        note(context, action, result);
    }

    static void note(Context context, String action, String result) {
        prefs(context).edit()
                .putLong(LAST_AT, System.currentTimeMillis())
                .putString(LAST_ACTION, action)
                .putString(LAST_RESULT, result)
                .apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
