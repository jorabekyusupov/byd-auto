package uz.bydauto.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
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
        new Field("nominalCapacityKwh", R.string.adb_metric_nominal, " kWh"),
        new Field("estimatedSohPct", R.string.adb_metric_est_soh, "%"),
        new Field("oemSohPct", R.string.adb_metric_soh, "%"),
        new Field("oemCapacityKwh", R.string.adb_metric_oem_capacity, " kWh"),
        new Field("factoryCapacityAh", R.string.adb_metric_ah, " Ah"),
        new Field("odometerKm", R.string.adb_metric_odo, " km"),
        new Field("odometerExactKm", R.string.adb_metric_odo_exact, " km"),
        new Field("maintenanceKm", R.string.adb_metric_maintenance, " km"),
        new Field("trip1Km", R.string.adb_metric_trip1, " km"),
        new Field("trip2Km", R.string.adb_metric_trip2, " km")
    };

    static String report(Context context) {
        LoopbackAdb.Result adb = LoopbackAdb.inspect();
        int status = switch (adb.status()) {
            case CONNECTED -> R.string.adb_connected;
            case OFFLINE -> R.string.adb_offline;
            case APPROVAL_REQUIRED -> R.string.adb_approval_required;
            case FAILED -> R.string.adb_failed;
        };
        StringBuilder report = new StringBuilder(context.getString(status));
        if (adb.status() == LoopbackAdb.Status.CONNECTED && !adb.keyChecked()) {
            report.append('\n').append(context.getString(R.string.adb_auth_disabled));
        }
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
        appendAccess(context, report, "AC", BydClimate.AC, BydClimate.AC_GET);
        appendAccess(context, report, "Setting", BydClimate.SETTING, BydClimate.SETTING_GET);
        appendAccess(context, report, "Gearbox", BydSdkProbe.GEARBOX, BydSdkProbe.GEARBOX_GET);
        appendAccess(context, report, "Speed", BydSdkProbe.SPEED, BydSdkProbe.SPEED_GET);
        appendAccess(context, report, "Charging", BydSdkProbe.CHARGING, BydSdkProbe.CHARGING_GET);
        appendAccess(context, report, "Tyre", BydSdkProbe.TYRE, BydSdkProbe.TYRE_GET);
        appendAccess(context, report, "PM2p5", BydSdkProbe.PM2P5, BydSdkProbe.PM2P5_GET);
        appendAccess(context, report, "Bodywork", BydSdkProbe.BODYWORK, BydSdkProbe.BODYWORK_GET);
        appendAccess(context, report, "Energy", BydSdkProbe.ENERGY, BydSdkProbe.ENERGY_GET);
        appendAccess(context, report, "Light", BydSdkProbe.LIGHT, BydSdkProbe.LIGHT_GET);
        appendAccess(context, report, "OTA", BydSdkProbe.OTA, BydSdkProbe.OTA_GET);
        appendAccess(context, report, "VehicleHealth", BydTelemetry.VEHICLE_HEALTH, BydTelemetry.VEHICLE_HEALTH_GET);
        BydSdk sdk = BydSdk.get(context);
        report.append('\n').append(context.getString(R.string.adb_bypass,
                context.getString(sdk.bypassActive()
                        ? R.string.adb_active : R.string.adb_inactive)));
        return report.toString().trim();
    }

    static String withTelemetry(Context context, String access, BydTelemetry.Result result) {
        return withTelemetry(context, access, result, null);
    }

    static String withTelemetry(Context context, String access, BydTelemetry.Result result,
                                Map<String, BydTelemetry.Check> climateChecks) {
        return withTelemetry(context, access, result, climateChecks, null);
    }

    static String withTelemetry(Context context, String access, BydTelemetry.Result result,
                                Map<String, BydTelemetry.Check> climateChecks,
                                BydSdkProbe.Report sdkProbe) {
        StringBuilder report = new StringBuilder(access).append("\n\n");
        BydSdk sdk = BydSdk.get(context);
        report.append(context.getString(R.string.adb_transport,
                sdk.transportName(), sdk.shellStatus())).append('\n');
        if (!"connected".equals(sdk.shellStatus())) {
            report.append(context.getString(R.string.adb_daemon_missing)).append('\n');
        }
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
        appendChecks(context, report, number, result.checks());
        if (climateChecks != null && !climateChecks.isEmpty()) {
            appendChecks(context, report, number, climateChecks);
        }
        if (sdkProbe != null) {
            appendSdkProbe(context, report, sdkProbe);
        }
        return report.toString().trim();
    }

    private static void appendSdkProbe(Context context, StringBuilder report, BydSdkProbe.Report probe) {
        report.append("\n\n").append(context.getString(R.string.adb_probe_header));
        for (Map.Entry<String, List<BydSdkProbe.Entry>> section : probe.sections().entrySet()) {
            report.append("\n\n[").append(section.getKey()).append(']');
            for (BydSdkProbe.Entry entry : section.getValue()) {
                report.append('\n').append(entry.label()).append(" · ");
                if (entry.state() == BydSdk.State.OK) {
                    report.append(entry.value() != null ? entry.value() : "OK");
                } else {
                    report.append(stateLabel(context, entry.state()));
                }
            }
        }
        report.append("\n\n").append(context.getString(R.string.adb_probe_setters));
        if (probe.setterSignatures().isEmpty()) {
            report.append('\n').append(context.getString(R.string.adb_probe_setters_none));
        } else {
            for (Map.Entry<String, List<String>> cls : probe.setterSignatures().entrySet()) {
                report.append('\n').append(cls.getKey()).append(": ")
                        .append(String.join(", ", cls.getValue()));
            }
        }
    }

    private static String stateLabel(Context context, BydSdk.State state) {
        int label = switch (state) {
            case DENIED -> R.string.adb_sdk_denied;
            case SDK_MISSING -> R.string.adb_sdk_missing;
            case METHOD_MISSING -> R.string.adb_method_missing;
            case NO_DATA -> R.string.adb_value_unavailable;
            default -> R.string.adb_sdk_error;
        };
        return context.getString(label);
    }

    private static void appendChecks(Context context, StringBuilder report, NumberFormat number,
                                     Map<String, BydTelemetry.Check> checks) {
        for (Map.Entry<String, BydTelemetry.Check> entry : checks.entrySet()) {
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

    /**
     * The launcher's own view of the car at the moment of the report. The position is left out on
     * purpose: the file is meant to be handed to someone else.
     */
    static String launcherState(String version, String device, long freeBytes, boolean notificationAccess,
                                boolean hasFix, String[][] snapshots) {
        StringBuilder text = new StringBuilder("[Launcher holati]\n");
        text.append("Versiya · ").append(version).append('\n');
        text.append("Qurilma · ").append(device).append('\n');
        if (freeBytes >= 0) text.append("Bo‘sh joy · ").append(freeBytes / 1_000_000).append(" MB\n");
        text.append("Bildirishnomalarga ruxsat · ").append(notificationAccess ? "bor" : "yo‘q").append('\n');
        text.append("GPS · ").append(hasFix ? "joylashuv aniqlangan" : "joylashuv yo‘q").append('\n');
        for (String[] snapshot : snapshots) {
            text.append("\n[").append(snapshot[0]).append("]\n").append(pretty(snapshot[1])).append('\n');
        }
        return text.toString().trim();
    }

    /** JSON on several lines reads in a text file; anything else is kept as it is. */
    static String pretty(String json) {
        if (json == null || json.isEmpty()) return "—";
        try {
            org.json.JSONObject object = new org.json.JSONObject(json);
            // Cover art would add hundreds of kilobytes of base64 that nobody reads.
            object.remove("artDataUrl");
            return object.toString(1);
        } catch (org.json.JSONException notJson) {
            return json;
        }
    }
}
