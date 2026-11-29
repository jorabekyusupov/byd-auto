package uz.bydauto.launcher;

import java.util.Map;

record TelemetryReading(double value, String source, long observedAt, boolean stale) {
    static final String BYD = "byd";
    static final String ESTIMATE = "estimate";
    static final String LOCAL = "local";

    static void put(Map<String, TelemetryReading> readings, String field, double value,
                    String source, long observedAt) {
        double max = switch (field) {
            case "socPct", "oemSohPct" -> 100;
            case "estimatedSohPct" -> 110;
            case "estimatedRangeKm" -> 2_000;
            case "remainingEnergyKwh", "estimatedCapacityKwh", "nominalCapacityKwh", "oemCapacityKwh" -> 150;
            case "factoryCapacityAh" -> 500;
            case "odometerKm", "odometerExactKm" -> 2_000_000;
            case "maintenanceKm" -> 200_000;
            case "trip1Km", "trip2Km" -> 99_999;
            default -> -1;
        };
        boolean allowZero = field.equals("socPct") || field.equals("estimatedRangeKm")
                || field.equals("odometerKm") || field.equals("odometerExactKm")
                || field.equals("maintenanceKm") || field.startsWith("trip");
        if (!Double.isFinite(value) || value < 0 || value > max || (!allowZero && value == 0)) return;
        readings.put(field, new TelemetryReading(value, source, observedAt, false));
    }

    TelemetryReading asStale() {
        return stale ? this : new TelemetryReading(value, source, observedAt, true);
    }
}
