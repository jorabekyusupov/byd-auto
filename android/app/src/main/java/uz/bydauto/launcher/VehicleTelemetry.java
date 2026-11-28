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
import org.json.JSONException;
import org.json.JSONObject;

final class VehicleTelemetry {
    private static final long POLL_MS = 5_000;
    private static final long KEEP_LAST_MS = 10 * 60_000;
    private static final String[] METRICS = {
        "socPct", "estimatedRangeKm", "remainingEnergyKwh", "estimatedCapacityKwh",
        "oemSohPct", "odometerKm", "trip1Km", "trip2Km"
    };

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final BydTelemetry byd;
    private final Map<String, Cached> cache = new HashMap<>();
    private final Runnable poll = this::pollSources;
    private boolean visible;
    private boolean polling;
    private int generation;
    private volatile String snapshot = "{\"byd\":\"loading\",\"values\":{}}";

    private record Cached(TelemetryReading reading, long receivedElapsed) {}

    VehicleTelemetry(Context context) {
        byd = new BydTelemetry(context);
    }

    String snapshot() {
        return snapshot;
    }

    void resume() {
        visible = true;
        generation++;
        main.post(poll);
    }

    void pause() {
        visible = false;
        generation++;
        main.removeCallbacks(poll);
    }

    void close() {
        pause();
        worker.shutdownNow();
    }

    void probe(Consumer<BydTelemetry.Result> complete) {
        worker.execute(() -> {
            BydTelemetry.Result result = byd.read();
            main.post(() -> {
                if (worker.isShutdown()) return;
                if (visible) publish(result);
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
            main.post(() -> {
                polling = false;
                if (!visible) return;
                if (request == generation) publish(bydResult);
                main.postDelayed(poll, request == generation ? POLL_MS : 0);
            });
        });
    }

    private void publish(BydTelemetry.Result bydResult) {
        long elapsed = SystemClock.elapsedRealtime();
        if (bydResult.status().equals("denied")) cache.clear();
        JSONObject values = new JSONObject();
        try {
            for (String metric : METRICS) {
                TelemetryReading current = bydResult.readings().get(metric);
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
