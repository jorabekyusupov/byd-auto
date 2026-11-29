package uz.bydauto.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

final class DeviceDiagnostics {
    private static final String TARGET_DEVICE = "trinket";
    private static final String TARGET_FIRMWARE = "15.1.22.2304160.1";

    private record Field(String key, int label, String unit) {}

    private static final Field[] FIELDS = {
        new Field("socPct", R.string.adb_metric_soc, "%"),
        new Field("estimatedRangeKm", R.string.adb_metric_range, " km"),
        new Field("remainingEnergyKwh", R.string.adb_metric_energy, " kWh"),
        new Field("estimatedCapacityKwh", R.string.adb_metric_capacity, " kWh"),
        new Field("oemSohPct", R.string.adb_metric_soh, "%"),
        new Field("odometerKm", R.string.adb_metric_odo, " km"),
        new Field("trip1Km", R.string.adb_metric_trip1, " km"),
        new Field("trip2Km", R.string.adb_metric_trip2, " km")
    };

    static String report(Context context) {
        LoopbackAdb.Result adb = LoopbackAdb.inspect();
        int status = switch (adb.status()) {
            case CONNECTED -> R.string.adb_connected;
            case OFFLINE -> R.string.adb_offline;
            case APPROVAL_REQUIRED -> R.string.adb_approval_required;
            case AUTH_DISABLED -> R.string.adb_auth_disabled;
            case FAILED -> R.string.adb_failed;
        };
        StringBuilder report = new StringBuilder(context.getString(status));
        if (adb.status() == LoopbackAdb.Status.CONNECTED) {
            String[] fields = adb.details().replace("\r", "").split("\n", -1);
            if (fields.length >= 4) {
                report.append('\n').append(context.getString(R.string.adb_device, known(fields[1]), known(fields[2])));
                report.append('\n').append(context.getString(R.string.adb_uid, known(fields[0])));
                boolean service = "Service autoservice: found".equals(fields[3]);
                report.append('\n').append(context.getString(R.string.adb_service,
                        context.getString(service ? R.string.adb_present : R.string.adb_missing)));
                if (TARGET_DEVICE.equals(fields[1]) && TARGET_FIRMWARE.equals(fields[2])) {
                    report.append('\n').append(context.getString(R.string.adb_target_confirmed));
                }
            } else {
                report.append('\n').append(context.getString(R.string.adb_incomplete));
            }
        }
        report.append("\n\n");
        appendAccess(context, report, "Statistic", BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
        appendAccess(context, report, "Instrument", BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET);
        appendAccess(context, report, "Power", BydTelemetry.POWER, BydTelemetry.POWER_GET);
        BydSdk sdk = BydSdk.get(context);
        report.append('\n').append(context.getString(R.string.adb_bypass,
                context.getString(sdk.bypassActive()
                        ? R.string.adb_active : R.string.adb_inactive)));
        return report.toString().trim();
    }

    static String withTelemetry(Context context, String access, BydTelemetry.Result result) {
        StringBuilder report = new StringBuilder(access).append("\n\n");
        BydSdk sdk = BydSdk.get(context);
        report.append(context.getString(R.string.adb_transport,
                sdk.transportName(), sdk.shellStatus())).append('\n');
        SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
        clock.setTimeZone(TimeZone.getTimeZone("Asia/Tashkent"));
        String time = clock.format(new Date(result.sampledAt()));
        report.append(context.getString(R.string.adb_sample, time)).append('\n');
        NumberFormat number = NumberFormat.getNumberInstance();
        number.setGroupingUsed(false);
        number.setMaximumFractionDigits(3);
        for (Field field : FIELDS) {
            TelemetryReading reading = result.readings().get(field.key());
            String value = "—";
            if (reading != null) {
                String prefix = TelemetryReading.ESTIMATE.equals(reading.source()) ? "≈ " : "";
                value = prefix + number.format(reading.value()) + field.unit();
            }
            report.append(context.getString(field.label())).append(" · ").append(value).append('\n');
        }
        report.append('\n').append(context.getString(R.string.adb_raw_readings));
        for (Map.Entry<String, BydTelemetry.Check> entry : result.checks().entrySet()) {
            BydTelemetry.Check check = entry.getValue();
            report.append('\n').append(entry.getKey()).append(" · ");
            if (check.raw() != null) report.append(number.format(check.raw())).append(' ');
            if (check.state() != BydSdk.State.OK) {
                int label = switch (check.state()) {
                    case DENIED -> R.string.adb_sdk_denied;
                    case SDK_MISSING -> R.string.adb_sdk_missing;
                    case METHOD_MISSING -> R.string.adb_method_missing;
                    case NO_DATA -> R.string.adb_value_unavailable;
                    default -> R.string.adb_sdk_error;
                };
                report.append(context.getString(label));
            }
        }
        return report.toString().trim();
    }

    private static void appendAccess(Context context, StringBuilder report, String label, String name, String permission) {
        boolean present;
        try {
            present = BydSdk.get(context).classPresent(name);
        } catch (RuntimeException unavailable) {
            present = false;
        }
        PackageManager packages = context.getPackageManager();
        String protection;
        try {
            int level = packages.getPermissionInfo(permission, 0).getProtection();
            protection = level == PermissionInfo.PROTECTION_SIGNATURE ? "signature" : context.getString(R.string.adb_declared);
        } catch (PackageManager.NameNotFoundException e) {
            protection = context.getString(R.string.adb_missing);
        }
        boolean appAllowed = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
        boolean shellAllowed = packages.checkPermission(permission, "com.android.shell") == PackageManager.PERMISSION_GRANTED;
        report.append(context.getString(R.string.adb_access, label,
                context.getString(present ? R.string.adb_present : R.string.adb_missing), protection,
                access(context, appAllowed), access(context, shellAllowed))).append('\n');
    }

    private static String access(Context context, boolean allowed) {
        return context.getString(allowed ? R.string.adb_allowed : R.string.adb_denied);
    }

    private static String known(String field) {
        return field.trim().isEmpty() ? "—" : field;
    }
}
