package uz.bydauto.launcher;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Decides which group of vehicle values is read next. Values that change while driving come back every
 * second; slow ones do not hold them up. Not thread-safe: {@link VehicleTelemetry} uses it on the main thread.
 */
final class PollPlan {
    /** In the order they are first read after the launcher opens. */
    enum Group {
        // MOTION also reads the doors, so the 3D car on the home screen opens them as the real ones open.
        MOTION(1_000), BATTERY(5_000), CLIMATE(3_000), BODY(3_000), CHARGE(5_000),
        // The web page shows telemetry older than 30 s as outdated, so this group stays below that.
        MILEAGE(20_000), COMFORT(30_000),
        // Unconfirmed diagnostics, in two short turns.
        DETAIL(30_000), FAULTS(30_000);

        final long periodMs;

        Group(long periodMs) {
            this.periodMs = periodMs;
        }
    }

    private static final long MAX_REST_MS = 1_000;

    private static final class Timing {
        long startedAt = -1;
        int count;
        long totalMs;
        long maxMs;
    }

    private final Map<Group, Timing> timings = new EnumMap<>(Group.class);
    private long restUntil;

    PollPlan() {
        for (Group group : Group.values()) timings.put(group, new Timing());
    }

    /** Reads everything again, for example after the launcher returns to the screen. */
    void restart() {
        for (Timing timing : timings.values()) timing.startedAt = -1;
        restUntil = 0;
    }

    /** The group to read now, or null when nothing is due yet. */
    Group next(long now) {
        if (now < restUntil) return null;
        Group best = null;
        double bestLateness = 0;
        for (Group group : Group.values()) {
            long startedAt = timings.get(group).startedAt;
            if (startedAt < 0) return group;
            // Relative lateness lets every group through even when reads take longer than the periods.
            double lateness = (double) (now - startedAt) / group.periodMs;
            if (lateness >= 1 && (best == null || lateness > bestLateness)) {
                best = group;
                bestLateness = lateness;
            }
        }
        return best;
    }

    long delayMs(long now) {
        long earliest = Long.MAX_VALUE;
        for (Group group : Group.values()) {
            long startedAt = timings.get(group).startedAt;
            earliest = Math.min(earliest, startedAt < 0 ? now : startedAt + group.periodMs);
        }
        return Math.max(1, Math.max(earliest, restUntil) - now);
    }

    void finished(Group group, long startedAt, long now) {
        Timing timing = timings.get(group);
        long took = Math.max(0, now - startedAt);
        timing.startedAt = startedAt;
        timing.count++;
        timing.totalMs += took;
        timing.maxMs = Math.max(timing.maxMs, took);
        // A slow vehicle bus gets breathing space instead of back-to-back requests.
        restUntil = now + Math.min(took / 2, MAX_REST_MS);
    }

    /** One line with the average and longest read of every group since the previous report. */
    String report() {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Group, Timing> entry : timings.entrySet()) {
            Timing timing = entry.getValue();
            if (timing.count == 0) continue;
            text.append(String.format(Locale.ROOT, "%s n=%d avg=%dms max=%dms; ", entry.getKey(),
                    timing.count, timing.totalMs / timing.count, timing.maxMs));
            timing.count = 0;
            timing.totalMs = 0;
            timing.maxMs = 0;
        }
        return text.toString().trim();
    }
}
