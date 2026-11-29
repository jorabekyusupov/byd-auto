package uz.bydauto.launcher;

import android.content.Context;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.function.Supplier;

final class BydClimate {
    private static final String AC = "android.hardware.bydauto.ac.BYDAutoAcDevice";
    private static final String SETTING = "android.hardware.bydauto.setting.BYDAutoSettingDevice";
    private static final String AC_GET = "android.permission.BYDAUTO_AC_GET";
    private static final String SETTING_GET = "android.permission.BYDAUTO_SETTING_GET";
    private static final int DRIVER = 1;
    private static final int PASSENGER = 2;
    private static final int TOUCH_CONTROL = 0;
    private static final Class<?>[] ONE_INT = {int.class};
    private static final Class<?>[] TWO_INTS = {int.class, int.class};
    private static final Class<?>[] FOUR_INTS = {int.class, int.class, int.class, int.class};

    enum CommandResult { CONFIRMED, DENIED, UNAVAILABLE, FAILED, UNCONFIRMED, CANCELLED }

    private enum TemperatureUnit {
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
        try {
            JSONObject result = new JSONObject()
                    .put("status", status(power, temperature, driverHeat, driverVent, passengerHeat, passengerVent))
                    .put("power", power.value())
                    .put("temperature", temperature.value())
                    .put("driverHeat", driverHeat.value())
                    .put("driverVent", driverVent.value())
                    .put("passengerHeat", passengerHeat.value())
                    .put("passengerVent", passengerVent.value());
            if (temperature.value() != null) {
                TemperatureUnit unit = temperatureUnit(temperature.value());
                result.put("unit", unit.symbol).put("min", unit.min).put("max", unit.max);
            }
            return result.toString();
        } catch (JSONException impossible) {
            return "{\"status\":\"no_data\"}";
        }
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
        Reading sdkUnit = readInt(ac.call("getTemperatureUnit"), 0, 1);
        if (sdkUnit.value() == null) return unavailable(sdkUnit.state());
        int target = current.value() + step;
        if ((sdkUnit.value() == 0) != (unit == TemperatureUnit.FAHRENHEIT)
                || !unit.contains(target)) return CommandResult.FAILED;

        BydSdk.Reply reply = ac.write("setAcTemperature", FOUR_INTS,
                DRIVER, target, TOUCH_CONTROL, sdkUnit.value());
        return confirm(reply, () -> temperature(ac), target);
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
        switch (write.state()) {
            case DENIED, SDK_MISSING, METHOD_MISSING, NO_DATA -> { return unavailable(write.state()); }
            case OK -> {
                // An SDK command can report success before the vehicle changes state.
                // The timeout code (2) also leaves the outcome uncertain.
                double code = write.asDouble();
                if (write.value() != null && code != 0 && code != 2) return CommandResult.FAILED;
            }
            case ERROR, OUTCOME_UNKNOWN -> { }
        }

        for (int attempt = 0; attempt < 5; attempt++) {
            Reading actual = readback.get();
            if (actual.value() != null && actual.value() == target) return CommandResult.CONFIRMED;
            if (attempt == 4) break;
            try {
                Thread.sleep(250);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return CommandResult.UNCONFIRMED;
    }
}
