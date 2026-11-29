package uz.bydauto.launcher;

import android.content.Context;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Park-guarded vehicle setting controls (Stage 5) with readback confirmation.
 *
 * <p>Every write enforces a live, fail-closed {@code gear == P && speed <= 0.5 km/h} check
 * in Java before touching the BYD SDK, regardless of UI button state.
 */
final class BydVehicleControl {
    private static final int GEAR_PARK = 1;
    private static final double MAX_PARK_SPEED_KMH = 0.5;
    private static final Class<?>[] ONE_INT = {int.class};

    record RegenCodes(int standardCode, int highCode, boolean resolvedFromSdk) {
        String decode(int raw) {
            if (raw == highCode) return "high";
            if (raw == standardCode) return "standard";
            if (raw > highCode && raw <= 4) return "high";
            if (raw >= 1 && raw < standardCode) return "standard";
            return null;
        }
    }

    private record Reading(Integer value, BydSdk.State state) {}

    private static volatile RegenCodes cachedRegenCodes;
    private final BydSdk sdk;

    BydVehicleControl(Context context) {
        this.sdk = BydSdk.get(context);
    }

    static boolean isParkState(Integer gearCode, Double speedKmh) {
        if (gearCode == null || gearCode != GEAR_PARK) return false;
        if (speedKmh == null || !Double.isFinite(speedKmh)) return false;
        return speedKmh >= 0.0 && speedKmh <= MAX_PARK_SPEED_KMH;
    }

    boolean isSafelyParked() {
        BydSdk.Device gearbox = sdk.device(BydSdkProbe.GEARBOX, BydSdkProbe.GEARBOX_GET);
        BydSdk.Device speedDev = sdk.device(BydSdkProbe.SPEED, BydSdkProbe.SPEED_GET);
        Reading gear = readInt(gearbox.call("getGearboxAutoModeType"), 1, 6);
        Double speed = readDouble(speedDev.call("getCurrentSpeed"), 0.0, 260.0);
        return isParkState(gear.value(), speed);
    }

    /**
     * Resolve BYDAutoSettingDevice's OEM constants for energy recuperation so both reading and
     * writing agree on the exact MCU encoding (e.g. {@code 1/2} on classic DiLink 3.0 vs
     * {@code 2/3} on newer builds).
     */
    static RegenCodes resolveRegenCodes() {
        RegenCodes cached = cachedRegenCodes;
        if (cached != null) return cached;
        int standard = -1;
        int high = -1;
        try {
            Class<?> settingClass = Class.forName(BydClimate.SETTING);
            for (Field field : settingClass.getFields()) {
                int mods = field.getModifiers();
                if (!Modifier.isStatic(mods) || !Modifier.isPublic(mods)) continue;
                if (field.getType() != int.class) continue;
                String name = field.getName().toUpperCase(Locale.ROOT);
                if (!name.contains("ENERGY_FEEDBACK")) continue;
                int value = field.getInt(null);
                if (value < 0 || value > 10) continue;
                if (name.contains("STANDARD") || name.contains("NORMAL") || name.contains("LOW")) {
                    standard = value;
                } else if (name.contains("LARGE") || name.contains("HIGH") || name.contains("STRONG")) {
                    high = value;
                }
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Fall through to DiLink 3.0 default mapping.
        }
        RegenCodes resolved = (standard >= 0 && high >= 0 && standard != high)
                ? new RegenCodes(standard, high, true)
                : new RegenCodes(1, 2, false);
        cachedRegenCodes = resolved;
        return resolved;
    }

    BydClimate.CommandResult setEnergyFeedback(String mode) {
        if (!"standard".equals(mode) && !"high".equals(mode)) {
            return BydClimate.CommandResult.FAILED;
        }
        if (!isSafelyParked()) {
            return BydClimate.CommandResult.PARK_REQUIRED;
        }

        BydSdk.Device setting = sdk.device(BydClimate.SETTING, BydClimate.SETTING_GET);
        Reading current = readEnergyFeedback(setting);
        if (current.value() == null) return unavailable(current.state());

        RegenCodes codes = resolveRegenCodes();
        int target = "high".equals(mode) ? codes.highCode() : codes.standardCode();
        if (current.value() == target) return BydClimate.CommandResult.CONFIRMED;

        BydSdk.Reply write = setting.write("setEnergyFeedback", ONE_INT, target);
        return confirm(write, () -> readEnergyFeedback(setting), target);
    }

    /**
     * Pure EV charge-stop capacity control via {@code BYDAutoChargingDevice}.
     * Never writes to PHEV {@code Setting.setSOCTarget} (which is a 15..70% driving hold target).
     */
    BydClimate.CommandResult setChargeLimit(int pct) {
        if (pct != 80 && pct != 90 && pct != 100) {
            return BydClimate.CommandResult.FAILED;
        }
        if (!isSafelyParked()) {
            return BydClimate.CommandResult.PARK_REQUIRED;
        }

        BydSdk.Device charging = sdk.device(BydSdkProbe.CHARGING, BydSdkProbe.CHARGING_GET);
        Reading current = readChargeStopCapacity(charging);
        if (current.value() == null) return unavailable(current.state());

        if (current.value() == pct) return BydClimate.CommandResult.CONFIRMED;

        // If the trim exposes a master switch, enable it for caps < 100% and disable at 100%.
        Reading sw = readInt(charging.call("getChargeStopSwitchState"), 0, 1);
        if (sw.value() != null) {
            int wantSwitch = pct < 100 ? 1 : 0;
            if (sw.value() != wantSwitch) {
                charging.write("setChargeStopSwitchState", ONE_INT, wantSwitch);
            }
        }

        BydSdk.Reply write = charging.write("setChargeStopCapacityState", ONE_INT, pct);
        return confirm(write, () -> readChargeStopCapacity(charging), pct);
    }

    private static Reading readEnergyFeedback(BydSdk.Device setting) {
        return readInt(setting.call("getEnergyFeedback"), 1, 4);
    }

    private static Reading readChargeStopCapacity(BydSdk.Device charging) {
        return readInt(charging.call("getChargeStopCapacityState"), 50, 100);
    }

    private static Reading readInt(BydSdk.Reply reply, int min, int max) {
        if (reply == null || !reply.isOk()) {
            return new Reading(null, reply != null ? reply.state() : BydSdk.State.ERROR);
        }
        double value = reply.asDouble();
        if (!Double.isFinite(value) || value != Math.rint(value) || value < min || value > max) {
            return new Reading(null, BydSdk.State.NO_DATA);
        }
        return new Reading((int) value, BydSdk.State.OK);
    }

    private static Double readDouble(BydSdk.Reply reply, double min, double max) {
        if (reply == null || !reply.isOk()) return null;
        double value = reply.asDouble();
        if (!Double.isFinite(value) || value < min || value > max) return null;
        return value;
    }

    private static BydClimate.CommandResult unavailable(BydSdk.State state) {
        return state == BydSdk.State.DENIED
                ? BydClimate.CommandResult.DENIED
                : BydClimate.CommandResult.UNAVAILABLE;
    }

    private static BydClimate.CommandResult confirm(BydSdk.Reply write,
                                                    Supplier<Reading> readback, int target) {
        switch (write.state()) {
            case DENIED, SDK_MISSING, METHOD_MISSING, NO_DATA -> { return unavailable(write.state()); }
            case OK -> {
                double code = write.asDouble();
                if (write.value() != null && code != 0 && code != 2) {
                    return BydClimate.CommandResult.FAILED;
                }
            }
            case ERROR, OUTCOME_UNKNOWN -> { }
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            Reading actual = readback.get();
            if (actual.value() != null && actual.value() == target) {
                return BydClimate.CommandResult.CONFIRMED;
            }
            if (attempt == 4) break;
            try {
                Thread.sleep(250);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return BydClimate.CommandResult.UNCONFIRMED;
    }
}
