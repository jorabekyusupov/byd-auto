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
     * @param live         pedals, steering, locks and the like as the car reports them, by name
     */
    record Values(Map<DiagnosticField, Double> fields, Map<String, Integer> signals,
                  Boolean malfunctions, Integer issues, Map<String, String> live) {
        static final Values NONE = new Values(Map.of(), Map.of(), null, null, Map.of());
    }

    /**
     * Getters that answered on the car in the 2026-12-26 report. Each was seen once, parked, so
     * the units and what the codes stand for are still to be compared with the car itself.
     * {name, package, class, method, first index, last index}; no index means no argument.
     */
    private static final String[][] LIVE = {
            {"Gaz pedali", "speed", "Speed", "getAccelerateDeepness"},
            {"Tormoz pedali", "speed", "Speed", "getBrakeDeepness"},
            {"Tormoz pedali holati", "gearbox", "Gearbox", "getBrakePedalState"},
            {"To‘xtash tormozi", "gearbox", "Gearbox", "getParkBrakeSwitch"},
            {"Avtomatik ushlab turish (AVH)", "adas", "ADAS", "getAVHState"},
            {"Rul (burchak, tezlik)", "bodywork", "Bodywork", "getSteeringWheelValue", "1", "2"},
            {"Motor quvvati", "engine", "Engine", "getEnginePower"},
            {"Yo‘l qiyaligi", "sensor", "Sensor", "getSlope"},
            {"Tashqi yorug‘lik", "sensor", "Sensor", "getLightIntensity"},
            {"Chiroqlar (1–8)", "light", "Light", "getLightStatus", "1", "8"},
            {"Eshik qulflari (1–5)", "doorlock", "DoorLock", "getDoorLockStatus", "1", "5"},
            {"Xavfsizlik kamarlari (1–2)", "safetybelt", "SafetyBelt", "getSafetyBeltStatus", "1", "2"},
            {"Old yo‘lovchi o‘rindig‘i", "safetybelt", "SafetyBelt", "getPassengerStatus", "1", "1"},
            {"Parktronik masofalari", "radar", "Radar", "getAllRadarDistance"},
            {"Signalizatsiya holati", "bodywork", "Bodywork", "getAlarmState"},
            {"Parktronik datchiklari holati", "radar", "Radar", "getAllRadarProbeStates"},
            {"Oyna holati (1–4)", "bodywork", "Bodywork", "getWindowState", "1", "4"},
            {"Shina bosimi holati (1–4)", "tyre", "Tyre", "getTyrePressureState", "1", "4"},
            {"Shina datchigi signali (1–4)", "tyre", "Tyre", "getTyreSignalState", "1", "4"},
            {"Shina datchigi batareyasi", "tyre", "Tyre", "getTyreBatteryState"},
            {"Zaryad porti qulfi", "charging", "Charging", "getChargingPortLockRebackState"},
            {"Batareya boshqaruvi (BMS) holati", "charging", "Charging", "getBatteryManagementDeviceState"},
            {"Rejali zaryad holati", "charging", "Charging", "getChargingScheduleState"},
            {"Rejali zaryad yoqilgan", "charging", "Charging", "getChargingScheduleEnableState"},
            {"Quvvat berish so‘rovi (V2L)", "charging", "Charging", "getDischargeRequestState"},
            {"Konditsioner kompressori", "ac", "Ac", "getAcCompressorMode"},
            {"Shamollatish", "ac", "Ac", "getAcVentilationState"},
            {"Haydash sozlamasi", "setting", "Setting", "getDriveConfig"},
            {"Videoregistrator", "setting", "Setting", "getDrivingRecorderSwitchState"},
            {"Yurgan vaqt, soat", "statistic", "Statistic", "getTravelTime", "1", "1"},
            {"Nosozlik belgilari (1–23)", "instrument", "Instrument", "getMalfunctionInfo", "1", "23"},
            {"Xizmat (kun, km)", "instrument", "Instrument", "getMaintenanceInfo", "1", "2"},
    };

    /** Battery values the SDK names; read raw, since their scale on this car is not known. */
    private static final java.util.regex.Pattern BATTERY_FEATURES = java.util.regex.Pattern.compile(
            "^STATISTIC_(INSTANTANEOUS_CURRENT|BATTERY_AVAILABLE_POWER|MAX_CHARGE_CURRENT_ALLOW)$");
    private static final Map<String, String> BATTERY_FEATURE_TITLES = Map.of(
            "STATISTIC_INSTANTANEOUS_CURRENT", "Batareya toki (xom)",
            "STATISTIC_BATTERY_AVAILABLE_POWER", "Batareya beradigan quvvat (xom)",
            "STATISTIC_MAX_CHARGE_CURRENT_ALLOW", "Ruxsat etilgan zaryad toki (xom)");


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
    private Map<String, String> live = Map.of();

    VehicleDetail(Context context) {
        this.context = context;
    }

    void clear() {
        fields.clear();
        signals = Map.of();
        malfunctions = null;
        issues = null;
        issuesDueAt = 0;
        live = Map.of();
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
        if (part == Part.FAULTS) {
            readFaults(sdk);
            // In the same turn: one more group would crowd out the others on a slow vehicle bus.
            live = readLive(sdk);
        }
        return values();
    }

    private Values values() {
        Map<DiagnosticField, Double> all = new LinkedHashMap<>();
        for (Map<DiagnosticField, Double> values : fields.values()) all.putAll(values);
        return new Values(Collections.unmodifiableMap(all), signals, malfunctions, issues, live);
    }

    private static Map<String, String> readLive(BydSdk sdk) {
        Map<String, String> found = new LinkedHashMap<>();
        for (String[] row : LIVE) {
            BydSdk.Device device = BydSdkProbe.extra(sdk, row[1], row[2]);
            if (row.length == 4) {
                BydSdk.Reply reply = device.call(row[3]);
                if (reply.isOk()) found.put(row[0], BydSdkProbe.formatValue(reply.value()));
                continue;
            }
            java.util.List<String> values = new java.util.ArrayList<>();
            for (int i = Integer.parseInt(row[4]); i <= Integer.parseInt(row[5]); i++) {
                BydSdk.Reply reply = device.call(row[3], int.class, i);
                if (!reply.isOk()) break;
                values.add(BydSdkProbe.formatValue(reply.value()));
            }
            if (!values.isEmpty()) found.put(row[0], String.join(", ", values));
        }
        BydSdk.Device statistic = sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
        BydSdkProbe.featureIds(BATTERY_FEATURES, "", "$Statistic").forEach((name, id) -> {
            BydSdk.Reply reply = statistic.call("get", new Class<?>[]{int.class, int.class},
                    BydSdkProbe.STATISTIC_DEVICE_TYPE, id);
            if (reply.isOk()) found.put(BATTERY_FEATURE_TITLES.get(name), BydSdkProbe.formatValue(reply.value()));
        });
        return Collections.unmodifiableMap(found);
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
