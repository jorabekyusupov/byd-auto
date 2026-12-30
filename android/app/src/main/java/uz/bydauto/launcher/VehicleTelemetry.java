package uz.bydauto.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.json.JSONException;
import org.json.JSONObject;

final class VehicleTelemetry {
    private static final long REPORT_MS = 60_000;
    private static final long KEEP_LAST_MS = 10 * 60_000;
    private static final String TAG = "VehicleTelemetry";
    private static final String CLIMATE_LOADING = "{\"status\":\"loading\"}";
    private static final String STATUS_LOADING = "{\"status\":\"loading\"}";
    private static final List<String> CORE_METRICS = List.of(
        "socPct", "estimatedRangeKm", "remainingEnergyKwh", "estimatedCapacityKwh",
        "nominalCapacityKwh", "estimatedSohPct", "odometerKm", "odometerExactKm");
    private static final List<String> MILEAGE_METRICS = List.of(
        "oemSohPct", "oemCapacityKwh", "factoryCapacityAh", "maintenanceKm", "trip1Km", "trip2Km");

    private final Context appContext;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final BydTelemetry byd;
    private final BydClimate climate;
    private final BydVehicleStatus vehicleStatus;
    private final BydVehicleControl vehicleControl;
    private final VehicleDetail vehicleDetail;
    private final TripStore tripStore;
    private final EnergyJournal journal;
    private final HealthHistory healthHistory;
    private final Map<String, Cached> cache = new HashMap<>();
    private final PollPlan plan = new PollPlan();
    private final Runnable poll = this::pollNext;
    private static VehicleTelemetry shared;
    /** Reading goes on while the home screen is in front or the bar over DiAuto asks for it. */
    private boolean visible;
    private boolean foreground;
    private boolean background;
    private boolean polling;
    private boolean climateCommandPending;
    private boolean vehicleCommandPending;
    private volatile int generation;
    private volatile String snapshot = "{\"byd\":\"loading\",\"values\":{}}";
    private volatile String climateSnapshot = CLIMATE_LOADING;
    private volatile String statusSnapshot = "{\"status\":\"loading\"}";
    private volatile String pollTimings = "hali o‘lchanmagan";
    private volatile String tripsSnapshot = "{}";
    private volatile String journalSnapshot = "{}";
    private volatile String healthSnapshot = VehicleHealth.LOADING;
    /** False until every group was read once, so a missing value is not reported too early. */
    private boolean healthReady;
    private VehicleDetail.Values detail = VehicleDetail.Values.NONE;
    private String bydStatus = "loading";
    private long nextReportAt;
    /** Worker thread only: the visit to the screen that the collected status values belong to. */
    private int statusGeneration;
    private boolean chargeRead;

    private record Cached(TelemetryReading reading, long receivedElapsed) {}

    /** One reader for the process: the home screen and the bar over DiAuto share its values. */
    static synchronized VehicleTelemetry shared(Context context) {
        if (shared == null) shared = new VehicleTelemetry(context);
        return shared;
    }

    private VehicleTelemetry(Context context) {
        appContext = context.getApplicationContext();
        byd = new BydTelemetry(appContext);
        climate = new BydClimate(appContext);
        vehicleStatus = new BydVehicleStatus(appContext);
        vehicleControl = new BydVehicleControl(appContext);
        vehicleDetail = new VehicleDetail(appContext);
        tripStore = new TripStore(appContext);
        journal = new EnergyJournal(appContext);
        healthHistory = new HealthHistory(appContext);
        tripsSnapshot = tripStore.snapshotJson();
        journalSnapshot = journal.snapshotJson();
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

    /** How long each group of reads took over the last minute or so, for the diagnostic report. */
    String pollTimings() {
        return pollTimings;
    }

    String healthSnapshot() {
        return healthSnapshot;
    }

    String tripsSnapshot() {
        return tripsSnapshot;
    }

    String journalSnapshot() {
        return journalSnapshot;
    }

    boolean resetTrip(int slot) {
        boolean ok = tripStore.resetTrip(slot, System.currentTimeMillis());
        if (!ok) return false;
        tripsSnapshot = tripStore.snapshotJson();
        main.post(() -> {
            // The car's own trip meters win; only distances counted by the launcher restart.
            for (String metric : List.of("trip1Km", "trip2Km")) {
                Cached cached = cache.get(metric);
                if (cached != null && cached.reading().source().equals(TelemetryReading.LOCAL)) cache.remove(metric);
            }
            addLocalTrips(System.currentTimeMillis());
            publish();
        });
        return true;
    }

    void resume() {
        foreground = true;
        start();
    }

    void pause() {
        foreground = false;
        if (!background) stop();
    }

    /** Main thread. Keeps reading with the home screen hidden, so a drive behind DiAuto is counted. */
    void keepInBackground(boolean keep) {
        background = keep;
        if (keep) start();
        else if (!foreground) stop();
    }

    private void start() {
        if (visible) return;
        visible = true;
        generation++;
        plan.restart();
        main.removeCallbacks(poll);
        main.post(poll);
    }

    private void stop() {
        if (!visible) return;
        visible = false;
        generation++;
        climateSnapshot = CLIMATE_LOADING;
        statusSnapshot = "{\"status\":\"loading\"}";
        healthSnapshot = VehicleHealth.LOADING;
        healthReady = false;
        detail = VehicleDetail.Values.NONE;
        main.removeCallbacks(poll);
    }

    record ProbeResult(BydTelemetry.Result telemetry, Map<String, BydTelemetry.Check> climateChecks,
                       BydSdkProbe.Report sdkProbe) {}

    void probe(Consumer<ProbeResult> complete) {
        worker.execute(() -> {
            // Without the daemon every read below is refused, so wait for it first.
            BydSdk sdk = BydSdk.get(appContext);
            sdk.connectShell(2);
            sdk.resumePausedReads();
            BydTelemetry.Result result = byd.read();
            Map<String, BydTelemetry.Check> climateChecks = climate.probe();
            BydSdkProbe.Report sdkProbe = BydSdkProbe.run(appContext);
            main.post(() -> {
                if (worker.isShutdown()) return;
                if (visible) {
                    store(result, CORE_METRICS);
                    store(result, MILEAGE_METRICS);
                    bydStatus = result.status();
                    publish();
                }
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
            BydSdk.get(appContext).resumePausedReads();
            BydClimate.CommandResult result = runCommand(() -> request == generation
                    ? command.apply(climate) : BydClimate.CommandResult.CANCELLED);
            String current = request == generation ? safeSnapshot(climate::snapshot, CLIMATE_LOADING)
                    : CLIMATE_LOADING;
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
            BydSdk.get(appContext).resumePausedReads();
            BydClimate.CommandResult result = runCommand(() -> request == generation
                    ? command.apply(vehicleControl) : BydClimate.CommandResult.CANCELLED);
            String current = request == generation
                    ? safeSnapshot(() -> statusAfter(request, BydVehicleStatus.Part.CHARGE), STATUS_LOADING)
                    : STATUS_LOADING;
            main.post(() -> {
                vehicleCommandPending = false;
                if (worker.isShutdown()) return;
                if (request == generation) statusSnapshot = current;
                complete.accept(result);
            });
        });
    }

    /**
     * A command that throws must still complete: otherwise the pending flag stays set
     * and every later command is CANCELLED until the launcher restarts.
     */
    private static BydClimate.CommandResult runCommand(Supplier<BydClimate.CommandResult> command) {
        try {
            BydClimate.CommandResult result = command.get();
            return result != null ? result : BydClimate.CommandResult.FAILED;
        } catch (RuntimeException | LinkageError failure) {
            Log.w(TAG, "vehicle command failed", failure);
            return BydClimate.CommandResult.FAILED;
        }
    }

    private static String safeSnapshot(Supplier<String> snapshot, String fallback) {
        try {
            String value = snapshot.get();
            return value != null ? value : fallback;
        } catch (RuntimeException | LinkageError failure) {
            Log.w(TAG, "snapshot failed", failure);
            return fallback;
        }
    }

    /** One group per worker task, so a command waits for a few reads instead of all of them. */
    private void pollNext() {
        if (!visible || polling) return;
        long now = SystemClock.elapsedRealtime();
        if (now >= nextReportAt) {
            String report = plan.report();
            if (!report.isEmpty()) {
                Log.i(TAG, "poll " + report);
                pollTimings = report;
            }
            nextReportAt = now + REPORT_MS;
        }
        PollPlan.Group group = plan.next(now);
        main.removeCallbacks(poll);
        if (group == null) {
            main.postDelayed(poll, plan.delayMs(now));
            return;
        }
        polling = true;
        int request = generation;
        worker.execute(() -> {
            long startedAt = SystemClock.elapsedRealtime();
            Runnable publication = () -> {};
            try {
                if (request == generation) publication = read(group, request);
            } catch (RuntimeException | LinkageError failure) {
                // Keep polling: one failed sample must not stop telemetry until restart.
                Log.w(TAG, "telemetry poll failed: " + group, failure);
            }
            Runnable publish = publication;
            // Asking for the daemon state can wait for a running call, so it stays off the main thread.
            BydSdk sdk = BydSdk.get(appContext);
            VehicleHealth.Access access = new VehicleHealth.Access(
                    sdk.transportName(), sdk.shellStatus(), sdk.pausedReads());
            main.post(() -> {
                polling = false;
                if (!visible) return;
                if (request == generation) {
                    plan.finished(group, startedAt, SystemClock.elapsedRealtime());
                    publish.run();
                    assessHealth(group, access);
                }
                pollNext();
            });
        });
    }

    private void assessHealth(PollPlan.Group group, VehicleHealth.Access access) {
        if (group == PollPlan.Group.COMFORT) healthReady = true;
        if (!healthReady || group == PollPlan.Group.MOTION || group == PollPlan.Group.CLIMATE) return;
        try {
            JSONObject status = new JSONObject(statusSnapshot);
            Map<String, Double> values = new HashMap<>();
            cache.forEach((metric, cached) -> {
                // Old and launcher-made values would hide that the car stopped answering.
                TelemetryReading reading = cached.reading();
                if (!reading.stale() && !reading.source().equals(TelemetryReading.LOCAL)) {
                    values.put(metric, reading.value());
                }
            });
            if (group == PollPlan.Group.COMFORT) {
                healthHistory.record(LocalDate.now().toEpochDay(), VehicleHealth.samples(status, values),
                        System.currentTimeMillis());
            }
            healthSnapshot = VehicleHealth.assess(status, values, healthHistory, access, detail);
        } catch (JSONException | RuntimeException failure) {
            Log.w(TAG, "health assessment failed", failure);
        }
    }

    /** Runs on the worker; the returned action publishes the values on the main thread. */
    private Runnable read(PollPlan.Group group, int request) {
        return switch (group) {
            case MOTION -> status(request, BydVehicleStatus.Part.MOTION);
            case BODY -> status(request, BydVehicleStatus.Part.BODY);
            case COMFORT -> status(request, BydVehicleStatus.Part.COMFORT);
            case CHARGE -> status(request, BydVehicleStatus.Part.CHARGE);
            case DETAIL -> detail(request, VehicleDetail.Part.BATTERY);
            case FAULTS -> detail(request, VehicleDetail.Part.FAULTS);
            case CLIMATE -> {
                String current = safeSnapshot(climate::snapshot, CLIMATE_LOADING);
                yield () -> climateSnapshot = current;
            }
            case MILEAGE -> {
                BydTelemetry.Result result = byd.readMileage();
                yield () -> {
                    store(result, MILEAGE_METRICS);
                    addLocalTrips(result.sampledAt());
                    publish();
                };
            }
            case BATTERY -> {
                BydTelemetry.Result result = byd.readCore();
                String status = statusAfter(request, BydVehicleStatus.Part.ENERGY);
                // Without the charging state a trip or full charge could be recorded that never happened.
                if (chargeRead) observeTrips(result, status);
                yield () -> {
                    if (result.status().equals("denied")) cache.clear();
                    store(result, CORE_METRICS);
                    bydStatus = result.status();
                    statusSnapshot = status;
                    // Read trips on the main thread so a reset made during the poll shows at once.
                    tripsSnapshot = tripStore.snapshotJson();
                    journalSnapshot = journal.snapshotJson();
                    addLocalTrips(result.sampledAt());
                    publish();
                };
            }
        };
    }

    private Runnable status(int request, BydVehicleStatus.Part part) {
        String current = statusAfter(request, part);
        return () -> statusSnapshot = current;
    }

    private Runnable detail(int request, VehicleDetail.Part part) {
        if (statusGeneration != request) startVisit(request);
        VehicleDetail.Values current = vehicleDetail.read(part);
        return () -> detail = current;
    }

    private void startVisit(int request) {
        vehicleStatus.clear();
        vehicleDetail.clear();
        chargeRead = false;
        statusGeneration = request;
    }

    private String statusAfter(int request, BydVehicleStatus.Part part) {
        if (statusGeneration != request) {
            startVisit(request);
        }
        vehicleStatus.read(part);
        if (part == BydVehicleStatus.Part.CHARGE) chargeRead = true;
        return vehicleStatus.snapshot();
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
        String chargeType = null;
        double auxV = Double.NaN;
        try {
            JSONObject st = new JSONObject(statusJson);
            if (st.has("gear") && !st.isNull("gear")) gear = st.optString("gear", null);
            if (st.has("speedKmh") && !st.isNull("speedKmh")) speedKmh = st.optDouble("speedKmh", Double.NaN);
            JSONObject cons = st.optJSONObject("consumption");
            if (cons != null && cons.has("totalEnergyKwh")) {
                totalKwh = cons.optDouble("totalEnergyKwh", Double.NaN);
            }
            JSONObject chg = st.optJSONObject("charging");
            if (chg != null) {
                chargingActive = chg.optBoolean("active", false);
                if (chg.has("type")) chargeType = chg.optString("type", null);
            }
            auxV = st.optDouble("auxBatteryV", Double.NaN);
        } catch (JSONException ignored) {
            // Proceed with available BYD telemetry values.
        }
        tripStore.observe(odoVal, totalKwh, socVal, gear, speedKmh, chargingActive, bydResult.sampledAt());
        journal.observe(new EnergyJournal.Sample(System.currentTimeMillis(), SystemClock.elapsedRealtime(),
                SystemClock.uptimeMillis(), odoVal, socVal, value(bydResult, "remainingEnergyKwh"),
                value(bydResult, "estimatedRangeKm"), auxV, chargingActive, chargingActive ? chargeType : null));
    }

    private static double value(BydTelemetry.Result result, String metric) {
        TelemetryReading reading = result.readings().get(metric);
        return reading != null ? reading.value() : Double.NaN;
    }

    /** Takes the metrics of one group; a value missing this time stays, marked as old. */
    private void store(BydTelemetry.Result result, List<String> metrics) {
        long elapsed = SystemClock.elapsedRealtime();
        for (String metric : metrics) {
            TelemetryReading current = result.readings().get(metric);
            if (current != null) {
                cache.put(metric, new Cached(current, elapsed));
            } else {
                cache.computeIfPresent(metric, (name, previous) ->
                        new Cached(previous.reading().asStale(), previous.receivedElapsed()));
            }
        }
    }

    /** The launcher's own distance stands in where the car reports no trip meter. */
    private void addLocalTrips(long sampledAt) {
        for (int slot = 1; slot <= 2; slot++) {
            String metric = "trip" + slot + "Km";
            Cached cached = cache.get(metric);
            boolean fromCar = cached != null && !cached.reading().stale()
                    && !cached.reading().source().equals(TelemetryReading.LOCAL);
            Double km = fromCar ? null : tripStore.tripKm(slot);
            if (km == null) continue;
            cache.put(metric, new Cached(new TelemetryReading(km, TelemetryReading.LOCAL, sampledAt, false),
                    SystemClock.elapsedRealtime()));
        }
    }

    private void publish() {
        long elapsed = SystemClock.elapsedRealtime();
        cache.values().removeIf(cached -> elapsed - cached.receivedElapsed() > KEEP_LAST_MS);
        JSONObject values = new JSONObject();
        try {
            for (Map.Entry<String, Cached> entry : cache.entrySet()) {
                TelemetryReading current = entry.getValue().reading();
                values.put(entry.getKey(), new JSONObject()
                        .put("value", current.value())
                        .put("source", current.source())
                        .put("observedAt", current.observedAt())
                        .put("stale", current.stale()));
            }
            snapshot = new JSONObject()
                    .put("byd", bydStatus)
                    .put("values", values)
                    .toString();
        } catch (JSONException e) {
            // Keep the previous valid publication if serialization fails.
        }
    }
}
