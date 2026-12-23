package uz.bydauto.launcher;

import android.content.Context;
import android.os.SystemClock;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the values whose units or meaning are not confirmed on this car yet. They are shown in the
 * diagnostics window without any judgement. Used on the telemetry worker only.
 */
final class VehicleDetail {
    enum Part { BATTERY, FAULTS }

    /**
     * @param fields       believable values only, already converted
     * @param signals      raw fault signals by name; what each number means is unconfirmed
     * @param malfunctions whether the car's own malfunction list has entries, null when unknown
     * @param issues       number of active issues BYD's status page counts, null when unknown
     */
    record Values(Map<DiagnosticField, Double> fields, Map<String, Integer> signals,
                  Boolean malfunctions, Integer issues) {
        static final Values NONE = new Values(Map.of(), Map.of(), null, null);
    }

    private static final long ISSUES_PERIOD_MS = 5 * 60_000;
    private static final int MAX_SIGNAL = 250;
    static final String BRAKE_FLUID = "Tormoz suyuqligi";
    static final String CHARGER = "Zaryadlovchi";
    private static final String[][] SIGNALS = {
            {"ABS", BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET, "getABSFaultWarningLight"},
            {"Airbag (SRS)", BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET, "getSRSFaultWarningLight"},
            {BRAKE_FLUID, BydSdkProbe.GEARBOX, BydSdkProbe.GEARBOX_GET, "getBrakeFluidLevel"},
            {CHARGER, BydSdkProbe.CHARGING, BydSdkProbe.CHARGING_GET, "getChargerFaultState"},
    };

    private final Context context;
    private final Map<Part, Map<DiagnosticField, Double>> fields = new EnumMap<>(Part.class);
    private Map<String, Integer> signals = Map.of();
    private Boolean malfunctions;
    private Integer issues;
    private long issuesDueAt;

    VehicleDetail(Context context) {
        this.context = context;
    }

    void clear() {
        fields.clear();
        signals = Map.of();
        malfunctions = null;
        issues = null;
        issuesDueAt = 0;
    }

    Values read(Part part) {
        BydSdk sdk = BydSdk.get(context);
        Map<DiagnosticField, Double> found = new LinkedHashMap<>();
        for (DiagnosticField field : DiagnosticField.ALL) {
            // Motor values share the turn with the fault signals to keep both turns short.
            if ((part == Part.FAULTS) != field.motor()) continue;
            BydSdk.Reply reply = field.read(sdk, field.resolve().value());
            double value = field.convert(reply.asDouble());
            if (!Double.isNaN(value)) found.put(field, value);
        }
        fields.put(part, found);
        if (part == Part.FAULTS) readFaults(sdk);

        Map<DiagnosticField, Double> all = new LinkedHashMap<>();
        for (Map<DiagnosticField, Double> values : fields.values()) all.putAll(values);
        return new Values(Collections.unmodifiableMap(all), signals, malfunctions, issues);
    }

    private void readFaults(BydSdk sdk) {
        Map<String, Integer> found = new LinkedHashMap<>();
        for (String[] signal : SIGNALS) {
            int raw = sdk.device(signal[1], signal[2]).call(signal[3]).asInt();
            if (raw >= 0 && raw <= MAX_SIGNAL) found.put(signal[0], raw);
        }
        for (DiagnosticField alarm : DiagnosticField.ALARMS) {
            double flag = alarm.convert(alarm.read(sdk, alarm.resolve().value()).asDouble());
            if (!Double.isNaN(flag)) found.put(alarm.title(), (int) flag);
        }
        signals = Collections.unmodifiableMap(found);
        BydSdk.Reply list = sdk.device(BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET).call("getMalfunctionList");
        malfunctions = list.isOk() ? hasEntries(list.value()) : null;

        long now = SystemClock.elapsedRealtime();
        // Only over an ADB link that already works: otherwise this could open Android's approval prompt.
        if (now >= issuesDueAt && "connected".equals(sdk.shellStatus())) {
            issuesDueAt = now + ISSUES_PERIOD_MS;
            issues = issueCount(BydSdkProbe.carStatus());
        }
    }

    /** The daemon sends a list as text, a direct call returns the list itself. */
    static Boolean hasEntries(Object value) {
        if (value instanceof List<?> list) return !list.isEmpty();
        if (value instanceof String text && text.startsWith("[")) return !text.trim().equals("[]");
        return null;
    }

    static Integer issueCount(List<BydSdkProbe.Entry> rows) {
        for (BydSdkProbe.Entry row : rows) {
            if (!"car_status_issue_num".equals(row.label()) || row.value() == null) continue;
            try {
                int count = Integer.parseInt(row.value().trim());
                return count >= 0 ? count : null;
            } catch (NumberFormatException invalid) {
                return null;
            }
        }
        return null;
    }
}
