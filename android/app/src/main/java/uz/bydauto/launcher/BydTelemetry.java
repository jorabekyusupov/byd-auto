package uz.bydauto.launcher;

import android.content.Context;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

final class BydTelemetry {
    static final String STATISTIC = "android.hardware.bydauto.statistic.BYDAutoStatisticDevice";
    static final String INSTRUMENT = "android.hardware.bydauto.instrument.BYDAutoInstrumentDevice";
    static final String POWER = "android.hardware.bydauto.power.BYDAutoPowerDevice";
    static final String STATISTIC_GET = "android.permission.BYDAUTO_STATISTIC_GET";
    static final String INSTRUMENT_GET = "android.permission.BYDAUTO_INSTRUMENT_GET";
    static final String POWER_GET = "android.permission.BYDAUTO_POWER_GET";
    private static final int STATISTIC_DEVICE_TYPE = 1014;
    private static final int BATTERY_HEALTH_INDEX = 0x44400028;
    private static final double MILES_TO_KM = 1.609344;

    record Check(BydSdk.State state, Double raw) {}

    record Result(String status, long sampledAt, Map<String, TelemetryReading> readings, Map<String, Check> checks) {}

    private final BydSdk sdk;

    BydTelemetry(Context context) {
        this.sdk = BydSdk.get(context);
    }

    Result read() {
        long now = System.currentTimeMillis();
        Map<String, TelemetryReading> readings = new HashMap<>();
        Map<String, Check> checks = new LinkedHashMap<>();
        BydSdk.Device statistic = sdk.device(STATISTIC, STATISTIC_GET);
        BydSdk.Device instrument = sdk.device(INSTRUMENT, INSTRUMENT_GET);
        BydSdk.Device power = sdk.device(POWER, POWER_GET);

        double soc = getter(checks, statistic, "Statistic", "getElecPercentageValue");
        if (!(soc >= 0 && soc <= 100)
                && checks.get("Statistic.getElecPercentageValue").state() != BydSdk.State.DENIED) {
            soc = getter(checks, statistic, "Statistic", "getSOCBatteryPercentage");
        }
        put(readings, "socPct", soc, now);

        double unit = getter(checks, instrument, "Instrument", "getMileageUnit");
        double factor = unit == 0 || unit == 2 ? MILES_TO_KM : 1;
        put(readings, "estimatedRangeKm",
                getter(checks, statistic, "Statistic", "getElecDrivingRangeValue") * factor, now);
        double rawOdometer = getter(checks, statistic, "Statistic", "getTotalMileageValue");
        // Some firmware exposes the high odometer register in tenths. Preserve the raw value in the probe.
        put(readings, "odometerKm",
                (rawOdometer >= 1_000_000 ? rawOdometer / 10 : rawOdometer) * factor, now);
        put(readings, "trip1Km", trip(checks, statistic, 0) * factor, now);
        put(readings, "trip2Km", trip(checks, statistic, 1) * factor, now);
        put(readings, "oemSohPct", batteryHealth(checks, statistic), now);
        readBatteryCapacity(checks, statistic, power, soc, readings, now);

        String status = readings.isEmpty() ? switch (statistic.state()) {
            case SDK_MISSING -> "unavailable";
            case DENIED -> "denied";
            default -> "no_data";
        } : "ready";
        if (status.equals("no_data")
                && checks.get("Statistic.getElecPercentageValue").state() == BydSdk.State.DENIED) {
            status = "denied";
        }
        return new Result(status, now, readings, checks);
    }

    private static double batteryHealth(Map<String, Check> checks, BydSdk.Device statistic) {
        double value = getter(checks, statistic, "Statistic", "getStatisticBatteryHealthyIndex");
        if (statistic.state() != BydSdk.State.OK
                || checks.get("Statistic.getStatisticBatteryHealthyIndex").state() == BydSdk.State.DENIED
                || (value > 0 && value <= 100)) return value;

        BydSdk.Reply index = statistic.call("get",
                new Class<?>[]{int.class, int.class}, STATISTIC_DEVICE_TYPE, BATTERY_HEALTH_INDEX);
        value = record(checks, "Statistic.get(SOH)", index);
        if (index.state() == BydSdk.State.DENIED || (value > 0 && value <= 100)) return value;

        BydSdk.Reply event = statistic.call("get",
                new Class<?>[]{int[].class, Class.class},
                new int[]{BATTERY_HEALTH_INDEX}, int.class);
        return record(checks, "Statistic.get([SOH])", event);
    }

    private static void readBatteryCapacity(Map<String, Check> checks, BydSdk.Device statistic,
                                            BydSdk.Device power, double soc,
                                            Map<String, TelemetryReading> readings, long now) {
        double remaining = getter(checks, power, "Power", "getBatteryRemainPowerEV");
        double capacity = estimateCapacity(remaining, soc);
        if (!Double.isFinite(capacity)) {
            remaining = getter(checks, statistic, "Statistic", "getRemainingBatteryPower") / 10;
            capacity = estimateCapacity(remaining, soc);
        }
        if (Double.isFinite(capacity)) {
            put(readings, "remainingEnergyKwh", remaining, now);
            TelemetryReading.put(readings, "estimatedCapacityKwh", capacity, TelemetryReading.ESTIMATE, now);
        }
    }

    static double estimateCapacity(double remaining, double soc) {
        if (!(soc >= 20 && soc <= 100) || !(remaining > 0) || Math.abs(remaining - soc) < 5) return Double.NaN;
        double capacity = 100 * remaining / soc;
        return capacity >= 20 && capacity <= 150 ? capacity : Double.NaN;
    }

    private static double getter(Map<String, Check> checks, BydSdk.Device device,
                                 String name, String method) {
        return record(checks, name + "." + method, device.call(method));
    }

    private static double trip(Map<String, Check> checks, BydSdk.Device statistic, int index) {
        BydSdk.Reply reply = statistic.call("getMileageNumber", int.class, index);
        return record(checks, "Statistic.getMileageNumber(" + index + ")", reply);
    }

    private static double record(Map<String, Check> checks, String name, BydSdk.Reply reply) {
        Double raw = reply.number();
        BydSdk.State state = reply.state();
        if (state == BydSdk.State.OK
                && (raw == null || !Double.isFinite(raw) || raw < 0 || raw == 65535)) {
            state = BydSdk.State.NO_DATA;
        }
        checks.put(name, new Check(state, raw));
        return state == BydSdk.State.OK ? raw : Double.NaN;
    }

    private static void put(Map<String, TelemetryReading> readings, String field, double value, long now) {
        TelemetryReading.put(readings, field, value, TelemetryReading.BYD, now);
    }
}
