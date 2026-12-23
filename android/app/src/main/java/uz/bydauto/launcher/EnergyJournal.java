package uz.bydauto.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What the battery lost while the car stood switched off, and what each charge added.
 *
 * <p>The launcher reads the car only while it is on screen, and the head unit stops its apps about two
 * seconds after the car is switched off. So nothing here depends on catching that moment: the last
 * reading is kept on disk, and the next one, whenever it comes, is compared with it. Standing time is
 * taken from the head unit's own sleep, so sitting in the car with another app open does not count.
 */
final class EnergyJournal {
    /** One reading of the values a record is made from. Unknown numbers are NaN. */
    record Sample(long wallMs, long elapsedMs, long uptimeMs, double odoKm, double socPct,
                  double remainKwh, double rangeKm, double auxV, boolean charging, String chargeType) {}

    static final long MIN_PARKED_MS = 20 * 60_000L;
    private static final long MAX_GAP_MS = 45L * 24 * 3_600_000L;
    private static final long SAVE_EVERY_MS = 20_000L;
    private static final double MOVED_KM = 0.2;
    private static final double ROSE_KWH = 1.0;
    private static final double ROSE_SOC = 2.0;
    private static final int KEEP = 40;
    /** The head unit can start with an unset clock; such readings would give absurd durations. */
    private static final long FIRST_VALID_MS = 1_760_000_000_000L;
    private static final String PREFS_NAME = "byd_launcher_journal";
    private static final String KEY_STATE = "state_v1";

    private final SharedPreferences prefs;
    private Sample last;
    private Sample chargeStart;
    private Sample chargeEnd;
    private int chargeSamples;
    private JSONArray parking = new JSONArray();
    private JSONArray charges = new JSONArray();
    private long savedAt;

    EnergyJournal(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load(prefs.getString(KEY_STATE, null));
    }

    /** For JVM tests: nothing is written to disk. */
    EnergyJournal(String saved) {
        prefs = null;
        load(saved);
    }

    synchronized void observe(Sample now) {
        if (now.wallMs() < FIRST_VALID_MS || !Double.isFinite(now.odoKm())
                || (!Double.isFinite(now.socPct()) && !Double.isFinite(now.remainKwh()))) {
            return;
        }
        boolean changed = false;
        if (last != null && now.wallMs() > last.wallMs()) {
            boolean moved = Math.abs(now.odoKm() - last.odoKm()) >= MOVED_KM;
            boolean charging = !moved && (now.charging() || rose(last, now));
            if (charging) {
                if (chargeStart == null) {
                    chargeStart = last;
                    chargeSamples = 0;
                }
                chargeEnd = now;
                chargeSamples++;
                changed = true;
            } else {
                changed = closeCharge();
                long gap = now.wallMs() - last.wallMs();
                long asleep = asleepMs(last, now);
                if (!moved && asleep >= MIN_PARKED_MS && gap < MAX_GAP_MS) {
                    parking = prepend(parking, parkingRecord(last, now, asleep));
                    changed = true;
                }
            }
        }
        last = now;
        if (changed || Math.abs(now.wallMs() - savedAt) >= SAVE_EVERY_MS) save(now.wallMs());
    }

    synchronized String snapshotJson() {
        try {
            JSONObject root = new JSONObject().put("parking", parking).put("charges", charges);
            if (chargeStart != null && chargeEnd != null) {
                root.put("activeCharge", chargeRecord(chargeStart, chargeEnd, chargeSamples));
            }
            return root.toString();
        } catch (JSONException impossible) {
            return "{}";
        }
    }

    synchronized String stateJson() {
        try {
            JSONObject root = new JSONObject().put("parking", parking).put("charges", charges);
            if (last != null) root.put("last", toJson(last));
            if (chargeStart != null && chargeEnd != null) {
                root.put("chargeStart", toJson(chargeStart)).put("chargeEnd", toJson(chargeEnd))
                        .put("chargeSamples", chargeSamples);
            }
            return root.toString();
        } catch (JSONException impossible) {
            return "{}";
        }
    }

    private static boolean rose(Sample from, Sample to) {
        if (Double.isFinite(from.remainKwh()) && Double.isFinite(to.remainKwh())) {
            return to.remainKwh() - from.remainKwh() >= ROSE_KWH;
        }
        return Double.isFinite(from.socPct()) && Double.isFinite(to.socPct())
                && to.socPct() - from.socPct() >= ROSE_SOC;
    }

    /** Time the head unit spent asleep or switched off between two readings. */
    private static long asleepMs(Sample from, Sample to) {
        long gap = to.wallMs() - from.wallMs();
        if (to.elapsedMs() < from.elapsedMs()) return gap;
        long asleep = (to.elapsedMs() - from.elapsedMs()) - (to.uptimeMs() - from.uptimeMs());
        return Math.max(0, Math.min(asleep, gap));
    }

    private boolean closeCharge() {
        if (chargeStart == null) return false;
        try {
            JSONObject record = chargeRecord(chargeStart, chargeEnd, chargeSamples);
            // A charge that added nothing measurable is a plugged-in car, not a session.
            if (record.optDouble("kwh", 0) >= 0.5 || record.optDouble("socGain", 0) >= 1) {
                charges = prepend(charges, record);
            }
        } catch (JSONException impossible) {
            // Only finite numbers are stored.
        }
        chargeStart = null;
        chargeEnd = null;
        chargeSamples = 0;
        return true;
    }

    private static JSONObject chargeRecord(Sample from, Sample to, int samples) throws JSONException {
        JSONObject record = new JSONObject().put("startedAt", from.wallMs()).put("endedAt", to.wallMs());
        long minutes = Math.max(1, Math.round((to.wallMs() - from.wallMs()) / 60_000.0));
        record.put("minutes", minutes);
        putFinite(record, "startSoc", from.socPct());
        putFinite(record, "endSoc", to.socPct());
        if (Double.isFinite(from.socPct()) && Double.isFinite(to.socPct())) {
            record.put("socGain", round1(to.socPct() - from.socPct()));
        }
        if (Double.isFinite(from.remainKwh()) && Double.isFinite(to.remainKwh())) {
            double kwh = round1(to.remainKwh() - from.remainKwh());
            record.put("kwh", kwh);
            // One reading before and one after says nothing about when the charging stopped.
            if (samples >= 3 && minutes >= 5 && kwh > 0) record.put("avgKw", round1(kwh * 60.0 / minutes));
        }
        String type = to.chargeType() != null ? to.chargeType() : from.chargeType();
        if (type != null) record.put("type", type);
        record.put("watched", samples >= 3);
        return record;
    }

    private static JSONObject parkingRecord(Sample from, Sample to, long asleepMs) {
        JSONObject record = new JSONObject();
        try {
            record.put("from", from.wallMs()).put("to", to.wallMs());
            record.put("minutes", Math.round((to.wallMs() - from.wallMs()) / 60_000.0));
            record.put("asleepMinutes", Math.round(asleepMs / 60_000.0));
            putFinite(record, "startSoc", from.socPct());
            putFinite(record, "endSoc", to.socPct());
            putFinite(record, "startKwh", from.remainKwh());
            putFinite(record, "endKwh", to.remainKwh());
            putFinite(record, "startRangeKm", from.rangeKm());
            putFinite(record, "endRangeKm", to.rangeKm());
            putFinite(record, "startV", from.auxV());
            putFinite(record, "endV", to.auxV());
            double hours = (to.wallMs() - from.wallMs()) / 3_600_000.0;
            if (Double.isFinite(from.remainKwh()) && Double.isFinite(to.remainKwh())) {
                double lost = round1(from.remainKwh() - to.remainKwh());
                record.put("lostKwh", lost);
                if (lost > 0 && hours > 0) record.put("avgWatts", Math.round(lost * 1000.0 / hours));
            }
            if (Double.isFinite(from.socPct()) && Double.isFinite(to.socPct())) {
                double lost = round1(from.socPct() - to.socPct());
                record.put("lostSoc", lost);
                if (lost > 0 && hours >= 6) record.put("socPerDay", round1(lost * 24.0 / hours));
            }
        } catch (JSONException impossible) {
            // Only finite numbers are stored.
        }
        return record;
    }

    private static JSONArray prepend(JSONArray list, JSONObject entry) {
        JSONArray updated = new JSONArray().put(entry);
        for (int i = 0; i < list.length() && updated.length() < KEEP; i++) updated.put(list.opt(i));
        return updated;
    }

    private void save(long nowMs) {
        savedAt = nowMs;
        if (prefs != null) prefs.edit().putString(KEY_STATE, stateJson()).apply();
    }

    private void load(String saved) {
        if (saved == null || saved.isEmpty()) return;
        try {
            JSONObject root = new JSONObject(saved);
            if (root.optJSONArray("parking") != null) parking = root.getJSONArray("parking");
            if (root.optJSONArray("charges") != null) charges = root.getJSONArray("charges");
            last = fromJson(root.optJSONObject("last"));
            chargeStart = fromJson(root.optJSONObject("chargeStart"));
            chargeEnd = fromJson(root.optJSONObject("chargeEnd"));
            chargeSamples = root.optInt("chargeSamples", 0);
            if (chargeStart == null || chargeEnd == null) {
                chargeStart = null;
                chargeEnd = null;
            }
        } catch (JSONException damaged) {
            // Start cleanly; the journal is a convenience, not a record the car depends on.
        }
    }

    private static JSONObject toJson(Sample sample) throws JSONException {
        JSONObject json = new JSONObject().put("wall", sample.wallMs()).put("elapsed", sample.elapsedMs())
                .put("uptime", sample.uptimeMs()).put("charging", sample.charging());
        putFinite(json, "odo", sample.odoKm());
        putFinite(json, "soc", sample.socPct());
        putFinite(json, "kwh", sample.remainKwh());
        putFinite(json, "range", sample.rangeKm());
        putFinite(json, "v", sample.auxV());
        if (sample.chargeType() != null) json.put("type", sample.chargeType());
        return json;
    }

    private static Sample fromJson(JSONObject json) {
        if (json == null || !json.has("wall")) return null;
        return new Sample(json.optLong("wall"), json.optLong("elapsed"), json.optLong("uptime"),
                json.optDouble("odo", Double.NaN), json.optDouble("soc", Double.NaN),
                json.optDouble("kwh", Double.NaN), json.optDouble("range", Double.NaN),
                json.optDouble("v", Double.NaN), json.optBoolean("charging", false),
                json.has("type") ? json.optString("type") : null);
    }

    private static void putFinite(JSONObject json, String key, double value) throws JSONException {
        if (Double.isFinite(value)) json.put(key, round1(value));
    }

    private static double round1(double value) {
        return Math.rint(value * 10.0) / 10.0;
    }
}
