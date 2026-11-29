package uz.bydauto.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Persistent local Trip 1 / Trip 2 counters, automatic trip log (P -> D/R -> P),
 * and automatic 100% full-charge timestamp store backed by {@link SharedPreferences}.
 *
 * <p>Uses BYD's live 0.1 km odometer ({@code getTotalMileageValue() + STATISTIC_TOTAL_MILEAGE_ACCURACY})
 * and monotonic cumulative energy ({@code getTotalElecConValue()}) so values remain accurate
 * and survive app restarts, {@code am force-stop}, and vehicle sleep cycles.
 */
final class TripStore {
    private static final String PREFS_NAME = "byd_launcher_trips";
    private static final String KEY_STATE = "state_v1";
    private static final int MAX_RECENT_TRIPS = 20;
    private static final double MIN_SAVED_TRIP_KM = 0.2;
    private static final long MIN_FULL_CHARGE_GAP_MS = 30 * 60_000L;

    private final SharedPreferences prefs;

    private double lastOdoKm = Double.NaN;
    private double lastTotalKwh = Double.NaN;
    private double lastSocPct = Double.NaN;
    private boolean lastChargingActive = false;

    private double trip1StartOdo = Double.NaN;
    private double trip1StartKwh = Double.NaN;
    private long trip1ResetAt = 0L;

    private double trip2StartOdo = Double.NaN;
    private double trip2StartKwh = Double.NaN;
    private long trip2ResetAt = 0L;

    private long lastFullChargeAt = 0L;
    private double lastFullChargeOdo = Double.NaN;

    private boolean activeTrip = false;
    private long activeStartAt = 0L;
    private double activeStartOdo = Double.NaN;
    private double activeStartKwh = Double.NaN;
    private double activeStartSoc = Double.NaN;

    private JSONArray recentTrips = new JSONArray();

    TripStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    /** Package-private constructor for pure JVM unit tests without Android Context. */
    TripStore() {
        this.prefs = null;
    }

    synchronized void observe(double odometerExactKm, double totalEnergyKwh,
                              double socPct, String gear, double speedKmh,
                              boolean chargingActive, long nowMs) {
        boolean dirty = false;

        boolean validOdo = Double.isFinite(odometerExactKm) && odometerExactKm >= 0;
        boolean validKwh = Double.isFinite(totalEnergyKwh) && totalEnergyKwh >= 0;
        boolean validSoc = Double.isFinite(socPct) && socPct >= 0 && socPct <= 100;

        if (validOdo) lastOdoKm = odometerExactKm;
        if (validKwh) lastTotalKwh = totalEnergyKwh;

        // Auto-initialize Trip 1 & Trip 2 on first valid ODO observation.
        if (validOdo && !Double.isFinite(trip1StartOdo)) {
            trip1StartOdo = odometerExactKm;
            trip1StartKwh = validKwh ? totalEnergyKwh : Double.NaN;
            trip1ResetAt = nowMs;
            dirty = true;
        }
        if (validOdo && !Double.isFinite(trip2StartOdo)) {
            trip2StartOdo = odometerExactKm;
            trip2StartKwh = validKwh ? totalEnergyKwh : Double.NaN;
            trip2ResetAt = nowMs;
            dirty = true;
        }
        // Backfill start energy if ODO arrived slightly before totalEnergyKwh.
        if (validKwh && Double.isFinite(trip1StartOdo) && !Double.isFinite(trip1StartKwh)
                && Math.abs(odometerExactKm - trip1StartOdo) < 0.2) {
            trip1StartKwh = totalEnergyKwh;
            dirty = true;
        }
        if (validKwh && Double.isFinite(trip2StartOdo) && !Double.isFinite(trip2StartKwh)
                && Math.abs(odometerExactKm - trip2StartOdo) < 0.2) {
            trip2StartKwh = totalEnergyKwh;
            dirty = true;
        }

        // Automatic 100% full-charge event detection (zero duplicates).
        if (validSoc) {
            boolean reached100 = socPct >= 100.0
                    && (!Double.isFinite(lastSocPct) || lastSocPct < 100.0)
                    && (lastFullChargeAt == 0L || nowMs - lastFullChargeAt >= MIN_FULL_CHARGE_GAP_MS);
            boolean finishedChargingNearFull = lastChargingActive && !chargingActive && socPct >= 99.0
                    && (lastFullChargeAt == 0L || nowMs - lastFullChargeAt >= MIN_FULL_CHARGE_GAP_MS);
            if (reached100 || finishedChargingNearFull) {
                lastFullChargeAt = nowMs;
                lastFullChargeOdo = validOdo ? odometerExactKm : lastFullChargeOdo;
                dirty = true;
            }
            lastSocPct = socPct;
        }
        lastChargingActive = chargingActive;

        // Automatic trip lifecycle: P -> D/R/M/S opens trip, back to P (speed < 1) closes & logs it.
        boolean inDrive = gear != null && !gear.equals("P") && !gear.equals("N");
        boolean moving = Double.isFinite(speedKmh) && speedKmh >= 3.0;
        boolean parked = "P".equals(gear) && (!Double.isFinite(speedKmh) || speedKmh < 1.0);

        if (!activeTrip && (inDrive || moving) && validOdo) {
            activeTrip = true;
            activeStartAt = nowMs;
            activeStartOdo = odometerExactKm;
            activeStartKwh = validKwh ? totalEnergyKwh : Double.NaN;
            activeStartSoc = validSoc ? socPct : Double.NaN;
            dirty = true;
        } else if (activeTrip && parked) {
            double distKm = validOdo && Double.isFinite(activeStartOdo)
                    ? Math.max(0.0, round1(odometerExactKm - activeStartOdo)) : 0.0;
            if (distKm >= MIN_SAVED_TRIP_KM) {
                long durationMin = Math.max(1L, Math.round((nowMs - activeStartAt) / 60_000.0));
                double usedKwh = validKwh && Double.isFinite(activeStartKwh)
                        ? Math.max(0.0, round1(totalEnergyKwh - activeStartKwh)) : Double.NaN;
                appendRecentTrip(activeStartAt, nowMs, distKm, durationMin, usedKwh,
                        activeStartSoc, validSoc ? socPct : Double.NaN);
            }
            activeTrip = false;
            activeStartAt = 0L;
            activeStartOdo = Double.NaN;
            activeStartKwh = Double.NaN;
            activeStartSoc = Double.NaN;
            dirty = true;
        }

        if (dirty) save();
    }

    synchronized boolean resetTrip(int slot, long nowMs) {
        if ((slot != 1 && slot != 2) || !Double.isFinite(lastOdoKm)) return false;
        if (slot == 1) {
            trip1StartOdo = lastOdoKm;
            trip1StartKwh = lastTotalKwh;
            trip1ResetAt = nowMs;
        } else {
            trip2StartOdo = lastOdoKm;
            trip2StartKwh = lastTotalKwh;
            trip2ResetAt = nowMs;
        }
        save();
        return true;
    }

    synchronized Double tripKm(int slot) {
        double start = slot == 1 ? trip1StartOdo : trip2StartOdo;
        if (!Double.isFinite(lastOdoKm) || !Double.isFinite(start)) return null;
        return Math.max(0.0, round1(lastOdoKm - start));
    }

    synchronized long lastFullChargeAt() {
        return lastFullChargeAt;
    }

    synchronized String snapshotJson() {
        try {
            JSONObject root = new JSONObject();
            if (Double.isFinite(lastOdoKm)) root.put("odometerExactKm", round1(lastOdoKm));
            root.put("trip1", buildTripObj(trip1StartOdo, trip1StartKwh, trip1ResetAt));
            root.put("trip2", buildTripObj(trip2StartOdo, trip2StartKwh, trip2ResetAt));
            if (lastFullChargeAt > 0L) root.put("lastFullChargeAt", lastFullChargeAt);
            if (Double.isFinite(lastFullChargeOdo)) root.put("lastFullChargeOdo", round1(lastFullChargeOdo));
            if (activeTrip && Double.isFinite(activeStartOdo)) {
                JSONObject active = new JSONObject();
                active.put("startedAt", activeStartAt);
                if (Double.isFinite(lastOdoKm)) {
                    active.put("km", Math.max(0.0, round1(lastOdoKm - activeStartOdo)));
                }
                if (Double.isFinite(lastTotalKwh) && Double.isFinite(activeStartKwh)) {
                    active.put("kwh", Math.max(0.0, round1(lastTotalKwh - activeStartKwh)));
                }
                root.put("activeTrip", active);
            }
            root.put("recentTrips", recentTrips);
            return root.toString();
        } catch (JSONException impossible) {
            return "{}";
        }
    }

    private JSONObject buildTripObj(double startOdo, double startKwh, long resetAt) throws JSONException {
        JSONObject obj = new JSONObject();
        if (Double.isFinite(lastOdoKm) && Double.isFinite(startOdo)) {
            double km = Math.max(0.0, round1(lastOdoKm - startOdo));
            obj.put("km", km);
            if (Double.isFinite(lastTotalKwh) && Double.isFinite(startKwh)) {
                double kwh = Math.max(0.0, round1(lastTotalKwh - startKwh));
                obj.put("kwh", kwh);
                if (km >= 0.5 && kwh > 0.0) {
                    obj.put("avgPer100", round1(kwh * 100.0 / km));
                }
            }
        }
        if (resetAt > 0L) obj.put("resetAt", resetAt);
        return obj;
    }

    private void appendRecentTrip(long startAt, long endAt, double km, long durationMin,
                                  double kwh, double startSoc, double endSoc) {
        try {
            JSONObject entry = new JSONObject()
                    .put("startedAt", startAt)
                    .put("endedAt", endAt)
                    .put("distanceKm", km)
                    .put("durationMinutes", durationMin);
            if (Double.isFinite(kwh)) entry.put("energyKwh", kwh);
            if (Double.isFinite(startSoc)) entry.put("startSocPct", round1(startSoc));
            if (Double.isFinite(endSoc)) entry.put("endSocPct", round1(endSoc));

            JSONArray updated = new JSONArray();
            updated.put(entry);
            for (int i = 0; i < recentTrips.length() && updated.length() < MAX_RECENT_TRIPS; i++) {
                updated.put(recentTrips.get(i));
            }
            recentTrips = updated;
        } catch (JSONException ignored) {
            // Keep existing recentTrips intact.
        }
    }

    private void load() {
        if (prefs == null) return;
        String raw = prefs.getString(KEY_STATE, null);
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONObject obj = new JSONObject(raw);
            trip1StartOdo = optFinite(obj, "trip1StartOdo");
            trip1StartKwh = optFinite(obj, "trip1StartKwh");
            trip1ResetAt = obj.optLong("trip1ResetAt", 0L);
            trip2StartOdo = optFinite(obj, "trip2StartOdo");
            trip2StartKwh = optFinite(obj, "trip2StartKwh");
            trip2ResetAt = obj.optLong("trip2ResetAt", 0L);
            lastFullChargeAt = obj.optLong("lastFullChargeAt", 0L);
            lastFullChargeOdo = optFinite(obj, "lastFullChargeOdo");
            JSONArray stored = obj.optJSONArray("recentTrips");
            if (stored != null) recentTrips = stored;
        } catch (JSONException ignored) {
            // Start cleanly if stored JSON is corrupted.
        }
    }

    private void save() {
        if (prefs == null) return;
        try {
            JSONObject obj = new JSONObject();
            putFinite(obj, "trip1StartOdo", trip1StartOdo);
            putFinite(obj, "trip1StartKwh", trip1StartKwh);
            obj.put("trip1ResetAt", trip1ResetAt);
            putFinite(obj, "trip2StartOdo", trip2StartOdo);
            putFinite(obj, "trip2StartKwh", trip2StartKwh);
            obj.put("trip2ResetAt", trip2ResetAt);
            obj.put("lastFullChargeAt", lastFullChargeAt);
            putFinite(obj, "lastFullChargeOdo", lastFullChargeOdo);
            obj.put("recentTrips", recentTrips);
            prefs.edit().putString(KEY_STATE, obj.toString()).commit();
        } catch (JSONException ignored) {
            // Ignore serialization failure.
        }
    }

    private static double optFinite(JSONObject obj, String key) {
        if (!obj.has(key) || obj.isNull(key)) return Double.NaN;
        double v = obj.optDouble(key, Double.NaN);
        return Double.isFinite(v) ? v : Double.NaN;
    }

    private static void putFinite(JSONObject obj, String key, double value) throws JSONException {
        if (Double.isFinite(value)) obj.put(key, value);
    }

    private static double round1(double v) {
        return Math.rint(v * 10.0) / 10.0;
    }
}
