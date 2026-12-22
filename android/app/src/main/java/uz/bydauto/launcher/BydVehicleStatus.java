package uz.bydauto.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Read-only Stage 2 + Stage 3 BYD SDK vehicle status reader verified against
 * 2023 Song Plus EV (DiLink 3.0 / firmware 15.1.22.2304160.1).
 *
 * <p>Every field filters OEM sentinels ({@code -10011}, {@code -10013}, {@code 65535},
 * {@code 104857.5}, {@code 1048575}, {@code 255}) and omits unavailable sensors cleanly
 * so the Launcher UI never invents or extrapolates unsupported readings.
 */
final class BydVehicleStatus {
    private static final double SENTINEL_POWER = 104_857.5;
    private static final double SENTINEL_INT20 = 1_048_575.0;
    private static final int WINDOW_CLOSED_OFFSET_PCT = 5;
    private static final String[] TYRE_KEYS = {"fl", "fr", "rl", "rr"};
    private static final String[] DOOR_NAMES = {
            "Old chap", "Old o‘ng", "Orqa chap", "Orqa o‘ng", "Kapot", "Bagaj"
    };

    private final BydSdk sdk;

    BydVehicleStatus(Context context) {
        this.sdk = BydSdk.get(context);
    }

    /** Values read together. Each part replaces only its own values in the snapshot. */
    enum Part { MOTION, ENERGY, CHARGE, COMFORT, BODY }

    private final Map<Part, JSONObject> parts = new EnumMap<>(Part.class);

    /** Forgets earlier values. Like every other method here, runs only on the telemetry worker. */
    void clear() {
        parts.clear();
    }

    void read(Part part) {
        JSONObject values = new JSONObject();
        try {
            switch (part) {
                case MOTION -> readMotion(values);
                case ENERGY -> readEnergy(values);
                case CHARGE -> readCharge(values);
                case COMFORT -> readComfort(values);
                case BODY -> readBody(values);
            }
        } catch (JSONException impossible) {
            values = new JSONObject();
        }
        parts.put(part, values);
    }

    String snapshot() {
        return merge(parts);
    }

    /** Loading until something was read; unavailable only when every part came back empty. */
    static String merge(Map<Part, JSONObject> parts) {
        try {
            JSONObject root = new JSONObject();
            boolean live = false;
            for (JSONObject part : parts.values()) {
                for (Iterator<String> keys = part.keys(); keys.hasNext(); ) {
                    String key = keys.next();
                    root.put(key, part.get(key));
                    live |= !key.equals("chargeLimitSupported");
                }
            }
            root.put("status", live ? "ready" : parts.size() < Part.values().length ? "loading" : "unavailable");
            return root.toString();
        } catch (JSONException impossible) {
            return "{\"status\":\"unavailable\"}";
        }
    }

    private void readMotion(JSONObject root) throws JSONException {
        BydSdk.Device gearbox = sdk.device(BydSdkProbe.GEARBOX, BydSdkProbe.GEARBOX_GET);
        String gear = decodeGear(readInt(gearbox.call("getGearboxAutoModeType"), 1, 6));
        if (gear != null) {
            root.put("gear", gear);
        }

        BydSdk.Device speedDev = sdk.device(BydSdkProbe.SPEED, BydSdkProbe.SPEED_GET);
        Double speedKmh = readDouble(speedDev.call("getCurrentSpeed"), 0.0, 260.0);
        if (speedKmh != null) {
            root.put("speedKmh", round1(speedKmh));
        }
    }

    private void readCharge(JSONObject root) throws JSONException {
        BydSdk.Device chargingDev = sdk.device(BydSdkProbe.CHARGING, BydSdkProbe.CHARGING_GET);
        BydSdk.Device instrument = sdk.device(BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET);
        BydSdk.Device setting = sdk.device(BydClimate.SETTING, BydClimate.SETTING_GET);
        JSONObject charging = new JSONObject();
        Integer gunState = readInt(chargingDev.call("getChargingGunState"), 1, 5);
        Integer workState = readInt(chargingDev.call("getChargerWorkState"), 0, 10);
        Integer chargeState = readInt(chargingDev.call("getChargingState"), 0, 10);
        Integer chargeType = readInt(chargingDev.call("getChargingType"), 1, 5);
        Double extPowerKw = readDouble(instrument.call("getExternalChargingPower"), 0.0, 350.0);
        Integer restMinutes = decodeRestMinutes(chargingDev.call("getChargingRestTime"));

        if (gunState != null || chargeState != null || workState != null) {
            boolean gunConnected = gunState != null && gunState >= 2;
            boolean active = (chargeState != null && chargeState == 1)
                    || (workState != null && workState == 1);
            charging.put("gunConnected", gunConnected);
            charging.put("active", active);
            if (chargeType != null) {
                charging.put("type", chargeType == 2 ? "DC" : chargeType == 3 ? "VTOL" : "AC");
            }
            if (active && extPowerKw != null && extPowerKw > 0.0) {
                charging.put("powerKw", round1(extPowerKw));
            }
            if (active && restMinutes != null) {
                charging.put("restMin", restMinutes);
            }
            root.put("charging", charging);
        }

        BydVehicleControl.RegenCodes regenCodes = BydVehicleControl.resolveRegenCodes();
        Integer regenRaw = readInt(setting.call("getEnergyFeedback"), 1, 4);
        if (regenRaw != null) {
            String regen = regenCodes.decode(regenRaw);
            if (regen != null) {
                root.put("regen", regen);
                root.put("regenRaw", regenRaw);
                root.put("regenStandardCode", regenCodes.standardCode());
                root.put("regenHighCode", regenCodes.highCode());
                root.put("regenWritable", true);
            }
        }
        Integer chargeLimit = readInt(chargingDev.call("getChargeStopCapacityState"), 50, 100);
        if (chargeLimit != null) {
            root.put("chargeLimitPct", chargeLimit);
            root.put("chargeLimitSupported", true);
        } else {
            root.put("chargeLimitSupported", false);
        }
    }

    private void readEnergy(JSONObject root) throws JSONException {
        BydSdk.Device statistic = sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
        JSONObject consumption = new JSONObject();
        Double last50 = readDouble(statistic.call("getLastElecConPHMValue"), 0.1, 150.0);
        Double totalAvg = readDouble(statistic.call("getTotalElecConPHMValue"), 0.1, 150.0);
        Double totalEnergy = readDouble(statistic.call("getTotalElecConValue"), 0.0, 1_000_000.0);
        Double drivingHours = readDouble(statistic.call("getDrivingTimeValue"), 0.0, 100_000.0);
        if (last50 != null) consumption.put("last50", round1(last50));
        if (totalAvg != null) consumption.put("totalAvg", round1(totalAvg));
        if (totalEnergy != null) consumption.put("totalEnergyKwh", round1(totalEnergy));
        if (drivingHours != null) consumption.put("drivingHours", round1(drivingHours));
        if (consumption.length() > 0) {
            root.put("consumption", consumption);
        }
    }

    private void readComfort(JSONObject root) throws JSONException {
        BydSdk.Device instrument = sdk.device(BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET);
        BydSdk.Device statistic = sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
        BydSdk.Device setting = sdk.device(BydClimate.SETTING, BydClimate.SETTING_GET);
        // 3. TPMS (4 wheels: 1=FL, 2=FR, 3=RL, 4=RR; raw kPa -> bar)
        BydSdk.Device tyre = sdk.device(BydSdkProbe.TYRE, BydSdkProbe.TYRE_GET);
        JSONObject tpms = new JSONObject();
        for (int i = 0; i < TYRE_KEYS.length; i++) {
            int slot = i + 1;
            Double kpa = readDouble(tyre.call("getTyrePressureValue", int.class, slot), 50.0, 500.0);
            Integer leak = readInt(tyre.call("getTyreAirLeakState", int.class, slot), 0, 5);
            if (kpa != null || leak != null) {
                JSONObject wheel = new JSONObject();
                if (kpa != null) wheel.put("bar", round2(kpa / 100.0));
                if (leak != null) wheel.put("leak", leak > 0);
                tpms.put(TYRE_KEYS[i], wheel);
            }
        }
        if (tpms.length() > 0) {
            root.put("tpms", tpms);
        }

        // 4. PM2.5 (int[2] = [inside, outside] µg/m³), 12V (OTA), Outside Temp (Instrument/AC), Key Battery (Statistic/Setting)
        BydSdk.Device pm25Dev = sdk.device(BydSdkProbe.PM2P5, BydSdkProbe.PM2P5_GET);
        int[] pmValues = readIntArray(pm25Dev.call("getPM2p5Value"), 2);
        if (pmValues != null && isValidPm(pmValues[0]) && isValidPm(pmValues[1])) {
            root.put("pm25", new JSONObject()
                    .put("inside", pmValues[0])
                    .put("outside", pmValues[1]));
        }

        BydSdk.Device ota = sdk.device(BydSdkProbe.OTA, BydSdkProbe.OTA_GET);
        Double auxV = readDouble(ota.call("getBatteryPowerVoltage"), 5.0, 18.0);
        if (auxV != null) {
            root.put("auxBatteryV", round1(auxV));
        }

        BydSdk.Device acDev = sdk.device(BydClimate.AC, BydClimate.AC_GET);
        Double outsideTemp = readDouble(instrument.call("getOutCarTemperature"), -45.0, 65.0);
        if (outsideTemp == null) {
            outsideTemp = readDouble(acDev.call("getTemprature", int.class, 4), -45.0, 65.0);
        }
        if (outsideTemp != null) {
            root.put("outsideTempC", round1(outsideTemp));
        }

        Integer keyPct = readInt(statistic.call("getKeyBatteryLevel"), 1, 100);
        if (keyPct != null) {
            root.put("keyBatteryPct", keyPct);
        }
        Integer keyLow = readInt(setting.call("getKeyPowerLowInd"), 0, 2);
        if (keyLow != null) {
            root.put("keyBatteryLow", keyLow == 1);
        }
    }

    private void readBody(JSONObject root) throws JSONException {
        BydSdk.Device bodywork = sdk.device(BydSdkProbe.BODYWORK, BydSdkProbe.BODYWORK_GET);
        JSONObject body = new JSONObject();
        List<String> openDoors = new ArrayList<>();
        boolean anyDoorRead = false;
        for (int i = 0; i < DOOR_NAMES.length; i++) {
            Integer state = readInt(bodywork.call("getDoorState", int.class, i + 1), 0, 1);
            if (state != null) {
                anyDoorRead = true;
                if (state == 1) openDoors.add(DOOR_NAMES[i]);
            }
        }
        if (anyDoorRead) {
            body.put("doorsClosed", openDoors.isEmpty());
            body.put("openDoors", new JSONArray(openDoors));
        }

        int maxWindowPct = -1;
        int openWindowCount = 0;
        for (int i = 1; i <= 4; i++) {
            Integer pct = readInt(bodywork.call("getWindowOpenPercent", int.class, i), 0, 100);
            if (pct != null) {
                if (pct > maxWindowPct) maxWindowPct = pct;
                if (pct > WINDOW_CLOSED_OFFSET_PCT) openWindowCount++;
            }
        }
        if (maxWindowPct >= 0) {
            body.put("windowsClosed", openWindowCount == 0);
            body.put("openWindowCount", openWindowCount);
            body.put("maxWindowPct", maxWindowPct);
        }

        Integer sunroof = readInt(bodywork.call("getSunroofPosition"), 1, 6);
        if (sunroof != null) {
            body.put("sunroofOpen", sunroof != 2);
        }

        Integer powerLevel = readInt(bodywork.call("getPowerLevel"), 0, 5);
        if (powerLevel != null) {
            body.put("powerLevel", powerLevel);
        }

        if (body.length() > 0) {
            root.put("body", body);
        }
    }

    static String decodeGear(Integer code) {
        if (code == null) return null;
        return switch (code) {
            case 1 -> "P";
            case 2 -> "R";
            case 3 -> "N";
            case 4 -> "D";
            case 5 -> "M";
            case 6 -> "S";
            default -> null;
        };
    }

    static Integer decodeRestMinutes(BydSdk.Reply reply) {
        int[] pair = readIntArray(reply, 2);
        if (pair == null) return null;
        int hours = pair[0];
        int minutes = pair[1];
        if (hours < 0 || hours >= 255 || minutes < 0 || minutes >= 60) return null;
        return hours * 60 + minutes;
    }

    private static boolean isValidPm(int value) {
        return value >= 0 && value < 999;
    }

    private static Integer readInt(BydSdk.Reply reply, int min, int max) {
        if (reply == null || !reply.isOk()) return null;
        double value = reply.asDouble();
        if (!Double.isFinite(value) || value != Math.rint(value)) return null;
        if (value == 65_535.0 || value == SENTINEL_INT20) return null;
        if (value < min || value > max) return null;
        return (int) value;
    }

    private static Double readDouble(BydSdk.Reply reply, double min, double max) {
        if (reply == null || !reply.isOk()) return null;
        double value = reply.asDouble();
        if (!Double.isFinite(value)) return null;
        if (Math.abs(value - SENTINEL_POWER) < 0.05 || value == SENTINEL_INT20 || value == 65_535.0) {
            return null;
        }
        if (value < min || value > max) return null;
        return value;
    }

    private static int[] readIntArray(BydSdk.Reply reply, int minLength) {
        if (reply == null || !reply.isOk() || reply.value() == null) return null;
        Object raw = reply.value();
        if (raw instanceof int[] ints) {
            return ints.length >= minLength ? ints : null;
        }
        if (raw instanceof double[] doubles && doubles.length >= minLength) {
            int[] out = new int[doubles.length];
            for (int i = 0; i < doubles.length; i++) {
                if (!Double.isFinite(doubles[i])) return null;
                out[i] = (int) Math.rint(doubles[i]);
            }
            return out;
        }
        return null;
    }

    private static double round1(double v) {
        return Math.rint(v * 10.0) / 10.0;
    }

    private static double round2(double v) {
        return Math.rint(v * 100.0) / 100.0;
    }
}
