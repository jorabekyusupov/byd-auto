package uz.bydauto.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

/** Daily averages of slowly changing values, so a gradual loss shows before a limit is crossed. */
final class HealthHistory {
    static final String VOLTAGE = "v";
    static final String SOH = "soh";
    static final String[] TYRES = {"fl", "fr", "rl", "rr"};

    private static final String PREFS_NAME = "byd_launcher_health";
    private static final String KEY_DAYS = "days_v1";
    private static final int KEEP_DAYS = 180;
    private static final long SAVE_EVERY_MS = 5 * 60_000L;
    /** The head unit can start with an unset clock; such samples would land on the wrong day. */
    private static final long FIRST_VALID_MS = 1_760_000_000_000L;

    private static final class Mean {
        double sum;
        int count;

        double value() {
            return sum / count;
        }
    }

    /** Latest daily average against an earlier one. */
    record Change(double from, double to, long days) {
        double difference() {
            return to - from;
        }
    }

    private final SharedPreferences prefs;
    private final TreeMap<Long, Map<String, Mean>> days = new TreeMap<>();
    private long savedAt;

    HealthHistory(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load(prefs.getString(KEY_DAYS, null));
    }

    /** For JVM tests: nothing is written to disk. */
    HealthHistory(String saved) {
        prefs = null;
        load(saved);
    }

    synchronized void record(long day, Map<String, Double> values, long nowMs) {
        if (nowMs < FIRST_VALID_MS || values.isEmpty()) return;
        boolean newDay = !days.containsKey(day);
        Map<String, Mean> means = days.computeIfAbsent(day, key -> new TreeMap<>());
        values.forEach((name, value) -> {
            Mean mean = means.computeIfAbsent(name, key -> new Mean());
            mean.sum += value;
            mean.count++;
        });
        while (days.size() > KEEP_DAYS) days.pollFirstEntry();
        if (prefs != null && (newDay || Math.abs(nowMs - savedAt) >= SAVE_EVERY_MS)) {
            savedAt = nowMs;
            prefs.edit().putString(KEY_DAYS, toJson()).apply();
        }
    }

    /** Change over at most {@code maxDays}, or null while the kept days span less than {@code minDays}. */
    synchronized Change change(String name, int minDays, int maxDays) {
        Long last = null;
        for (Map.Entry<Long, Map<String, Mean>> day : days.descendingMap().entrySet()) {
            if (day.getValue().containsKey(name)) {
                last = day.getKey();
                break;
            }
        }
        if (last == null) return null;
        for (Map.Entry<Long, Map<String, Mean>> day : days.tailMap(last - maxDays, true).entrySet()) {
            Mean first = day.getValue().get(name);
            if (first == null) continue;
            long span = last - day.getKey();
            return span < minDays ? null
                    : new Change(first.value(), days.get(last).get(name).value(), span);
        }
        return null;
    }

    synchronized int dayCount() {
        return days.size();
    }

    synchronized String toJson() {
        JSONObject root = new JSONObject();
        try {
            for (Map.Entry<Long, Map<String, Mean>> day : days.entrySet()) {
                JSONObject values = new JSONObject();
                for (Map.Entry<String, Mean> value : day.getValue().entrySet()) {
                    values.put(value.getKey(), new JSONObject()
                            .put("s", Math.rint(value.getValue().sum * 1000) / 1000)
                            .put("n", value.getValue().count));
                }
                root.put(String.valueOf(day.getKey()), values);
            }
        } catch (JSONException impossible) {
            // Sums are finite because only validated sensor values are recorded.
        }
        return root.toString();
    }

    private void load(String saved) {
        if (saved == null) return;
        try {
            JSONObject root = new JSONObject(saved);
            for (Iterator<String> keys = root.keys(); keys.hasNext(); ) {
                String day = keys.next();
                JSONObject values = root.getJSONObject(day);
                Map<String, Mean> means = new TreeMap<>();
                for (Iterator<String> names = values.keys(); names.hasNext(); ) {
                    String name = names.next();
                    Mean mean = new Mean();
                    mean.sum = values.getJSONObject(name).getDouble("s");
                    mean.count = values.getJSONObject(name).getInt("n");
                    if (mean.count > 0) means.put(name, mean);
                }
                days.put(Long.parseLong(day), means);
            }
        } catch (JSONException | NumberFormatException damaged) {
            days.clear();
        }
    }
}
