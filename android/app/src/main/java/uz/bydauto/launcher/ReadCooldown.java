package uz.bydauto.launcher;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Pauses reads that hung and failed, so one unanswered sensor does not delay all the others every time. */
final class ReadCooldown {
    static final long HUNG_MS = 2_000;
    static final long PAUSE_MS = 30_000;

    private final Map<String, Long> until = new ConcurrentHashMap<>();

    boolean paused(String key, long now) {
        Long end = until.get(key);
        if (end == null) return false;
        if (now < end) return true;
        until.remove(key, end);
        return false;
    }

    /** Returns true when the failed read took long enough to be paused. */
    boolean failed(String key, long tookMs, long now) {
        if (tookMs < HUNG_MS) return false;
        until.put(key, now + PAUSE_MS);
        return true;
    }

    int count(long now) {
        int paused = 0;
        for (long end : until.values()) if (now < end) paused++;
        return paused;
    }

    void clear() {
        until.clear();
    }
}
