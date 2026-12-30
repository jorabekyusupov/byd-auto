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
    /** Where the MOTION part keeps the door states until merge() moves them into "body". */
    private static final String DOORS = "doors";
    /** The same six, as the launcher's 3D car names the parts it can open. */
    private static final String[] DOOR_PARTS = {
            "door_fl", "door_fr", "door_rl", "door_rr", "bonnet", "tailgate"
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
            JSONObject doors = (JSONObject) root.remove(DOORS);
            if (doors != null) {
                // A new object: the parts keep theirs, so doors that stop answering do not linger in "body".
                JSONObject body = new JSONObject();
                for (JSONObject source : new JSONObject[]{root.optJSONObject("body"), doors}) {
                    if (source == null) continue;
                    for (Iterator<String> keys = source.keys(); keys.hasNext(); ) {
                        String key = keys.next();
                        body.put(key, source.get(key));
                    }
                }
                root.put("body", body);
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
        // Read with the speed so the 3D car turns its wheels and lights its lamps as the real one does.
        BydSdk.Device bodywork = sdk.device(BydSdkProbe.BODYWORK, BydSdkProbe.BODYWORK_GET);
        Double steering = readDouble(bodywork.call("getSteeringWheelValue", int.class, 1), -900.0, 900.0);
        if (steering != null) root.put("steeringDeg", round1(steering));
        // 28–41 with the owner's foot on the pedal; the released reading has not been seen yet.
        Integer brake = readInt(speedDev.call("getBrakeDeepness"), 0, 100);
        if (brake != null) root.put("brakePct", brake);
        Integer accelerator = readInt(speedDev.call("getAccelerateDeepness"), 0, 100);
        if (accelerator != null) root.put("acceleratorPct", accelerator);
        readDrive(root);
        BydSdk.Device light = sdk.device(BydSdkProbe.LIGHT, BydSdkProbe.LIGHT_GET);
        Integer first = readInt(light.call("getLightStatus", int.class, 1), 0, 1);
        Integer second = readInt(light.call("getLightStatus", int.class, 2), 0, 1);
        if (first != null || second != null) {
            root.put("lightsOn", (first != null && first == 1) || (second != null && second == 1));
        }
        readDoors(root);
    }

    private static final java.util.regex.Pattern MOTOR_SPEED =
            java.util.regex.Pattern.compile("^ENGINE_FRONT_MOTOR_SPEED$");
    private static final java.util.regex.Pattern BATTERY_CURRENT =
            java.util.regex.Pattern.compile("^STATISTIC_INSTANTANEOUS_CURRENT$");
    /** Found once by name in this car's SDK; 0 when it has no such name. */
    private static Integer motorSpeedId;
    private static Integer batteryCurrentId;

    /**
     * Motor speed, power and battery current, checked on the car while driving (2026-12-28):
     * 3136 and 3628 rpm at 43.6 and 48.7 km/h fit the gear ratio, and the current read as
     * (raw − 5000) / 10 A times the pack voltage matched the power the car reports (112.6 A × 504 V
     * against 52 kW at the motor). A negative current is charging or braking energy coming back.
     */
    private void readDrive(JSONObject root) throws JSONException {
        if (motorSpeedId == null) motorSpeedId = featureId(MOTOR_SPEED, "$Engine");
        if (batteryCurrentId == null) batteryCurrentId = featureId(BATTERY_CURRENT, "$Statistic");
        BydSdk.Device engine = BydSdkProbe.extra(sdk, "engine", "Engine");
        Double power = readDouble(engine.call("getEnginePower"), -150.0, 400.0);
        if (power != null) root.put("powerKw", round1(power));
        if (motorSpeedId != 0) {
            Integer rpm = readInt(engine.call("get", new Class<?>[]{int.class, int.class}, 1012, motorSpeedId),
                    -20_000, 20_000);
            if (rpm != null) root.put("motorRpm", Math.abs(rpm));
        }
        if (batteryCurrentId != 0) {
            BydSdk.Device statistic = sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
            Integer raw = readInt(statistic.call("get", new Class<?>[]{int.class, int.class},
                    BydSdkProbe.STATISTIC_DEVICE_TYPE, batteryCurrentId), 1, 20_000);
            if (raw != null) root.put("batteryA", round1(batteryAmps(raw)));
        }
    }

    static double batteryAmps(int raw) {
        return (raw - 5000) / 10.0;
    }

    private static int featureId(java.util.regex.Pattern name, String group) {
        java.util.Map<String, Integer> ids = BydSdkProbe.featureIds(name, "", group);
        return ids.isEmpty() ? 0 : ids.values().iterator().next();
    }

    /**
     * Doors, bonnet and boot are read with the speed, once a second: the 3D car on the home screen
     * opens them as the real ones open. merge() files them under "body" with the slower body values.
     */
    private void readDoors(JSONObject root) throws JSONException {
        BydSdk.Device bodywork = sdk.device(BydSdkProbe.BODYWORK, BydSdkProbe.BODYWORK_GET);
        List<String> openDoors = new ArrayList<>();
        JSONObject doorParts = new JSONObject();
        for (int i = 0; i < DOOR_NAMES.length; i++) {
            Integer state = readInt(bodywork.call("getDoorState", int.class, i + 1), 0, 1);
            if (state != null) {
                // A part the car did not answer for is left out, so the 3D car keeps it as it was.
                doorParts.put(DOOR_PARTS[i], state == 1);
                if (state == 1) openDoors.add(DOOR_NAMES[i]);
            }
        }
        if (doorParts.length() > 0) {
            root.put(DOORS, new JSONObject()
                    .put("doorsClosed", openDoors.isEmpty())
                    .put("openDoors", new JSONArray(openDoors))
                    .put("doorParts", doorParts));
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
        int maxWindowPct = -1;
        int openWindowCount = 0;
        JSONObject windows = new JSONObject();
        for (int i = 1; i <= 4; i++) {
            Integer pct = readInt(bodywork.call("getWindowOpenPercent", int.class, i), 0, 100);
            if (pct != null) {
                // Order as for the doors and tyres; a closed window reads a few percent.
                windows.put(TYRE_KEYS[i - 1], pct > WINDOW_CLOSED_OFFSET_PCT ? pct : 0);
                if (pct > maxWindowPct) maxWindowPct = pct;
                if (pct > WINDOW_CLOSED_OFFSET_PCT) openWindowCount++;
            }
        }
        if (maxWindowPct >= 0) {
            body.put("windowsClosed", openWindowCount == 0);
            body.put("openWindowCount", openWindowCount);
            body.put("maxWindowPct", maxWindowPct);
            body.put("windows", windows);
        }

        Integer sunroof = readInt(bodywork.call("getSunroofPosition"), 1, 6);
        if (sunroof != null) {
            body.put("sunroofOpen", sunroof != 2);
        }

        Integer powerLevel = readInt(bodywork.call("getPowerLevel"), 0, 5);
        if (powerLevel != null) {
            body.put("powerLevel", powerLevel);
        }

        BydSdk.Reply mode = sdk.device(BydSdkProbe.ENERGY, BydSdkProbe.ENERGY_GET).call("getEnergyMode");
        Integer energyMode = readInt(mode, 0, 50);
        if (energyMode != null) {
            body.put("energyMode", energyMode);
            String name = constantName(BydSdkProbe.ENERGY, "ENERGY_MODE_", energyMode);
            if (name != null) body.put("energyModeName", name);
        }

        if (body.length() > 0) {
            root.put("body", body);
        }
    }

    /** What the car's own SDK calls this number, for example "EV" for ENERGY_MODE_EV; null when it has no name. */
    static String constantName(String className, String prefix, int value) {
        try {
            String found = null;
            for (java.lang.reflect.Field field : Class.forName(className).getFields()) {
                if (!field.getName().startsWith(prefix) || field.getType() != int.class
                        || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                if (field.getInt(null) != value) continue;
                if (found != null) return null; // two names for one number: do not guess
                found = field.getName().substring(prefix.length());
            }
            return found;
        } catch (ReflectiveOperationException | LinkageError missing) {
            return null;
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
