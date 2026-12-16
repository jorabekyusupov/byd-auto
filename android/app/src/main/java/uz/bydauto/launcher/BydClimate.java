package uz.bydauto.launcher;

import android.content.Context;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

final class BydClimate {
    static final String AC = "android.hardware.bydauto.ac.BYDAutoAcDevice";
    static final String SETTING = "android.hardware.bydauto.setting.BYDAutoSettingDevice";
    static final String AC_GET = "android.permission.BYDAUTO_AC_GET";
    static final String SETTING_GET = "android.permission.BYDAUTO_SETTING_GET";
    private static final int DRIVER = 1;
    private static final int PASSENGER = 2;
    private static final int TOUCH_CONTROL = 0;
    private static final int AC_DEVICE_TYPE = 1000;
    private static final int FALLBACK_AC_WIND_LEVEL_SET = 0x1DE0000C;
    private static final int FALLBACK_AC_CYCLE_MODE_SET = 501219355;
    private static final int FALLBACK_AC_DEFROST_FRONT_SET = 501219362;
    private static final int FALLBACK_AC_DEFROST_REAR_SET = 501219357;
    private static final Class<?>[] ONE_INT = {int.class};
    private static final Class<?>[] TWO_INTS = {int.class, int.class};
    private static final Class<?>[] THREE_INTS = {int.class, int.class, int.class};
    private static final Class<?>[] FOUR_INTS = {int.class, int.class, int.class, int.class};
    /** 3 s readback window: some ECUs apply climate changes after more than a second. */
    private static final int READBACK_ATTEMPTS = 12;
    private static final long READBACK_INTERVAL_MS = 250L;
    private static volatile Set<Integer> genericSetFeatureIds;

    enum CommandResult { CONFIRMED, DENIED, UNAVAILABLE, FAILED, UNCONFIRMED, CANCELLED }

    enum TemperatureUnit {
        CELSIUS("°C", 17, 33), FAHRENHEIT("°F", 64, 91);

        final String symbol;
        final int min;
        final int max;

        TemperatureUnit(String symbol, int min, int max) {
            this.symbol = symbol;
            this.min = min;
            this.max = max;
        }

        boolean contains(int value) {
            return value >= min && value <= max;
        }
    }

    private record Reading(Integer value, BydSdk.State state) {}

    private final BydSdk sdk;

    BydClimate(Context context) {
        sdk = BydSdk.get(context);
    }

    String snapshot() {
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        BydSdk.Device setting = sdk.device(SETTING, SETTING_GET);
        Reading power = power(ac);
        Reading temperature = temperature(ac);
        Reading driverHeat = seat(setting, DRIVER, true);
        Reading driverVent = seat(setting, DRIVER, false);
        Reading passengerHeat = seat(setting, PASSENGER, true);
        Reading passengerVent = seat(setting, PASSENGER, false);
        Reading fanLevel = readInt(ac.call("getAcWindLevel"), 0, 7);
        Reading windMode = readInt(ac.call("getAcWindMode"), 1, 5);
        Reading cycleMode = readInt(ac.call("getAcCycleMode"), 0, 1);
        Reading syncMode = readInt(ac.call("getAcTemperatureControlMode"), 0, 1);
        Reading frontDefrost = readInt(ac.call("getAcDefrostState", int.class, 1), 0, 1);
        Reading rearDefrost = readInt(ac.call("getAcDefrostState", int.class, 2), 0, 1);
        Reading steeringHeat = readInt(setting.call("getSteeringWheelHeatingState"), 0, 1);
        try {
            JSONObject result = new JSONObject()
                    .put("status", status(power, temperature, driverHeat, driverVent, passengerHeat, passengerVent))
                    .put("power", power.value())
                    .put("temperature", temperature.value())
                    .put("driverHeat", driverHeat.value())
                    .put("driverVent", driverVent.value())
                    .put("passengerHeat", passengerHeat.value())
                    .put("passengerVent", passengerVent.value());
            if (fanLevel.value() != null) result.put("fanLevel", fanLevel.value());
            if (windMode.value() != null) result.put("windMode", decodeWindMode(windMode.value()));
            if (cycleMode.value() != null) result.put("cycleMode", cycleMode.value() == 1 ? "internal" : "external");
            // OEM BYDAutoAcDevice: 0 = TOGETHER (SYNC on), 1 = SEPARATE (SYNC off).
            if (syncMode.value() != null) result.put("sync", syncMode.value() == 0);
            if (frontDefrost.value() != null) result.put("frontDefrost", frontDefrost.value() == 1);
            if (rearDefrost.value() != null) result.put("rearDefrost", rearDefrost.value() == 1);
            if (steeringHeat.value() != null) result.put("steeringHeat", steeringHeat.value() == 1);
            result.put("capabilities", new JSONObject()
                    .put("windLevel", fanLevel.value() != null)
                    .put("windMode", windMode.value() != null)
                    .put("cycleMode", cycleMode.value() != null)
                    .put("sync", syncMode.value() != null)
                    .put("frontDefrost", frontDefrost.value() != null)
                    .put("rearDefrost", rearDefrost.value() != null)
                    .put("auto", false)
                    .put("steeringHeat", false));
            if (temperature.value() != null) {
                TemperatureUnit unit = temperatureUnit(temperature.value());
                result.put("unit", unit.symbol).put("min", unit.min).put("max", unit.max);
            }
            return result.toString();
        } catch (JSONException impossible) {
            return "{\"status\":\"no_data\"}";
        }
    }

    static String decodeWindMode(int code) {
        return switch (code) {
            case 1 -> "face";
            case 2 -> "face_foot";
            case 3 -> "foot";
            case 4, 5 -> "defrost_foot";
            default -> "face";
        };
    }

    static int encodeWindMode(String mode) {
        if (mode == null) return -1;
        return switch (mode) {
            case "face" -> 1;
            case "face_foot" -> 2;
            case "foot" -> 3;
            case "defrost_foot" -> 4;
            default -> -1;
        };
    }

    static int encodeCycleMode(String mode) {
        if ("external".equals(mode)) return 0;
        if ("internal".equals(mode)) return 1;
        return -1;
    }

    Map<String, BydTelemetry.Check> probe() {
        Map<String, BydTelemetry.Check> checks = new LinkedHashMap<>();
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        BydSdk.Device setting = sdk.device(SETTING, SETTING_GET);
        recordCheck(checks, "AC.getAcStartState", ac.call("getAcStartState"));
        recordCheck(checks, "AC.getTemprature(1)", ac.call("getTemprature", int.class, DRIVER));
        recordCheck(checks, "AC.getTemperatureUnit", ac.call("getTemperatureUnit"));
        recordCheck(checks, "Setting.getSeatHeatingState(1)", setting.call("getSeatHeatingState", int.class, DRIVER));
        recordCheck(checks, "Setting.getSeatVentilatingState(1)", setting.call("getSeatVentilatingState", int.class, DRIVER));
        recordCheck(checks, "Setting.getSeatHeatingState(2)", setting.call("getSeatHeatingState", int.class, PASSENGER));
        recordCheck(checks, "Setting.getSeatVentilatingState(2)", setting.call("getSeatVentilatingState", int.class, PASSENGER));
        return checks;
    }

    private static void recordCheck(Map<String, BydTelemetry.Check> checks,
                                    String name, BydSdk.Reply reply) {
        Double raw = reply.number();
        BydSdk.State state = reply.state();
        if (state == BydSdk.State.OK
                && (raw == null || !Double.isFinite(raw) || raw < 0
                        || raw == 65_535 || raw == 1_048_575)) {
            state = BydSdk.State.NO_DATA;
        }
        checks.put(name, new BydTelemetry.Check(state, raw));
    }

    CommandResult setPower(boolean on) {
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        Reading current = power(ac);
        int target = on ? 1 : 0;
        if (current.value() == null) return unavailable(current.state());
        if (current.value() == target) return CommandResult.CONFIRMED;
        BydSdk.Reply reply = ac.write(on ? "start" : "stop", ONE_INT, TOUCH_CONTROL);
        return confirm(reply, () -> power(ac), target);
    }

    CommandResult stepTemperature(int step) {
        if (step != -1 && step != 1) return CommandResult.FAILED;
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        Reading power = power(ac);
        if (power.value() == null) return unavailable(power.state());
        if (power.value() == 0) return CommandResult.UNAVAILABLE;

        Reading current = temperature(ac);
        if (current.value() == null) return unavailable(current.state());
        TemperatureUnit unit = temperatureUnit(current.value());
        int target = current.value() + step;
        if (unit == null || !unit.contains(target)) return CommandResult.FAILED;

        BydSdk.Reply unitReply = ac.call("getTemperatureUnit");
        if (unitReply.state() == BydSdk.State.DENIED) return CommandResult.DENIED;
        int effectiveUnit = resolveTemperatureUnit(unitReply, unit);
        if (effectiveUnit < 0) return CommandResult.FAILED;

        BydSdk.Reply reply = ac.write("setAcTemperature", FOUR_INTS,
                DRIVER, target, TOUCH_CONTROL, effectiveUnit);
        return confirm(reply, () -> temperature(ac), target);
    }

    /**
     * Resolve the OEM unit argument for {@code setAcTemperature}. Per BYD SDK semantics,
     * {@code 0} is Fahrenheit and any non-zero value is Celsius. Preserve the reported
     * non-zero code verbatim when it agrees with the live dial band; refuse on scale
     * disagreement; fall back to the disjoint dial band when the unit getter is absent.
     */
    static int resolveTemperatureUnit(BydSdk.Reply unitReply, TemperatureUnit dialUnit) {
        if (unitReply != null && unitReply.isOk()) {
            double raw = unitReply.asDouble();
            if (Double.isFinite(raw) && raw == Math.rint(raw)
                    && raw >= 0 && raw < 65_535) {
                int reported = (int) raw;
                boolean reportedFahrenheit = reported == 0;
                if (reportedFahrenheit != (dialUnit == TemperatureUnit.FAHRENHEIT)) {
                    return -1;
                }
                return reported;
            }
        }
        return dialUnit == TemperatureUnit.FAHRENHEIT ? 0 : 1;
    }

    CommandResult setSeat(int position, boolean heat, int level) {
        if ((position != DRIVER && position != PASSENGER) || level < 0 || level > 2) {
            return CommandResult.FAILED;
        }
        BydSdk.Device setting = sdk.device(SETTING, SETTING_GET);
        Reading current = seat(setting, position, heat);
        if (current.value() == null) return unavailable(current.state());
        if (current.value() == level) return CommandResult.CONFIRMED;
        String setter = heat ? "setSeatHeatingState" : "setSeatVentilatingState";
        BydSdk.Reply reply = setting.write(setter, TWO_INTS, position, level + 1);
        return confirm(reply, () -> seat(setting, position, heat), level);
    }

    CommandResult setWindLevel(int level) {
        if (level < 1 || level > 7) return CommandResult.FAILED;
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        Reading power = power(ac);
        if (power.value() == null) return unavailable(power.state());
        if (power.value() == 0) return CommandResult.UNAVAILABLE;

        Reading current = windLevel(ac);
        if (current.value() == null) return unavailable(current.state());
        if (current.value() == level) return CommandResult.CONFIRMED;

        BydSdk.Reply reply = ac.write("setAcWindLevel", TWO_INTS, TOUCH_CONTROL, level);
        if (methodAbsent(reply)) {
            int featureId = resolveAcFeatureId("AC_WIND_LEVEL_SET", FALLBACK_AC_WIND_LEVEL_SET);
            reply = ac.write("set", THREE_INTS, AC_DEVICE_TYPE, featureId, level);
        }
        return confirm(reply, () -> windLevel(ac), level);
    }

    CommandResult setWindMode(String mode) {
        int target = encodeWindMode(mode);
        if (target < 0) return CommandResult.FAILED;
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        Reading power = power(ac);
        if (power.value() == null) return unavailable(power.state());
        if (power.value() == 0) return CommandResult.UNAVAILABLE;

        Reading current = windMode(ac);
        if (current.value() == null) return unavailable(current.state());
        if (mode.equals(decodeWindMode(current.value()))) return CommandResult.CONFIRMED;

        BydSdk.Reply reply = ac.write("setAcWindMode", TWO_INTS, TOUCH_CONTROL, target);
        return confirmMatch(reply, () -> windMode(ac), value -> mode.equals(decodeWindMode(value)));
    }

    CommandResult setCycleMode(String mode) {
        int target = encodeCycleMode(mode);
        if (target < 0) return CommandResult.FAILED;
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        Reading current = cycleMode(ac);
        if (current.value() == null) return unavailable(current.state());
        if (current.value() == target) return CommandResult.CONFIRMED;

        BydSdk.Reply reply = ac.write("setAcCycleMode", TWO_INTS, TOUCH_CONTROL, target);
        if (methodAbsent(reply)) {
            int featureId = resolveAcFeatureId("AC_CYCLE_MODE_SET", FALLBACK_AC_CYCLE_MODE_SET);
            reply = ac.write("set", THREE_INTS, AC_DEVICE_TYPE, featureId, target);
        }
        return confirm(reply, () -> cycleMode(ac), target);
    }

    CommandResult setDefrost(int area, boolean on) {
        if (area != 1 && area != 2) return CommandResult.FAILED;
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        if (area == 1) {
            Reading power = power(ac);
            if (power.value() == null) return unavailable(power.state());
            if (power.value() == 0) return CommandResult.UNAVAILABLE;
        }
        int target = on ? 1 : 0;
        Reading current = defrost(ac, area);
        if (current.value() == null) return unavailable(current.state());
        if (current.value() == target) return CommandResult.CONFIRMED;

        BydSdk.Reply reply = ac.write("setAcDefrostState", THREE_INTS, TOUCH_CONTROL, area, target);
        if (methodAbsent(reply)) {
            int featureId = area == 1
                    ? resolveAcFeatureId("AC_DEFROST_FRONT_SET", FALLBACK_AC_DEFROST_FRONT_SET)
                    : resolveAcFeatureId("AC_DEFROST_REAR_SET", FALLBACK_AC_DEFROST_REAR_SET);
            reply = ac.write("set", THREE_INTS, AC_DEVICE_TYPE, featureId, target);
        }
        return confirm(reply, () -> defrost(ac, area), target);
    }

    CommandResult setSync(boolean synced) {
        BydSdk.Device ac = sdk.device(AC, AC_GET);
        Reading power = power(ac);
        if (power.value() == null) return unavailable(power.state());
        if (power.value() == 0) return CommandResult.UNAVAILABLE;

        // OEM BYDAutoAcDevice: 0 = TOGETHER (SYNC on), 1 = SEPARATE (SYNC off).
        int target = synced ? 0 : 1;
        Reading current = syncMode(ac);
        if (current.value() == null) return unavailable(current.state());
        if (current.value() == target) return CommandResult.CONFIRMED;

        BydSdk.Reply reply = ac.write("setAcTemperatureControlMode", TWO_INTS, TOUCH_CONTROL, target);
        return confirm(reply, () -> syncMode(ac), target);
    }

    /**
     * The generic {@code set(1000, featureId, value)} path is used only when the named
     * setter does not exist on this firmware. A setter that exists but did not confirm may
     * still apply late, so it is never followed by a second write.
     */
    static boolean methodAbsent(BydSdk.Reply reply) {
        return reply.state() == BydSdk.State.METHOD_MISSING;
    }

    /** Feature ids the generic AC setter may target (see {@link BydSdkPolicy}). */
    static Set<Integer> genericSetFeatureIds() {
        Set<Integer> ids = genericSetFeatureIds;
        if (ids != null) return ids;
        ids = Set.of(
                resolveAcFeatureId("AC_WIND_LEVEL_SET", FALLBACK_AC_WIND_LEVEL_SET),
                resolveAcFeatureId("AC_CYCLE_MODE_SET", FALLBACK_AC_CYCLE_MODE_SET),
                resolveAcFeatureId("AC_DEFROST_FRONT_SET", FALLBACK_AC_DEFROST_FRONT_SET),
                resolveAcFeatureId("AC_DEFROST_REAR_SET", FALLBACK_AC_DEFROST_REAR_SET));
        genericSetFeatureIds = ids;
        return ids;
    }

    static int resolveAcFeatureId(String fieldName, int fallback) {
        String[] candidates = {
                "android.hardware.bydauto.BYDAutoFeatureIds$Ac",
                "android.hardware.bydauto.BYDAutoFeatureIds"
        };
        for (String cls : candidates) {
            try {
                Class<?> type = Class.forName(cls);
                Field field = type.getField(fieldName);
                int id = field.getInt(null);
                if (id != 0) return id;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Fall through to next candidate or verified fallback constant.
            }
        }
        return fallback;
    }

    private static Reading windLevel(BydSdk.Device ac) {
        return readInt(ac.call("getAcWindLevel"), 0, 7);
    }

    private static Reading windMode(BydSdk.Device ac) {
        return readInt(ac.call("getAcWindMode"), 1, 5);
    }

    private static Reading cycleMode(BydSdk.Device ac) {
        return readInt(ac.call("getAcCycleMode"), 0, 1);
    }

    private static Reading defrost(BydSdk.Device ac, int area) {
        return readInt(ac.call("getAcDefrostState", int.class, area), 0, 1);
    }

    private static Reading syncMode(BydSdk.Device ac) {
        return readInt(ac.call("getAcTemperatureControlMode"), 0, 1);
    }

    private static Reading power(BydSdk.Device ac) {
        return readInt(ac.call("getAcStartState"), 0, 1);
    }

    private static Reading temperature(BydSdk.Device ac) {
        Reading reading = readInt(ac.call("getTemprature", int.class, DRIVER),
                TemperatureUnit.CELSIUS.min, TemperatureUnit.FAHRENHEIT.max);
        if (reading.value() != null && temperatureUnit(reading.value()) == null) {
            return new Reading(null, BydSdk.State.NO_DATA);
        }
        return reading;
    }

    private static TemperatureUnit temperatureUnit(int value) {
        if (TemperatureUnit.CELSIUS.contains(value)) return TemperatureUnit.CELSIUS;
        if (TemperatureUnit.FAHRENHEIT.contains(value)) return TemperatureUnit.FAHRENHEIT;
        return null;
    }

    private static Reading seat(BydSdk.Device setting, int position, boolean heat) {
        String getter = heat ? "getSeatHeatingState" : "getSeatVentilatingState";
        Reading reading = readInt(setting.call(getter, int.class, position), 1, 3);
        // The SDK reports off, low and high as 1, 2 and 3.
        return reading.value() == null ? reading : new Reading(reading.value() - 1, reading.state());
    }

    private static Reading readInt(BydSdk.Reply reply, int min, int max) {
        if (!reply.isOk()) return new Reading(null, reply.state());
        double value = reply.asDouble();
        if (!(value >= min && value <= max) || value != Math.rint(value)) {
            return new Reading(null, BydSdk.State.NO_DATA);
        }
        return new Reading((int) value, BydSdk.State.OK);
    }

    private static String status(Reading... readings) {
        boolean denied = false;
        boolean present = false;
        for (Reading reading : readings) {
            if (reading.value() != null) return "ready";
            denied |= reading.state() == BydSdk.State.DENIED;
            present |= reading.state() != BydSdk.State.SDK_MISSING && reading.state() != BydSdk.State.METHOD_MISSING;
        }
        if (denied) return "denied";
        return present ? "no_data" : "unavailable";
    }

    private static CommandResult unavailable(BydSdk.State state) {
        return state == BydSdk.State.DENIED ? CommandResult.DENIED : CommandResult.UNAVAILABLE;
    }

    private static CommandResult confirm(BydSdk.Reply write, Supplier<Reading> readback, int target) {
        return confirmMatch(write, readback, value -> value == target);
    }

    private static CommandResult confirmMatch(BydSdk.Reply write, Supplier<Reading> readback,
                                              IntPredicate matches) {
        switch (write.state()) {
            case DENIED, SDK_MISSING, METHOD_MISSING, NO_DATA, NOT_SENT -> {
                return unavailable(write.state());
            }
            case OK -> {
                // An SDK command can report success before the vehicle changes state.
                // The timeout code (2) also leaves the outcome uncertain.
                double code = write.asDouble();
                if (write.value() != null && code != 0 && code != 2) return CommandResult.FAILED;
            }
            case ERROR, OUTCOME_UNKNOWN -> { }
        }

        for (int attempt = 0; attempt < READBACK_ATTEMPTS; attempt++) {
            Reading actual = readback.get();
            if (actual.value() != null && matches.test(actual.value())) return CommandResult.CONFIRMED;
            if (attempt == READBACK_ATTEMPTS - 1) break;
            try {
                Thread.sleep(READBACK_INTERVAL_MS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return CommandResult.UNCONFIRMED;
    }
}
