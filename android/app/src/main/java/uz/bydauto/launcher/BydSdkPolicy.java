package uz.bydauto.launcher;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What the {@code UID 2000} daemon may execute on behalf of the launcher.
 *
 * <ul>
 *   <li>Only BYD SDK device classes ({@code android.hardware.bydauto.*Device}).</li>
 *   <li>Reads: getter-style methods ({@code get*}, {@code is*}, {@code has*}) only.</li>
 *   <li>Writes: an explicit list of the setters the launcher uses, each with its exact
 *       parameter types and argument ranges. Everything else is refused, so a stolen
 *       connection cannot reach unrelated setters such as child locks or windows.</li>
 * </ul>
 *
 * <p>The launcher process uses the same policy, so a request the daemon would refuse is
 * never sent.
 */
final class BydSdkPolicy {
    private static final String DEVICE_PREFIX = "android.hardware.bydauto.";
    private static final Class<?>[] NO_ARGS = new Class<?>[0];
    private static final Class<?>[] ONE_INT = {int.class};
    private static final Class<?>[] TWO_INTS = {int.class, int.class};
    private static final Class<?>[] THREE_INTS = {int.class, int.class, int.class};
    private static final Class<?>[] FOUR_INTS = {int.class, int.class, int.class, int.class};
    private static final int AC_DEVICE_TYPE = 1000;

    private record Rule(Class<?>[] types, Predicate<int[]> arguments) {}

    private static final Map<String, Rule> WRITES = new HashMap<>();

    static {
        String ac = BydClimate.AC;
        String setting = BydClimate.SETTING;
        String charging = BydSdkProbe.CHARGING;
        // control mode: 0 = touch, 1 = voice
        write(ac, "start", ONE_INT, a -> isControl(a[0]));
        write(ac, "stop", ONE_INT, a -> isControl(a[0]));
        write(ac, "setAcTemperature", FOUR_INTS, a -> a[0] == 1
                && (between(a[1], 17, 33) || between(a[1], 64, 91)) && isControl(a[2]) && a[3] >= 0);
        write(ac, "setAcWindLevel", TWO_INTS, a -> isControl(a[0]) && between(a[1], 1, 7));
        write(ac, "setAcWindMode", TWO_INTS, a -> isControl(a[0]) && between(a[1], 1, 5));
        write(ac, "setAcCycleMode", TWO_INTS, a -> isControl(a[0]) && between(a[1], 0, 1));
        write(ac, "setAcDefrostState", THREE_INTS,
                a -> isControl(a[0]) && between(a[1], 1, 2) && between(a[2], 0, 1));
        write(ac, "setAcTemperatureControlMode", TWO_INTS, a -> isControl(a[0]) && between(a[1], 0, 1));
        write(ac, "set", THREE_INTS, a -> a[0] == AC_DEVICE_TYPE
                && BydClimate.genericSetFeatureIds().contains(a[1]) && between(a[2], 0, 7));
        write(setting, "setSeatHeatingState", TWO_INTS, a -> between(a[0], 1, 2) && between(a[1], 1, 3));
        write(setting, "setSeatVentilatingState", TWO_INTS, a -> between(a[0], 1, 2) && between(a[1], 1, 3));
        write(setting, "setEnergyFeedback", ONE_INT, a -> between(a[0], 1, 4));
        write(charging, "setChargeStopSwitchState", ONE_INT, a -> between(a[0], 0, 1));
        write(charging, "setChargeStopCapacityState", ONE_INT, a -> between(a[0], 50, 100));
    }

    private BydSdkPolicy() {}

    private static void write(String className, String method, Class<?>[] types, Predicate<int[]> arguments) {
        WRITES.put(className + '#' + method, new Rule(types, arguments));
    }

    static boolean deviceAllowed(String className) {
        return className != null && className.startsWith(DEVICE_PREFIX)
                && className.endsWith("Device") && className.matches("[A-Za-z0-9_.]+");
    }

    /** Null when the call is allowed, otherwise a short reason for the daemon log. */
    static String check(String className, String method, Class<?>[] types, Object[] arguments,
                        boolean write) {
        if (!deviceAllowed(className)) return "device not allowed";
        if (method == null || method.isEmpty()) return "method missing";
        Class<?>[] parameters = types != null ? types : NO_ARGS;
        if (!write) {
            return isGetter(method) ? null : "not a getter";
        }
        Rule rule = WRITES.get(className + '#' + method);
        if (rule == null) return "write not allowed";
        if (!Arrays.equals(rule.types(), parameters)) return "write signature not allowed";
        int[] values = new int[parameters.length];
        for (int i = 0; i < values.length; i++) {
            if (arguments == null || i >= arguments.length || !(arguments[i] instanceof Integer value)) {
                return "write argument not allowed";
            }
            values[i] = value;
        }
        return rule.arguments().test(values) ? null : "write argument out of range";
    }

    static Set<String> writeMethods() {
        return WRITES.keySet();
    }

    private static boolean isGetter(String method) {
        return (method.startsWith("get") || method.startsWith("is") || method.startsWith("has"))
                && method.matches("[A-Za-z0-9_]+");
    }

    private static boolean isControl(int mode) {
        return mode == 0 || mode == 1;
    }

    private static boolean between(int value, int min, int max) {
        return value >= min && value <= max;
    }
}
