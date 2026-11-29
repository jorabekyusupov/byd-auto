package uz.bydauto.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import org.json.JSONException;
import org.json.JSONObject;

final class VehicleTelemetry {
    private static final long POLL_MS = 5_000;
    private static final long KEEP_LAST_MS = 10 * 60_000;
    private static final String CLIMATE_LOADING = "{\"status\":\"loading\"}";
    private static final String[] METRICS = {
        "socPct", "estimatedRangeKm", "remainingEnergyKwh", "estimatedCapacityKwh",
        "nominalCapacityKwh", "estimatedSohPct", "oemSohPct", "oemCapacityKwh",
        "factoryCapacityAh", "odometerKm", "odometerExactKm", "maintenanceKm",
        "trip1Km", "trip2Km"
    };

    private final Context appContext;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final BydTelemetry byd;
    private final BydClimate climate;
    private final BydVehicleStatus vehicleStatus;
    private final BydVehicleControl vehicleControl;
    private final TripStore tripStore;
    private final Map<String, Cached> cache = new HashMap<>();
    private final Runnable poll = this::pollSources;
    private boolean visible;
    private boolean polling;
    private boolean climateCommandPending;
    private boolean vehicleCommandPending;
    private volatile int generation;
    private volatile String snapshot = "{\"byd\":\"loading\",\"values\":{}}";
    private volatile String climateSnapshot = CLIMATE_LOADING;
    private volatile String statusSnapshot = "{\"status\":\"loading\"}";
    private volatile String tripsSnapshot = "{}";
    private BydTelemetry.Result lastBydResult;

    private record Cached(TelemetryReading reading, long receivedElapsed) {}

    VehicleTelemetry(Context context) {
        appContext = context.getApplicationContext();
        byd = new BydTelemetry(appContext);
        climate = new BydClimate(appContext);
        vehicleStatus = new BydVehicleStatus(appContext);
        vehicleControl = new BydVehicleControl(appContext);
        tripStore = new TripStore(appContext);
        tripsSnapshot = tripStore.snapshotJson();
    }

    String snapshot() {
        return snapshot;
    }

    String climateSnapshot() {
        return climateSnapshot;
    }

    String statusSnapshot() {
        return statusSnapshot;
    }

    String tripsSnapshot() {
        return tripsSnapshot;
    }

    boolean resetTrip(int slot) {
        boolean ok = tripStore.resetTrip(slot, System.currentTimeMillis());
        if (!ok) return false;
        tripsSnapshot = tripStore.snapshotJson();
        main.post(() -> {
            if (lastBydResult != null) publish(lastBydResult);
        });
        return true;
    }

    void resume() {
        visible = true;
        generation++;
        main.post(poll);
    }

    void pause() {
        visible = false;
        generation++;
        climateSnapshot = CLIMATE_LOADING;
        statusSnapshot = "{\"status\":\"loading\"}";
        main.removeCallbacks(poll);
    }

    void close() {
        pause();
        worker.shutdownNow();
    }

    record ProbeResult(BydTelemetry.Result telemetry, Map<String, BydTelemetry.Check> climateChecks,
                       BydSdkProbe.Report sdkProbe) {}

    void probe(Consumer<ProbeResult> complete) {
        worker.execute(() -> {
            BydTelemetry.Result result = byd.read();
            Map<String, BydTelemetry.Check> climateChecks = climate.probe();
            BydSdkProbe.Report sdkProbe = BydSdkProbe.run(appContext);
            main.post(() -> {
                if (worker.isShutdown()) return;
                if (visible) publish(result);
                complete.accept(new ProbeResult(result, climateChecks, sdkProbe));
            });
        });
    }

    void commandClimate(Function<BydClimate, BydClimate.CommandResult> command,
                        Consumer<BydClimate.CommandResult> complete) {
        if (!visible || climateCommandPending) {
            complete.accept(BydClimate.CommandResult.CANCELLED);
            return;
        }
        climateCommandPending = true;
        int request = generation;
        worker.execute(() -> {
            BydClimate.CommandResult result = request == generation
                    ? command.apply(climate) : BydClimate.CommandResult.CANCELLED;
            String current = request == generation ? climate.snapshot() : CLIMATE_LOADING;
            main.post(() -> {
                climateCommandPending = false;
                if (worker.isShutdown()) return;
                if (request == generation) climateSnapshot = current;
                complete.accept(result);
            });
        });
    }

    void commandVehicle(Function<BydVehicleControl, BydClimate.CommandResult> command,
                        Consumer<BydClimate.CommandResult> complete) {
        if (!visible || vehicleCommandPending) {
            complete.accept(BydClimate.CommandResult.CANCELLED);
            return;
        }
        vehicleCommandPending = true;
        int request = generation;
        worker.execute(() -> {
            BydClimate.CommandResult result = request == generation
                    ? command.apply(vehicleControl) : BydClimate.CommandResult.CANCELLED;
            String current = request == generation ? vehicleStatus.snapshot() : "{\"status\":\"loading\"}";
            main.post(() -> {
                vehicleCommandPending = false;
                if (worker.isShutdown()) return;
                if (request == generation) statusSnapshot = current;
                complete.accept(result);
            });
        });
    }

    private void pollSources() {
        if (!visible || polling) return;
        polling = true;
        int request = generation;
        worker.execute(() -> {
            BydTelemetry.Result bydResult = byd.read();
            String currentClimate = request == generation ? climate.snapshot() : CLIMATE_LOADING;
            String currentStatus = request == generation ? vehicleStatus.snapshot() : "{\"status\":\"loading\"}";
            if (request == generation) {
                observeTrips(bydResult, currentStatus);
            }
            String currentTrips = tripStore.snapshotJson();
            main.post(() -> {
                polling = false;
                if (!visible) return;
                if (request == generation) {
                    lastBydResult = bydResult;
                    tripsSnapshot = currentTrips;
                    publish(bydResult);
                    climateSnapshot = currentClimate;
                    statusSnapshot = currentStatus;
                }
                main.postDelayed(poll, request == generation ? POLL_MS : 0);
            });
        });
    }

    private void observeTrips(BydTelemetry.Result bydResult, String statusJson) {
        TelemetryReading exactOdo = bydResult.readings().get("odometerExactKm");
        if (exactOdo == null) exactOdo = bydResult.readings().get("odometerKm");
        TelemetryReading soc = bydResult.readings().get("socPct");
        double odoVal = exactOdo != null ? exactOdo.value() : Double.NaN;
        double socVal = soc != null ? soc.value() : Double.NaN;
        double totalKwh = Double.NaN;
        String gear = null;
        double speedKmh = Double.NaN;
        boolean chargingActive = false;
        try {
            JSONObject st = new JSONObject(statusJson);
            if (st.has("gear") && !st.isNull("gear")) gear = st.optString("gear", null);
            if (st.has("speedKmh") && !st.isNull("speedKmh")) speedKmh = st.optDouble("speedKmh", Double.NaN);
            JSONObject cons = st.optJSONObject("consumption");
            if (cons != null && cons.has("totalEnergyKwh")) {
                totalKwh = cons.optDouble("totalEnergyKwh", Double.NaN);
            }
            JSONObject chg = st.optJSONObject("charging");
            if (chg != null) chargingActive = chg.optBoolean("active", false);
        } catch (JSONException ignored) {
            // Proceed with available BYD telemetry values.
        }
        tripStore.observe(odoVal, totalKwh, socVal, gear, speedKmh, chargingActive, bydResult.sampledAt());
    }

    private void publish(BydTelemetry.Result bydResult) {
        long elapsed = SystemClock.elapsedRealtime();
        if (bydResult.status().equals("denied")) cache.clear();
        JSONObject values = new JSONObject();
        try {
            for (String metric : METRICS) {
                TelemetryReading current = bydResult.readings().get(metric);
                if (current == null && ("trip1Km".equals(metric) || "trip2Km".equals(metric))) {
                    Double localKm = tripStore.tripKm("trip1Km".equals(metric) ? 1 : 2);
                    if (localKm != null) {
                        current = new TelemetryReading(localKm, TelemetryReading.LOCAL, bydResult.sampledAt(), false);
                    }
                }
                if (current != null) {
                    cache.put(metric, new Cached(current, elapsed));
                } else {
                    Cached previous = cache.get(metric);
                    if (previous != null && elapsed - previous.receivedElapsed() <= KEEP_LAST_MS) {
                        current = previous.reading().asStale();
                    } else {
                        cache.remove(metric);
                    }
                }
                if (current == null) continue;
                values.put(metric, new JSONObject()
                        .put("value", current.value())
                        .put("source", current.source())
                        .put("observedAt", current.observedAt())
                        .put("stale", current.stale()));
            }
            snapshot = new JSONObject()
                    .put("byd", bydResult.status())
                    .put("values", values)
                    .toString();
        } catch (JSONException e) {
            // Keep the previous valid publication if serialization fails.
        }
    }

}
