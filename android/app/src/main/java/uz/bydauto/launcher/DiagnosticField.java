package uz.bydauto.launcher;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;

/**
 * Battery, motor and insulation values worth checking on the real car.
 *
 * <p>The id is looked up by name in the car's own SDK first. The fallback is the id seen on a
 * Song Plus with DiLink 3.0, which is 0x800 above the one other BYD models use. Scales come from
 * other models and are unconfirmed here, so the probe always shows the raw value as well.
 */
record DiagnosticField(String title, String group, String name, int fallbackId,
                       double scale, double offset, double min, double max, String unit) {
    static final String STATISTIC_GROUP = "Statistic";
    static final String CHARGING_GROUP = "Charging";
    static final String GB_GROUP = "Gb";

    static final String GB = "android.hardware.bydauto.gb.BYDAutoGBDevice";
    static final String GB_GET = "android.permission.BYDAUTO_GB_GET";

    static final DiagnosticField CELL_HIGH = new DiagnosticField("Eng yuqori yacheyka", STATISTIC_GROUP,
            "STATISTIC_HIGHEST_BATTERY_VOLTAGE", 0x44600830, 0.001, 0, 1.5, 4.5, "V");
    static final DiagnosticField CELL_LOW = new DiagnosticField("Eng past yacheyka", STATISTIC_GROUP,
            "STATISTIC_LOWEST_BATTERY_VOLTAGE", 0x44600810, 0.001, 0, 1.5, 4.5, "V");

    static final DiagnosticField TEMP_HIGH = temperature("Eng yuqori batareya harorati", STATISTIC_GROUP,
            "STATISTIC_HIGHEST_BATTERY_TEMP", 0x44700820, -40);
    static final DiagnosticField TEMP_LOW = temperature("Eng past batareya harorati", STATISTIC_GROUP,
            "STATISTIC_LOWEST_BATTERY_TEMP", 0x44700810, -40);
    static final DiagnosticField PACK_VOLTAGE = new DiagnosticField("Batareya kuchlanishi", CHARGING_GROUP,
            "CHARGING_CHARGE_BATTERY_VOLT", 0x44400808, 1, 0, 150, 900, "V");
    static final DiagnosticField INSULATION = new DiagnosticField("Izolyatsiya qarshiligi", GB_GROUP,
            "GB_BMC_INSULATION_VALUE", 0x43A00818, 1, 0, 1, 65_000, "kΩ");
    static final DiagnosticField MOTOR_TEMP = temperature("Old motor harorati", GB_GROUP,
            "GB_FRONT_MOTOR_TEMP", 0x44D00810, 0);
    static final DiagnosticField INVERTER_TEMP = temperature("Old invertor harorati", GB_GROUP,
            "GB_FRONT_MOTOR_IPM_TEMP", 0x44D00808, 0);

    static final List<DiagnosticField> ALL = List.of(
            CELL_HIGH,
            CELL_LOW,
            TEMP_HIGH,
            TEMP_LOW,
            temperature("O‘rtacha batareya harorati", STATISTIC_GROUP, "STATISTIC_AVERAGE_BATTERY_TEMP", 0x44700838, -40),
            PACK_VOLTAGE,
            INSULATION,
            MOTOR_TEMP,
            INVERTER_TEMP);

    private static DiagnosticField temperature(String title, String group, String name, int id, double offset) {
        return new DiagnosticField(title, group, name, id, 1, offset, -39, 180, "°C");
    }

    /** The id and whether this firmware's own SDK named it. */
    record Id(int value, boolean named) {}

    Id resolve() {
        for (String suffix : new String[]{"$" + group, ""}) {
            try {
                Field field = Class.forName("android.hardware.bydauto.BYDAutoFeatureIds" + suffix).getField(name);
                int id = field.getInt(null);
                if (id != 0) return new Id(id, true);
            } catch (ReflectiveOperationException | LinkageError missing) {
                // Try the flat list, then the Song Plus id.
            }
        }
        return new Id(fallbackId, false);
    }

    boolean motor() {
        return this == MOTOR_TEMP || this == INVERTER_TEMP;
    }

    BydSdk.Reply read(BydSdk sdk, int id) {
        BydSdk.Device device = switch (group) {
            case CHARGING_GROUP -> sdk.device(BydSdkProbe.CHARGING, BydSdkProbe.CHARGING_GET);
            case GB_GROUP -> sdk.device(GB, GB_GET);
            default -> sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
        };
        int type = switch (group) {
            case CHARGING_GROUP -> 1009;
            case GB_GROUP -> 1039;
            default -> 1014;
        };
        return device.call("get", new Class<?>[]{int.class, int.class}, type, id);
    }

    /** NaN when the raw value cannot be this quantity, such as an SDK "no signal" marker. */
    double convert(double raw) {
        double value = raw * scale + offset;
        return Double.isFinite(value) && value >= min && value <= max ? value : Double.NaN;
    }

    String describe(double raw) {
        double value = convert(raw);
        String shown = "raw " + BydSdkProbe.formatValue(raw);
        return Double.isNaN(value) ? shown + " (oraliqdan tashqari)"
                : BydSdkProbe.formatValue(value) + " " + unit + " (" + shown + ")";
    }

    /** Null unless both cell voltages, in volts, are known. */
    static String cellSpread(double high, double low) {
        if (Double.isNaN(high) || Double.isNaN(low) || high < low) return null;
        return String.format(Locale.ROOT, "%.0f mV", (high - low) * 1000);
    }
}
