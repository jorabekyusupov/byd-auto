package uz.bydauto.launcher;

import android.content.Context;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

final class BydTelemetry {
    static final String STATISTIC = "android.hardware.bydauto.statistic.BYDAutoStatisticDevice";
    static final String INSTRUMENT = "android.hardware.bydauto.instrument.BYDAutoInstrumentDevice";
    static final String POWER = "android.hardware.bydauto.power.BYDAutoPowerDevice";
    static final String VEHICLE_HEALTH = "android.hardware.bydauto.vehiclehealth.BYDAutoVehicleHealthDevice";
    static final String STATISTIC_GET = "android.permission.BYDAUTO_STATISTIC_GET";
    static final String INSTRUMENT_GET = "android.permission.BYDAUTO_INSTRUMENT_GET";
    static final String POWER_GET = "android.permission.BYDAUTO_POWER_GET";
    static final String VEHICLE_HEALTH_GET = "android.permission.BYDAUTO_VEHICLEHEALTH_GET";

    /** 2023 Song Plus EV (pre-Champion, 505 km Blade LFP) nominal battery capacity in kWh. */
    static final double SONG_PLUS_EV_NOMINAL_KWH = 71.7;

    private static final int STATISTIC_DEVICE_TYPE = 1014;
    private static final int INSTRUMENT_DEVICE_TYPE = 1007;
    private static final int BATTERY_HEALTH_INDEX_FALLBACK = 0x44400828; // Song Plus, DiLink 3.0
    private static final int TOTAL_MILEAGE_ACCURACY_FALLBACK = 0x3D9AA024;
    private static final int MAINTENANCE_MILEAGE_FALLBACK = 0x4C800028;
    private static final double MILES_TO_KM = 1.609344;

    record Check(BydSdk.State state, Double raw) {}

    record Result(String status, long sampledAt, Map<String, TelemetryReading> readings, Map<String, Check> checks) {}

    private final BydSdk sdk;

    BydTelemetry(Context context) {
        this.sdk = BydSdk.get(context);
    }

    /** Everything at once, for diagnostics. */
    Result read() {
        Result core = readCore();
        Result mileage = readMileage();
        Map<String, TelemetryReading> readings = new HashMap<>(core.readings());
        readings.putAll(mileage.readings());
        Map<String, Check> checks = new LinkedHashMap<>(core.checks());
        checks.putAll(mileage.checks());
        String status = core.status().equals("ready") || mileage.readings().isEmpty() ? core.status() : "ready";
        return new Result(status, core.sampledAt(), readings, checks);
    }

    /** Charge, range and odometer: what changes while driving. */
    Result readCore() {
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

        double factor = distanceFactor(checks, instrument);
        put(readings, "estimatedRangeKm",
                getter(checks, statistic, "Statistic", "getElecDrivingRangeValue") * factor, now);
        double rawOdometer = getter(checks, statistic, "Statistic", "getTotalMileageValue");
        // Some firmware exposes the high odometer register in tenths. Preserve the raw value in the probe.
        double odoKm = (rawOdometer >= 1_000_000 ? rawOdometer / 10 : rawOdometer) * factor;
        put(readings, "odometerKm", odoKm, now);
        double odoAccuracy = odometerAccuracy(checks, statistic);
        if (Double.isFinite(odoKm)) {
            double exact = Double.isFinite(odoAccuracy) ? round1(odoKm + odoAccuracy * factor) : odoKm;
            put(readings, "odometerExactKm", exact, now);
        }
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

    /** Trip meters, service distance and battery health: they change slowly and take many calls. */
    Result readMileage() {
        long now = System.currentTimeMillis();
        Map<String, TelemetryReading> readings = new HashMap<>();
        Map<String, Check> checks = new LinkedHashMap<>();
        BydSdk.Device statistic = sdk.device(STATISTIC, STATISTIC_GET);
        BydSdk.Device instrument = sdk.device(INSTRUMENT, INSTRUMENT_GET);
        BydSdk.Device vehicleHealth = sdk.device(VEHICLE_HEALTH, VEHICLE_HEALTH_GET);

        double factor = distanceFactor(checks, instrument);
        put(readings, "maintenanceKm", maintenanceMileage(checks, instrument) * factor, now);
        put(readings, "trip1Km", trip(checks, statistic, 0) * factor, now);
        put(readings, "trip2Km", trip(checks, statistic, 1) * factor, now);

        double oemSoh = batteryHealth(checks, statistic, vehicleHealth);
        put(readings, "oemSohPct", oemSoh, now);
        if (oemSoh >= 50 && oemSoh <= 110) {
            TelemetryReading.put(readings, "oemCapacityKwh",
                    round1(SONG_PLUS_EV_NOMINAL_KWH * oemSoh / 100.0), TelemetryReading.ESTIMATE, now);
        }
        double rating = bodyworkCapacity(checks);
        if (isAmpHours(rating)) put(readings, "factoryCapacityAh", rating, now);
        return new Result(readings.isEmpty() ? "no_data" : "ready", now, readings, checks);
    }

    private static double distanceFactor(Map<String, Check> checks, BydSdk.Device instrument) {
        double unit = getter(checks, instrument, "Instrument", "getMileageUnit");
        return unit == 0 || unit == 2 ? MILES_TO_KM : 1;
    }

    /** Ah rating (50..350) on some firmware, remaining energy in 0.1 kWh on others. */
    private double bodyworkCapacity(Map<String, Check> checks) {
        return getter(checks, sdk.device(BydSdkProbe.BODYWORK, BydSdkProbe.BODYWORK_GET),
                "Bodywork", "getBatteryCapacity");
    }

    private static boolean isAmpHours(double value) {
        return value >= 50 && value <= 350;
    }

    /**
     * Native 4-tier OEM SOH lookup without Panoptes:
     * 1) Statistic.getStatisticBatteryHealthyIndex()
     * 2) Statistic.get(1014, STATISTIC_BATTERY_HEALTHY_INDEX)
     * 3) Statistic.get([STATISTIC_BATTERY_HEALTHY_INDEX], int.class / double.class / BYDAutoEventValue)
     * 4) VehicleHealth.getBatteryHealthStatus()
     */
    private static double batteryHealth(Map<String, Check> checks,
                                        BydSdk.Device statistic,
                                        BydSdk.Device vehicleHealth) {
        int featureId = resolveBatteryHealthFeatureId();

        // Tier 1: named getter on Statistic
        double value = getter(checks, statistic, "Statistic", "getStatisticBatteryHealthyIndex");
        if (isPlausibleSoh(value)) return value;

        // Tier 2: get(deviceType, featureId)
        if (statistic.state() == BydSdk.State.OK) {
            BydSdk.Reply index = statistic.call("get",
                    new Class<?>[]{int.class, int.class}, STATISTIC_DEVICE_TYPE, featureId);
            value = record(checks, "Statistic.get(SOH)", index);
            if (isPlausibleSoh(value)) return value;

            // Tier 3a: get(int[], int.class)
            BydSdk.Reply eventInt = statistic.call("get",
                    new Class<?>[]{int[].class, Class.class},
                    new int[]{featureId}, int.class);
            value = record(checks, "Statistic.get([SOH],int)", eventInt);
            if (isPlausibleSoh(value)) return value;

            // Tier 3b: get(int[], double.class)
            BydSdk.Reply eventDouble = statistic.call("get",
                    new Class<?>[]{int[].class, Class.class},
                    new int[]{featureId}, double.class);
            value = record(checks, "Statistic.get([SOH],double)", eventDouble);
            if (isPlausibleSoh(value)) return value;

            // Tier 3c: get(int[], BYDAutoEventValue.class) when present
            Class<?> eventValueClass = loadEventValueClass();
            if (eventValueClass != null) {
                BydSdk.Reply eventObj = statistic.call("get",
                        new Class<?>[]{int[].class, Class.class},
                        new int[]{featureId}, eventValueClass);
                value = record(checks, "Statistic.get([SOH],Event)", eventObj);
                if (isPlausibleSoh(value)) return value;
            }
        }

        // Tier 4: BYDAutoVehicleHealthDevice.getBatteryHealthStatus()
        double healthStatus = getter(checks, vehicleHealth, "VehicleHealth", "getBatteryHealthStatus");
        if (isPlausibleSoh(healthStatus)) return healthStatus;

        return Double.NaN;
    }

    static boolean isPlausibleSoh(double value) {
        return Double.isFinite(value) && value >= 50 && value <= 110;
    }

    static int resolveBatteryHealthFeatureId() {
        return resolveFeatureId("STATISTIC_BATTERY_HEALTHY_INDEX", BATTERY_HEALTH_INDEX_FALLBACK);
    }

    static int resolveFeatureId(String fieldName, int fallback) {
        String[] candidates = {
                "android.hardware.bydauto.BYDAutoFeatureIds",
                "android.hardware.bydauto.BYDAutoFeatureIds$Statistic",
                "android.hardware.bydauto.BYDAutoFeatureIds$Instrument"
        };
        for (String cls : candidates) {
            try {
                Class<?> type = Class.forName(cls);
                Field f = type.getField(fieldName);
                int id = f.getInt(null);
                if (id != 0) return id;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Fall through to next candidate or default constant.
            }
        }
        return fallback;
    }

    private static Class<?> loadEventValueClass() {
        try {
            return Class.forName("android.hardware.bydauto.BYDAutoEventValue");
        } catch (ClassNotFoundException | LinkageError missing) {
            return null;
        }
    }

    private void readBatteryCapacity(Map<String, Check> checks, BydSdk.Device statistic,
                                     BydSdk.Device power, double soc,
                                     Map<String, TelemetryReading> readings, long now) {
        double remaining = getter(checks, power, "Power", "getBatteryRemainPowerEV");
        double capacity = estimateCapacity(remaining, soc);
        if (!Double.isFinite(capacity)) {
            remaining = getter(checks, statistic, "Statistic", "getRemainingBatteryPower") / 10;
            capacity = estimateCapacity(remaining, soc);
        }

        if (!Double.isFinite(capacity)) {
            double raw = bodyworkCapacity(checks);
            if (raw > 0 && !isAmpHours(raw)) {
                remaining = raw / 10.0;
                capacity = estimateCapacity(remaining, soc);
            }
        }

        if (Double.isFinite(capacity)) {
            put(readings, "remainingEnergyKwh", round1(remaining), now);
            TelemetryReading.put(readings, "estimatedCapacityKwh", round1(capacity), TelemetryReading.ESTIMATE, now);
            TelemetryReading.put(readings, "nominalCapacityKwh", SONG_PLUS_EV_NOMINAL_KWH, TelemetryReading.ESTIMATE, now);
            double estSoh = estimateSohPct(capacity, SONG_PLUS_EV_NOMINAL_KWH);
            if (Double.isFinite(estSoh)) {
                TelemetryReading.put(readings, "estimatedSohPct", round1(estSoh), TelemetryReading.ESTIMATE, now);
            }
        }
    }

    static double estimateCapacity(double remaining, double soc) {
        if (!(soc >= 20 && soc <= 100) || !(remaining > 0) || Math.abs(remaining - soc) < 5) return Double.NaN;
        double capacity = 100 * remaining / soc;
        return capacity >= 20 && capacity <= 150 ? capacity : Double.NaN;
    }

    static double estimateSohPct(double estimatedCapacityKwh, double nominalCapacityKwh) {
        if (!(estimatedCapacityKwh > 0) || !(nominalCapacityKwh > 0)) return Double.NaN;
        double pct = 100.0 * estimatedCapacityKwh / nominalCapacityKwh;
        return pct >= 50.0 && pct <= 110.0 ? pct : Double.NaN;
    }

    private static double round1(double value) {
        return Math.rint(value * 10.0) / 10.0;
    }

    private static double getter(Map<String, Check> checks, BydSdk.Device device,
                                 String name, String method) {
        return record(checks, name + "." + method, device.call(method));
    }

    private static double odometerAccuracy(Map<String, Check> checks, BydSdk.Device statistic) {
        if (statistic.state() != BydSdk.State.OK) return Double.NaN;
        int featureId = resolveFeatureId("STATISTIC_TOTAL_MILEAGE_ACCURACY", TOTAL_MILEAGE_ACCURACY_FALLBACK);
        BydSdk.Reply reply = statistic.call("get",
                new Class<?>[]{int[].class, Class.class},
                new int[]{featureId}, double.class);
        double value = record(checks, "Statistic.get([MILEAGE_ACCURACY],double)", reply);
        return (Double.isFinite(value) && value >= 0.0 && value < 1.0) ? value : Double.NaN;
    }

    private static double maintenanceMileage(Map<String, Check> checks, BydSdk.Device instrument) {
        if (instrument.state() != BydSdk.State.OK) return Double.NaN;
        int featureId = resolveFeatureId("INSTRUMENT_MAINTENANCE_MILEAGE", MAINTENANCE_MILEAGE_FALLBACK);
        BydSdk.Reply reply = instrument.call("get",
                new Class<?>[]{int.class, int.class}, INSTRUMENT_DEVICE_TYPE, featureId);
        double value = record(checks, "Instrument.get(MAINTENANCE_MILEAGE)", reply);
        return (Double.isFinite(value) && value >= 0.0 && value <= 200_000.0) ? value : Double.NaN;
    }

    private static double trip(Map<String, Check> checks, BydSdk.Device statistic, int index) {
        BydSdk.Reply reply = statistic.call("getMileageNumber", int.class, index);
        double value = record(checks, "Statistic.getMileageNumber(" + index + ")", reply);
        if (Double.isFinite(value) || statistic.state() != BydSdk.State.OK) return value;
        String field = index == 0 ? "STATISTIC_DD_MILEAGE1" : "STATISTIC_DD_MILEAGE2";
        int featureId = resolveFeatureId(field, 0);
        if (featureId != 0) {
            BydSdk.Reply fidReply = statistic.call("get",
                    new Class<?>[]{int.class, int.class}, STATISTIC_DEVICE_TYPE, featureId);
            return record(checks, "Statistic.get(" + field + ")", fidReply);
        }
        return value;
    }

    private static double record(Map<String, Check> checks, String name, BydSdk.Reply reply) {
        Double raw = reply.number();
        BydSdk.State state = reply.state();
        if (state == BydSdk.State.OK
                && (raw == null || !Double.isFinite(raw) || raw < 0
                        || raw == 65_535 || raw == 1_048_575 || raw == 104_857.5)) {
            state = BydSdk.State.NO_DATA;
        }
        checks.put(name, new Check(state, raw));
        return state == BydSdk.State.OK ? raw : Double.NaN;
    }

    private static void put(Map<String, TelemetryReading> readings, String field, double value, long now) {
        TelemetryReading.put(readings, field, value, TelemetryReading.BYD, now);
    }
}
