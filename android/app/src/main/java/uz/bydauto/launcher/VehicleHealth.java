package uz.bydauto.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns the values already read from the car into plain assessments. It does not read trouble codes,
 * so a good result means only that nothing is wrong in the values shown.
 */
final class VehicleHealth {
    static final String LOADING = "{\"status\":\"loading\"}";
    private static final String[] TYRE_NAMES = {"Old chap", "Old o‘ng", "Orqa chap", "Orqa o‘ng"};

    // The tyre and 12 V limits match those of the vehicle dialog in launcher.js.
    private static final double TYRE_DANGER_BAR = 1.85;
    private static final double TYRE_WARN_BAR = 2.05;
    private static final double TYRE_UNEVEN_BAR = 0.25;
    private static final double TYRE_LOSS_BAR = 0.12;
    private static final double AUX_WARN_V = 12.0;
    private static final double AUX_DANGER_V = 11.5;
    private static final double AUX_FADE_V = 0.4;
    // Chosen here, not taken from BYD: a healthy pack read 9 and 13 mV at 41–57% charge.
    private static final double CELL_SPREAD_WARN_V = 0.150;
    private static final double BATTERY_HOT_C = 50;
    private static final double BATTERY_COLD_C = 0;
    private static final double SOH_WARN = 80;
    private static final double SOH_DANGER = 70;
    private static final double SERVICE_SOON_KM = 1_000;
    private static final double SERVICE_UNSET_KM = 20_001;
    private static final double MOVING_KMH = 3;

    /** Ordered by urgency. NONE: no data, so nothing can be said. */
    enum Tone {
        NONE("muted"), OK("ok"), WARN("warn"), DANGER("danger");

        final String css;

        Tone(String css) {
            this.css = css;
        }
    }

    /** How reading itself works: the daemon state and the reads paused because they hung. */
    record Access(String transport, String shell, int pausedReads) {}

    private static final class Section {
        final String id;
        final String title;
        Tone tone = Tone.NONE;
        String value = "—";
        final List<String> notes = new ArrayList<>();
        /** Shown apart and never judged: units or meaning are not confirmed on this car. */
        final List<String> unconfirmed = new ArrayList<>();

        Section(String id, String title) {
            this.id = id;
            this.title = title;
        }

        void raise(Tone to, String note) {
            if (to.compareTo(tone) > 0) tone = to;
            if (note != null) notes.add(note);
        }
    }

    private VehicleHealth() {}

    /** The values worth keeping day by day. */
    static Map<String, Double> samples(JSONObject status, Map<String, Double> telemetry) {
        Map<String, Double> samples = new TreeMap<>();
        // With the car on, the converter holds the 12 V line; at other times the voltage means something else.
        JSONObject body = status.optJSONObject("body");
        if (body != null && body.optInt("powerLevel", 0) >= 2) {
            put(samples, HealthHistory.VOLTAGE, status.optDouble("auxBatteryV", Double.NaN));
        }
        for (String tyre : HealthHistory.TYRES) put(samples, tyre, bar(status, tyre));
        put(samples, HealthHistory.SOH, telemetry.getOrDefault("oemSohPct", Double.NaN));
        return samples;
    }

    static String assess(JSONObject status, Map<String, Double> telemetry, HealthHistory history, Access access,
                         VehicleDetail.Values detail) {
        List<Section> sections = new ArrayList<>(List.of(battery(status, telemetry, history, detail),
                auxiliary(status, history), tyres(status, history), service(telemetry), body(status)));
        for (Section section : List.of(motor(detail), faults(detail), live(detail))) {
            if (!section.unconfirmed.isEmpty() || !section.notes.isEmpty()) sections.add(section);
        }
        sections.add(access(status, telemetry, access));
        Tone worst = Tone.NONE;
        int attention = 0;
        int missing = 0;
        for (Section section : sections) {
            if (section.tone.compareTo(worst) > 0) worst = section.tone;
            if (section.tone.compareTo(Tone.WARN) >= 0) attention++;
            // A section that explains itself, such as a service interval the car never set, is not missing.
            if (section.tone == Tone.NONE && section.unconfirmed.isEmpty() && section.notes.isEmpty()) missing++;
        }
        String summary = switch (worst) {
            case NONE -> "Avtomobildan ma’lumot olinmadi";
            case OK -> missing == 0 ? "Tekshirilgan qiymatlar me’yorda"
                    : "Olingan qiymatlar me’yorda, " + missing + " ta bo‘limda ma’lumot yo‘q";
            case WARN -> attention + " ta bo‘limga e’tibor bering";
            case DANGER -> "Muammo bor: " + attention + " ta bo‘limni tekshiring";
        };
        try {
            JSONArray list = new JSONArray();
            for (Section section : sections) {
                list.put(new JSONObject()
                        .put("id", section.id)
                        .put("title", section.title)
                        .put("tone", section.tone.css)
                        .put("value", section.value)
                        .put("notes", new JSONArray(section.notes))
                        .put("unconfirmed", new JSONArray(section.unconfirmed)));
            }
            return new JSONObject()
                    .put("status", "ready")
                    .put("tone", worst.css)
                    .put("summary", summary)
                    .put("historyDays", history.dayCount())
                    .put("sections", list)
                    .toString();
        } catch (JSONException impossible) {
            return LOADING;
        }
    }

    private static Section battery(JSONObject status, Map<String, Double> telemetry, HealthHistory history,
                                   VehicleDetail.Values detail) {
        Section section = new Section("battery", "Yuqori kuchlanishli batareya");
        Double oem = telemetry.get("oemSohPct");
        Double soh = oem != null ? oem : telemetry.get("estimatedSohPct");
        if (soh != null) {
            section.value = (oem != null ? "" : "≈ ") + number(soh, 0) + "% SOH";
            if (soh < SOH_DANGER) section.raise(Tone.DANGER, "Sig‘im 70% dan past. Batareyani servisda tekshirtiring.");
            else if (soh < SOH_WARN) section.raise(Tone.WARN, "Sig‘im sezilarli kamaygan.");
            else section.raise(Tone.OK, null);
        }
        Double capacity = telemetry.get("estimatedCapacityKwh");
        if (capacity != null) section.notes.add("Hisoblangan sig‘im: ≈ " + number(capacity, 1) + " kWh");
        JSONObject consumption = status.optJSONObject("consumption");
        double recent = consumption == null ? Double.NaN : consumption.optDouble("last50", Double.NaN);
        if (Double.isFinite(recent)) section.notes.add("Oxirgi 50 km sarfi: " + number(recent, 1) + " kWh/100 km");
        HealthHistory.Change change = history.change(HealthHistory.SOH, 30, 180);
        if (change != null) {
            section.notes.add(change.days() + " kunda SOH: " + number(change.from(), 0)
                    + "% → " + number(change.to(), 0) + "%");
        }
        double high = value(detail, DiagnosticField.CELL_HIGH);
        double low = value(detail, DiagnosticField.CELL_LOW);
        String spread = DiagnosticField.cellSpread(high, low);
        if (spread != null) {
            section.notes.add("Yacheykalar: " + number(low, 3) + "–" + number(high, 3) + " V, farqi " + spread);
            if (high - low >= CELL_SPREAD_WARN_V) {
                section.raise(Tone.WARN, "Yacheykalar farqi katta. Takrorlansa, batareyani servisda tekshirtiring.");
            }
        }
        double hot = value(detail, DiagnosticField.TEMP_HIGH);
        double cold = value(detail, DiagnosticField.TEMP_LOW);
        if (hot >= cold) {
            section.notes.add("Batareya harorati: " + number(cold, 0) + "…" + number(hot, 0) + " °C");
            if (hot >= BATTERY_HOT_C) section.raise(Tone.WARN, "Batareya juda issiq.");
            else if (cold < BATTERY_COLD_C) section.notes.add("Batareya sovuq: zaryadlash va rekuperatsiya sekinlashadi.");
        }
        double volts = value(detail, DiagnosticField.PACK_VOLTAGE);
        if (Double.isFinite(volts)) section.unconfirmed.add("Umumiy kuchlanish: " + number(volts, 0) + " V");
        double insulation = value(detail, DiagnosticField.INSULATION);
        if (Double.isFinite(insulation)) section.unconfirmed.add("Izolyatsiya: " + number(insulation, 0) + " kΩ");
        return section;
    }

    private static double value(VehicleDetail.Values detail, DiagnosticField field) {
        return detail.fields().getOrDefault(field, Double.NaN);
    }

    private static Section motor(VehicleDetail.Values detail) {
        Section section = new Section("motor", "Motor");
        double motor = value(detail, DiagnosticField.MOTOR_TEMP);
        double inverter = value(detail, DiagnosticField.INVERTER_TEMP);
        if (Double.isFinite(motor)) section.unconfirmed.add("Old motor: " + number(motor, 0) + " °C");
        if (Double.isFinite(inverter)) section.unconfirmed.add("Old invertor: " + number(inverter, 0) + " °C");
        double hottest = Double.isNaN(motor) ? inverter : Double.isNaN(inverter) ? motor : Math.max(motor, inverter);
        if (Double.isFinite(hottest)) section.value = number(hottest, 0) + " °C";
        return section;
    }

    /** As the car reports them. None is judged: each was seen once and its scale is not confirmed. */
    private static Section live(VehicleDetail.Values detail) {
        Section section = new Section("signals", "Jonli signallar");
        if (!detail.live().isEmpty()) section.value = detail.live().size() + " ta signal";
        detail.live().forEach((name, value) -> {
            String known = decodedLive(name, value);
            if (known != null) section.notes.add(known);
            else section.unconfirmed.add(name + ": " + value);
        });
        return section;
    }

    /**
     * The codes checked on the car on 2026-12-27 with two reports, one with the doors locked, the
     * belts on, the night lights on and AVH on, one with all of them off, and on 2026-12-28 with two
     * reports taken while driving (brake released reads state 2 and depth 0, the parking brake 0, an
     * occupied front passenger seat 1). Null for anything else.
     */
    static String decodedLive(String name, String value) {
        String[] parts = value.split(", ");
        if (name.startsWith("Eshik qulflari") && parts.length >= 4) {
            int locked = 0;
            for (int i = 0; i < 4; i++) {
                if (parts[i].equals("2")) locked++;
                else if (!parts[i].equals("1")) return null;
            }
            // The fifth lock read 2 in both states; what it belongs to is not known.
            return locked == 4 ? "Eshiklar qulflangan" : locked == 0 ? "Eshiklar qulflanmagan"
                    : "Eshiklar: " + locked + " tasi qulflangan";
        }
        if (name.startsWith("Xavfsizlik kamarlari") && parts.length >= 2) {
            String[] seats = {"haydovchi", "yo‘lovchi"};
            List<String> worn = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                if (parts[i].equals("1")) worn.add(seats[i]);
                else if (!parts[i].equals("0")) return null;
            }
            return worn.isEmpty() ? "Kamarlar taqilmagan" : "Kamar taqilgan: " + String.join(", ", worn);
        }
        // Seen with the ordinary night lights on: the first two read 1. Which lamp each is stays open.
        // The order is the SDK's own table, as two other projects use it; with them the car reads
        // 1 on the first two.
        if (name.startsWith("Chiroqlar") && parts.length >= 2 && value.matches("[01](, [01])*")) {
            String[] lamps = {"gabarit", "yaqin", "uzoq", "chap burilish", "o‘ng burilish",
                    "old tuman", "orqa tuman", "oyoq yoritgichi"};
            List<String> lit = new ArrayList<>();
            for (int i = 0; i < parts.length && i < lamps.length; i++) if (parts[i].equals("1")) lit.add(lamps[i]);
            return lit.isEmpty() ? "Chiroqlar o‘chiq" : "Chiroqlar: " + String.join(", ", lit);
        }
        if (name.equals("Tormoz pedali holati")) {
            if (value.equals("1")) return "Tormoz bosilgan";
            if (value.equals("2")) return "Tormoz qo‘yib yuborilgan";
        }
        if (name.equals("To‘xtash tormozi")) {
            if (value.equals("1")) return "To‘xtash tormozi yoqilgan";
            if (value.equals("0")) return "To‘xtash tormozi o‘chiq";
        }
        if (name.equals("Old yo‘lovchi o‘rindig‘i")) {
            if (value.equals("1")) return "Old yo‘lovchi o‘rindig‘i band";
            if (value.equals("0")) return "Old yo‘lovchi o‘rindig‘i bo‘sh";
        }
        if (value.matches("-?\\d+(\\.\\d+)?")) {
            if (name.equals("Gaz pedali") || name.equals("Tormoz pedali")) return name + ": " + value + " %";
            if (name.equals("Motor quvvati")) return name + ": " + value + " kW";
            if (name.startsWith("Batareya toki")) {
                double raw = Double.parseDouble(value);
                if (raw >= 1 && raw <= 20_000) {
                    return "Batareya toki: " + number(BydVehicleStatus.batteryAmps((int) raw), 1) + " A";
                }
            }
        }
        if (name.startsWith("Avtomatik ushlab turish")) {
            if (value.equals("1")) return "AVH yoqilgan";
            if (value.equals("0")) return "AVH o‘chiq";
        }
        return null;
    }

    /** Raw signals only: until compared with the dashboard, no number here is called good or bad. */
    private static Section faults(VehicleDetail.Values detail) {
        Section section = new Section("faults", "Nosozliklar");
        section.value = detail.issues() != null ? "BYD hisobida: " + detail.issues() + " ta" : "Faqat signallar";
        if (detail.issues() != null) section.unconfirmed.add("Faol muammolar soni: " + detail.issues());
        if (detail.malfunctions() != null) {
            section.unconfirmed.add(detail.malfunctions() ? "Nosozlik ro‘yxati bo‘sh emas" : "Nosozlik ro‘yxati bo‘sh");
        }
        detail.signals().forEach((name, raw) -> {
            if (!decoded(section, name, raw)) section.unconfirmed.add(name + " signali: " + raw);
        });
        return section;
    }

    /**
     * The two signals whose numbers BYD's own SDK constants name. The rest stay raw: a warning lamp
     * that reads 0 on a healthy car proves nothing about what it reads on a faulty one.
     */
    private static boolean decoded(Section section, String name, int raw) {
        if (name.equals(VehicleDetail.BRAKE_FLUID)) {
            if (raw == 2) section.raise(Tone.OK, "Tormoz suyuqligi: me’yorda");
            else if (raw == 1) section.raise(Tone.WARN, "Tormoz suyuqligi past. Sathini tekshiring.");
            return raw == 1 || raw == 2;
        }
        if (name.equals(VehicleDetail.CHARGER)) {
            if (raw == 1) section.raise(Tone.OK, "Zaryadlovchi: nosozlik yo‘q");
            else if (raw == 2) section.raise(Tone.WARN, "Zaryadlovchida yengil nosozlik qayd etilgan.");
            else if (raw == 3) section.raise(Tone.WARN, "Zaryadlovchida jiddiy nosozlik qayd etilgan.");
            return raw >= 1 && raw <= 3;
        }
        return false;
    }

    private static Section auxiliary(JSONObject status, HealthHistory history) {
        Section section = new Section("aux", "12 V akkumulyator");
        double volts = status.optDouble("auxBatteryV", Double.NaN);
        if (Double.isFinite(volts)) {
            section.value = number(volts, 1) + " V";
            if (volts < AUX_DANGER_V) {
                section.raise(Tone.DANGER, "Kuchlanish juda past, avtomobil yoqilmay qolishi mumkin.");
            } else if (volts < AUX_WARN_V) {
                section.raise(Tone.WARN, "Kuchlanish past. Akkumulyatorni tekshirtiring.");
            } else {
                section.raise(Tone.OK, null);
            }
        }
        HealthHistory.Change change = history.change(HealthHistory.VOLTAGE, 3, 30);
        if (change != null) {
            section.notes.add(change.days() + " kunda: " + number(change.from(), 1)
                    + " → " + number(change.to(), 1) + " V");
            if (section.tone != Tone.NONE && change.difference() <= -AUX_FADE_V) {
                section.raise(Tone.WARN, "Yoqilgan holatdagi kuchlanish pasaymoqda.");
            }
        }
        return section;
    }

    private static Section tyres(JSONObject status, HealthHistory history) {
        Section section = new Section("tyres", "Shinalar");
        double[] bars = new double[4];
        double lowest = Double.POSITIVE_INFINITY;
        double highest = Double.NEGATIVE_INFINITY;
        JSONObject tpms = status.optJSONObject("tpms");
        int read = 0;
        for (int i = 0; i < bars.length; i++) {
            JSONObject wheel = tpms == null ? null : tpms.optJSONObject(HealthHistory.TYRES[i]);
            bars[i] = wheel == null ? Double.NaN : wheel.optDouble("bar", Double.NaN);
            if (wheel != null && wheel.optBoolean("leak", false)) {
                section.raise(Tone.DANGER, TYRE_NAMES[i] + ": havo chiqmoqda.");
            }
            if (!Double.isFinite(bars[i])) continue;
            read++;
            lowest = Math.min(lowest, bars[i]);
            highest = Math.max(highest, bars[i]);
            section.raise(Tone.OK, null);
            if (bars[i] < TYRE_DANGER_BAR) {
                section.raise(Tone.DANGER, TYRE_NAMES[i] + ": " + number(bars[i], 2) + " bar, juda past.");
            } else if (bars[i] < TYRE_WARN_BAR) {
                section.raise(Tone.WARN, TYRE_NAMES[i] + ": " + number(bars[i], 2) + " bar, past.");
            }
        }
        if (read == 0) return section;
        section.value = lowest == highest ? number(lowest, 2) + " bar"
                : number(lowest, 2) + "–" + number(highest, 2) + " bar";
        if (read < bars.length) section.notes.add(bars.length - read + " ta shina bosimi o‘qilmadi.");
        uneven(section, "Old", bars[0], bars[1]);
        uneven(section, "Orqa", bars[2], bars[3]);
        slowLeaks(section, history);
        return section;
    }

    private static void uneven(Section section, String axle, double left, double right) {
        double difference = Math.abs(left - right);
        if (difference >= TYRE_UNEVEN_BAR) {
            section.raise(Tone.WARN, axle + " shinalar farqi " + number(difference, 2) + " bar.");
        }
    }

    /** Weather moves all four tyres together, so each one is compared with the other three. */
    private static void slowLeaks(Section section, HealthHistory history) {
        HealthHistory.Change[] changes = new HealthHistory.Change[4];
        for (int i = 0; i < changes.length; i++) {
            changes[i] = history.change(HealthHistory.TYRES[i], 3, 30);
            if (changes[i] == null) return;
        }
        boolean found = false;
        for (int i = 0; i < changes.length; i++) {
            List<Double> others = new ArrayList<>();
            for (int j = 0; j < changes.length; j++) if (j != i) others.add(changes[j].difference());
            others.sort(null);
            double lost = others.get(1) - changes[i].difference();
            if (lost >= TYRE_LOSS_BAR) {
                found = true;
                section.raise(Tone.WARN, TYRE_NAMES[i] + ": " + changes[i].days()
                        + " kunda boshqalardan " + number(lost, 2) + " bar ko‘p yo‘qotdi.");
            }
        }
        if (!found) section.notes.add(changes[0].days() + " kunda sekin havo chiqishi sezilmadi.");
    }

    private static Section service(Map<String, Double> telemetry) {
        Section section = new Section("service", "Texnik xizmat");
        Double left = telemetry.get("maintenanceKm");
        if (left == null) return section;
        // BYD's SDK names 20 001 km as the largest value it reports: the car has no interval set.
        if (left >= SERVICE_UNSET_KM) {
            section.value = "O‘rnatilmagan";
            section.notes.add("Avtomobil xizmat oralig‘ini bermayapti. Muddatni servis daftarchasidan kuzating.");
            return section;
        }
        section.value = number(left, 0) + " km qoldi";
        if (left <= 0) section.raise(Tone.WARN, "Texnik xizmat muddati kelgan.");
        else if (left <= SERVICE_SOON_KM) section.raise(Tone.WARN, "Texnik xizmatga yozilish vaqti keldi.");
        else section.raise(Tone.OK, null);
        return section;
    }

    private static Section body(JSONObject status) {
        Section section = new Section("body", "Kuzov");
        JSONObject body = status.optJSONObject("body");
        if (body == null) return section;
        JSONArray open = body.optJSONArray("openDoors");
        if (body.has("doorsClosed")) {
            section.raise(Tone.OK, null);
            section.value = "Eshiklar yopiq";
            if (open != null && open.length() > 0) {
                List<String> names = new ArrayList<>();
                for (int i = 0; i < open.length(); i++) names.add(open.optString(i));
                boolean moving = status.optDouble("speedKmh", 0) >= MOVING_KMH;
                section.value = "Ochiq: " + String.join(", ", names);
                section.raise(moving ? Tone.DANGER : Tone.WARN, moving ? "Avtomobil harakatda, to‘xtab yoping." : null);
            }
        }
        // An open window is a choice, not a fault, so it does not change the assessment.
        if (body.has("windowsClosed")) {
            section.notes.add(body.optBoolean("windowsClosed") ? "Oynalar yopiq" : openWindows(body));
        }
        if (body.has("energyMode")) {
            String name = body.optString("energyModeName", "");
            // The SDK's name for the code is not trusted: this pure EV reports the one called HEV.
            section.unconfirmed.add("Quvvat rejimi: kod " + body.optInt("energyMode")
                    + (name.isEmpty() ? "" : " (SDK nomi: " + name + ")"));
        }
        if (body.has("sunroofOpen")) section.notes.add(body.optBoolean("sunroofOpen") ? "Lyuk ochiq" : "Lyuk yopiq");
        return section;
    }

    private static String openWindows(JSONObject body) {
        JSONObject windows = body.optJSONObject("windows");
        List<String> open = new ArrayList<>();
        String[] keys = {"fl", "fr", "rl", "rr"};
        String[] names = {"old chap", "old o‘ng", "orqa chap", "orqa o‘ng"};
        for (int i = 0; windows != null && i < keys.length; i++) {
            int pct = windows.optInt(keys[i], 0);
            if (pct > 0) open.add(names[i] + " " + pct + "%");
        }
        return open.isEmpty() ? "Ochiq oynalar: " + body.optInt("openWindowCount")
                : "Ochiq oynalar: " + String.join(", ", open);
    }

    private static Section access(JSONObject status, Map<String, Double> telemetry, Access access) {
        Section section = new Section("access", "Launcher aloqasi");
        boolean reading = !telemetry.isEmpty() || "ready".equals(status.optString("status"));
        if (!reading) {
            section.value = "Ma’lumot kelmayapti";
            section.raise(Tone.DANGER, "ADB ruxsatini Sozlamalar → ADB diagnostikasi orqali tekshiring.");
        } else {
            section.value = "Ishlayapti";
            section.raise(Tone.OK, access.shell().equals("connected") ? "ADB xizmati ulangan"
                    : "Oxirgi o‘qish yo‘li: " + access.transport());
        }
        if (access.pausedReads() > 0) {
            section.raise(Tone.WARN, access.pausedReads() + " ta datchik javob bermayapti.");
        }
        return section;
    }

    private static double bar(JSONObject status, String tyre) {
        JSONObject tpms = status.optJSONObject("tpms");
        JSONObject wheel = tpms == null ? null : tpms.optJSONObject(tyre);
        return wheel == null ? Double.NaN : wheel.optDouble("bar", Double.NaN);
    }

    private static void put(Map<String, Double> samples, String name, double value) {
        if (Double.isFinite(value)) samples.put(name, value);
    }

    private static String number(double value, int decimals) {
        return String.format(Locale.ROOT, "%,." + decimals + "f", value).replace(',', ' ').replace('.', ',');
    }
}
