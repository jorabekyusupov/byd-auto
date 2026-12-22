package uz.bydauto.launcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lists the key presses that reach the launcher, to learn which steering wheel buttons a
 * third-party app can see on this head unit. Main thread only.
 */
final class WheelKeyLog {
    private static final int MAX_LINES = 8;
    private static final long LONG_PRESS_MS = 600;
    /** Codes the BYD framework was seen using for the wheel's voice button on this car. */
    private static final Map<Integer, String> KNOWN = Map.of(304, "ovoz tugmasi", 312, "ovoz tugmasi, uzoq bosish");

    private final List<String> lines = new ArrayList<>();
    private final Map<Integer, Long> pressedAt = new HashMap<>();
    private final Map<Integer, Integer> lineOf = new HashMap<>();
    private int dropped;

    /** Returns true when the text changed. Repeats of a held key are not listed. */
    boolean key(int code, String name, int scanCode, boolean down, int repeat, long timeMs) {
        if (down) {
            if (repeat > 0 || pressedAt.containsKey(code)) return false;
            pressedAt.put(code, timeMs);
            lineOf.put(code, dropped + lines.size());
            append(describe(code, name, scanCode) + " · bosildi");
            return true;
        }
        Long since = pressedAt.remove(code);
        Integer line = lineOf.remove(code);
        String text = describe(code, name, scanCode);
        if (since == null) {
            append(text + " · qo‘yib yuborildi");
            return true;
        }
        long held = Math.max(0, timeMs - since);
        text += " · " + String.format(Locale.ROOT, "%.1f", held / 1000.0).replace('.', ',') + " s"
                + (held >= LONG_PRESS_MS ? " · uzoq bosish" : "");
        int index = line == null ? -1 : line - dropped;
        if (index >= 0 && index < lines.size()) lines.set(index, text);
        else append(text);
        return true;
    }

    void note(String text) {
        append(text);
    }

    String text() {
        return String.join("\n", lines);
    }

    private void append(String line) {
        lines.add(line);
        if (lines.size() > MAX_LINES) {
            lines.remove(0);
            dropped++;
        }
    }

    private static String describe(int code, String name, int scanCode) {
        String known = KNOWN.get(code);
        // An unnamed code comes back from Android as the number itself.
        boolean named = name != null && !name.equals(String.valueOf(code));
        return "Kod " + code + (named ? " " + name : "") + (known != null ? " (" + known + ")" : "")
                + (scanCode != 0 ? " · scan " + scanCode : "");
    }
}
