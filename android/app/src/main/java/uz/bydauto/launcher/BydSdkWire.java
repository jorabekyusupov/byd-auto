package uz.bydauto.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * JSON wire format shared by the app process and the {@code UID 2000} SDK daemon.
 *
 * <p>Only the argument shapes used by the vehicle SDK are supported: primitives,
 * Strings, primitive arrays and {@code byte[]}. Any other parameter type is rejected,
 * so a request cannot make the daemon load arbitrary classes.
 */
final class BydSdkWire {
    private static final SecureRandom RANDOM = new SecureRandom();

    private BydSdkWire() {}

    static String newNonce() {
        byte[] nonce = new byte[18];
        RANDOM.nextBytes(nonce);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
    }

    /** HMAC-SHA256 of {@code label|first|second} keyed by the per-process token. */
    static String proof(String token, String label, String first, String second) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(token.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((label + '|' + first + '|' + second)
                    .getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException("HmacSHA256 unavailable", impossible);
        }
    }

    static boolean proofMatches(String received, String expected) {
        if (received == null || expected == null) return false;
        return MessageDigest.isEqual(received.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }

    static JSONArray encodeTypes(Class<?>[] types) {
        JSONArray array = new JSONArray();
        if (types == null) return array;
        for (Class<?> type : types) array.put(typeName(type));
        return array;
    }

    static JSONArray encodeArguments(Object[] arguments) throws JSONException {
        JSONArray array = new JSONArray();
        if (arguments == null) return array;
        for (Object argument : arguments) array.put(encodeValue(argument));
        return array;
    }

    static Class<?>[] decodeTypes(JSONArray array) throws JSONException {
        if (array == null || array.length() == 0) return new Class<?>[0];
        Class<?>[] types = new Class<?>[array.length()];
        for (int i = 0; i < array.length(); i++) types[i] = decodeType(array.getString(i));
        return types;
    }

    static Object[] decodeArguments(JSONArray array, Class<?>[] types) throws JSONException {
        Class<?>[] parameters = types != null ? types : new Class<?>[0];
        Object[] arguments = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            Object raw = array != null && i < array.length() ? array.get(i) : JSONObject.NULL;
            arguments[i] = decodeValue(raw, parameters[i]);
        }
        return arguments;
    }

    static JSONObject encodeReply(BydSdk.Reply reply) throws JSONException {
        JSONObject object = new JSONObject();
        Object encoded = encodeValue(reply.value());
        BydSdk.State state = reply.state();
        if (state == BydSdk.State.OK && reply.value() != null && encoded == JSONObject.NULL) {
            // A non-finite numeric return (NaN/Infinity) carries no usable reading.
            state = BydSdk.State.NO_DATA;
        }
        object.put("state", state.name());
        object.put("value", encoded);
        if (reply.deadBinder()) object.put("deadBinder", true);
        return object;
    }

    static BydSdk.Reply decodeReply(JSONObject object) {
        BydSdk.State state;
        try {
            state = BydSdk.State.valueOf(object.optString("state", "ERROR"));
        } catch (IllegalArgumentException invalid) {
            state = BydSdk.State.ERROR;
        }
        Object value = null;
        if (object.has("value") && !object.isNull("value")) {
            Object raw = object.opt("value");
            if (raw instanceof Number number) {
                value = number.doubleValue();
            } else if (raw instanceof Boolean) {
                value = raw;
            } else if (raw instanceof String text) {
                if (text.startsWith("base64:")) {
                    try {
                        value = Base64.getDecoder().decode(
                                text.substring("base64:".length()));
                    } catch (IllegalArgumentException invalid) {
                        value = text;
                    }
                } else {
                    value = text;
                }
            } else if (raw instanceof JSONArray array) {
                value = decodeArray(array);
            } else {
                value = String.valueOf(raw);
            }
        }
        return new BydSdk.Reply(state, value, object.optBoolean("deadBinder", false));
    }

    static Object encodeValue(Object value) throws JSONException {
        if (value == null) return JSONObject.NULL;
        if (value instanceof Double number) {
            return Double.isFinite(number) ? number : JSONObject.NULL;
        }
        if (value instanceof Float number) {
            return Float.isFinite(number) ? number : JSONObject.NULL;
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof String) {
            return value;
        }
        if (value instanceof Class<?> type) return "class:" + typeName(type);
        if (value instanceof int[] values) {
            JSONArray array = new JSONArray();
            for (int item : values) array.put(item);
            return array;
        }
        if (value instanceof long[] values) {
            JSONArray array = new JSONArray();
            for (long item : values) array.put(item);
            return array;
        }
        if (value instanceof double[] values) {
            JSONArray array = new JSONArray();
            for (double item : values) array.put(Double.isFinite(item) ? item : JSONObject.NULL);
            return array;
        }
        if (value instanceof float[] values) {
            JSONArray array = new JSONArray();
            for (float item : values) array.put(Float.isFinite(item) ? item : JSONObject.NULL);
            return array;
        }
        if (value instanceof boolean[] values) {
            JSONArray array = new JSONArray();
            for (boolean item : values) array.put(item);
            return array;
        }
        if (value instanceof byte[] values) {
            return "base64:" + Base64.getEncoder().encodeToString(values);
        }
        Double number = BydSdk.asNumber(value);
        if (number != null) return Double.isFinite(number) ? number : JSONObject.NULL;
        return String.valueOf(value);
    }

    static String typeName(Class<?> type) {
        if (type == null) return "java.lang.Object";
        if (type == int.class) return "int";
        if (type == long.class) return "long";
        if (type == double.class) return "double";
        if (type == float.class) return "float";
        if (type == boolean.class) return "boolean";
        if (type == byte.class) return "byte";
        if (type == short.class) return "short";
        if (type == char.class) return "char";
        if (type == void.class) return "void";
        if (type == int[].class) return "int[]";
        if (type == long[].class) return "long[]";
        if (type == double[].class) return "double[]";
        if (type == float[].class) return "float[]";
        if (type == boolean[].class) return "boolean[]";
        if (type == byte[].class) return "byte[]";
        if (type == Class.class) return "class";
        return type.getName();
    }

    static Class<?> decodeType(String name) throws JSONException {
        if (name == null) return Object.class;
        return switch (name) {
            case "int" -> int.class;
            case "long" -> long.class;
            case "double" -> double.class;
            case "float" -> float.class;
            case "boolean" -> boolean.class;
            case "byte" -> byte.class;
            case "short" -> short.class;
            case "char" -> char.class;
            case "void" -> void.class;
            case "int[]" -> int[].class;
            case "long[]" -> long[].class;
            case "double[]" -> double[].class;
            case "float[]" -> float[].class;
            case "boolean[]" -> boolean[].class;
            case "byte[]" -> byte[].class;
            case "java.lang.String" -> String.class;
            // The parameter that says which number type a feature read should return.
            case "class" -> Class.class;
            default -> throw new JSONException("Unsupported parameter type: " + name);
        };
    }

    private static Object decodeValue(Object raw, Class<?> type) throws JSONException {
        if (raw == null || raw == JSONObject.NULL) return null;
        if (type == int.class || type == Integer.class) return (int) number(raw);
        if (type == long.class || type == Long.class) return (long) number(raw);
        if (type == double.class || type == Double.class) return number(raw);
        if (type == float.class || type == Float.class) return (float) number(raw);
        if (type == short.class || type == Short.class) return (short) number(raw);
        if (type == byte.class || type == Byte.class) return (byte) number(raw);
        if (type == boolean.class || type == Boolean.class) {
            return raw instanceof Boolean bool ? bool : Boolean.parseBoolean(String.valueOf(raw));
        }
        if (type == char.class || type == Character.class) {
            String text = String.valueOf(raw);
            return text.isEmpty() ? '\0' : text.charAt(0);
        }
        if (type == String.class) return String.valueOf(raw);
        if (type == Class.class) {
            // Only the number types a read can ask for; never a class looked up by name.
            return switch (String.valueOf(raw)) {
                case "class:int" -> int.class;
                case "class:long" -> long.class;
                case "class:double" -> double.class;
                case "class:float" -> float.class;
                default -> throw new JSONException("Unsupported class argument: " + raw);
            };
        }
        if (type == int[].class) {
            JSONArray array = (JSONArray) raw;
            int[] values = new int[array.length()];
            for (int i = 0; i < values.length; i++) values[i] = (int) number(array.get(i));
            return values;
        }
        if (type == long[].class) {
            JSONArray array = (JSONArray) raw;
            long[] values = new long[array.length()];
            for (int i = 0; i < values.length; i++) values[i] = (long) number(array.get(i));
            return values;
        }
        if (type == double[].class) {
            JSONArray array = (JSONArray) raw;
            double[] values = new double[array.length()];
            for (int i = 0; i < values.length; i++) values[i] = number(array.get(i));
            return values;
        }
        if (type == float[].class) {
            JSONArray array = (JSONArray) raw;
            float[] values = new float[array.length()];
            for (int i = 0; i < values.length; i++) values[i] = (float) number(array.get(i));
            return values;
        }
        if (type == boolean[].class) {
            JSONArray array = (JSONArray) raw;
            boolean[] values = new boolean[array.length()];
            for (int i = 0; i < values.length; i++) {
                Object item = array.get(i);
                values[i] = item instanceof Boolean bool ? bool
                        : Boolean.parseBoolean(String.valueOf(item));
            }
            return values;
        }
        if (type == byte[].class) {
            String text = String.valueOf(raw);
            return text.startsWith("base64:")
                    ? Base64.getDecoder().decode(text.substring("base64:".length()))
                    : text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        return raw;
    }

    private static double number(Object raw) {
        if (raw instanceof Number number) return number.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(raw));
        } catch (NumberFormatException invalid) {
            return 0.0;
        }
    }

    private static double[] decodeArray(JSONArray array) {
        double[] values = new double[array.length()];
        for (int i = 0; i < values.length; i++) {
            values[i] = array.isNull(i) ? Double.NaN : number(array.opt(i));
        }
        return values;
    }
}
