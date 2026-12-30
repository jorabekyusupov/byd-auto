package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class VehicleHealthTest {
    private static final long NOW = 1_798_000_000_000L;
    private static final VehicleHealth.Access CONNECTED = new VehicleHealth.Access("shell", "connected", 0);

    private static final VehicleDetail.Values NO_DETAIL = VehicleDetail.Values.NONE;

    /** Values read from the real car on 2026-11-29. */
    private static JSONObject status(double fl, double fr, double rl, double rr, double volts) throws Exception {
        return new JSONObject().put("status", "ready").put("speedKmh", 0).put("auxBatteryV", volts)
                .put("tpms", new JSONObject().put("fl", wheel(fl)).put("fr", wheel(fr))
                        .put("rl", wheel(rl)).put("rr", wheel(rr)))
                .put("body", new JSONObject().put("doorsClosed", true).put("openDoors", new JSONArray())
                        .put("windowsClosed", true).put("sunroofOpen", false).put("powerLevel", 2));
    }

    private static JSONObject wheel(double bar) throws Exception {
        return new JSONObject().put("bar", bar).put("leak", false);
    }

    private static Map<String, Double> telemetry() {
        return new HashMap<>(Map.of("oemSohPct", 91.0, "estimatedCapacityKwh", 68.0, "maintenanceKm", 20_001.0));
    }

    private static HealthHistory empty() {
        return new HealthHistory((String) null);
    }

    private static JSONObject section(String json, String id) throws Exception {
        JSONArray sections = new JSONObject(json).getJSONArray("sections");
        for (int i = 0; i < sections.length(); i++) {
            if (sections.getJSONObject(i).getString("id").equals(id)) return sections.getJSONObject(i);
        }
        throw new AssertionError(id);
    }

    private static String tone(String json, String id) throws Exception {
        return section(json, id).getString("tone");
    }

    @Test
    public void realCarValuesAreFine() throws Exception {
        String json = VehicleHealth.assess(status(2.18, 2.10, 2.15, 2.15, 13.7), telemetry(), empty(), CONNECTED, NO_DETAIL);
        assertEquals("ok", new JSONObject(json).getString("tone"));
        assertEquals("91% SOH", section(json, "battery").getString("value"));
        assertEquals("2,10–2,18 bar", section(json, "tyres").getString("value"));
        // 20 001 km is the largest value the SDK reports, not a distance left.
        assertEquals("O‘rnatilmagan", section(json, "service").getString("value"));
        assertEquals("muted", tone(json, "service"));
    }

    @Test
    public void serviceDistanceIsJudgedWhenTheCarReportsOne() throws Exception {
        Map<String, Double> telemetry = telemetry();
        telemetry.put("maintenanceKm", 4_200.0);
        String json = VehicleHealth.assess(status(2.18, 2.10, 2.15, 2.15, 13.7), telemetry, empty(), CONNECTED, NO_DETAIL);
        assertEquals("4 200 km qoldi", section(json, "service").getString("value"));
        assertEquals("ok", tone(json, "service"));
    }

    @Test
    public void signalsNamedByTheSdkAreDecoded() throws Exception {
        JSONObject car = status(2.18, 2.10, 2.15, 2.15, 13.7);
        VehicleDetail.Values healthy = new VehicleDetail.Values(Map.of(),
                Map.of(VehicleDetail.BRAKE_FLUID, 2, VehicleDetail.CHARGER, 1), null, null, Map.of());
        String fine = VehicleHealth.assess(car, telemetry(), empty(), CONNECTED, healthy);
        assertEquals("ok", tone(fine, "faults"));
        assertEquals(0, section(fine, "faults").getJSONArray("unconfirmed").length());
        VehicleDetail.Values low = new VehicleDetail.Values(Map.of(),
                Map.of(VehicleDetail.BRAKE_FLUID, 1, VehicleDetail.CHARGER, 0), null, null, Map.of());
        String bad = VehicleHealth.assess(car, telemetry(), empty(), CONNECTED, low);
        assertEquals("warn", tone(bad, "faults"));
        assertEquals("Zaryadlovchi signali: 0", section(bad, "faults").getJSONArray("unconfirmed").getString(0));
    }

    @Test
    public void limitsRaiseTheirOwnSection() throws Exception {
        JSONObject status = status(1.80, 2.15, 2.15, 2.15, 11.8);
        status.getJSONObject("body").put("doorsClosed", false).put("openDoors", new JSONArray().put("Bagaj"));
        Map<String, Double> telemetry = telemetry();
        telemetry.put("oemSohPct", 78.0);
        telemetry.put("maintenanceKm", 500.0);
        String json = VehicleHealth.assess(status, telemetry, empty(), new VehicleHealth.Access("shell", "connected", 2), NO_DETAIL);
        assertEquals("danger", new JSONObject(json).getString("tone"));
        assertEquals("danger", tone(json, "tyres"));
        for (String id : new String[]{"battery", "aux", "service", "body", "access"}) assertEquals(id, "warn", tone(json, id));
        status.put("speedKmh", 40);
        assertEquals("danger", tone(VehicleHealth.assess(status, telemetry, empty(), CONNECTED, NO_DETAIL), "body"));
    }

    @Test
    public void missingDataIsNeverCalledGood() throws Exception {
        String json = VehicleHealth.assess(new JSONObject().put("status", "unavailable"), Map.of(), empty(),
                new VehicleHealth.Access("direct", "off", 0), NO_DETAIL);
        for (String id : new String[]{"battery", "aux", "tyres", "service", "body"}) assertEquals("muted", tone(json, id));
        assertEquals("danger", tone(json, "access"));
        String partly = VehicleHealth.assess(new JSONObject().put("status", "ready"), telemetry(), empty(), CONNECTED, NO_DETAIL);
        assertTrue(new JSONObject(partly).getString("summary").contains("3 ta bo‘limda ma’lumot yo‘q"));
    }

    @Test
    public void unconfirmedValuesAreShownButNeverJudged() throws Exception {
        JSONObject car = status(2.18, 2.10, 2.15, 2.15, 13.7);
        String plain = VehicleHealth.assess(car, telemetry(), empty(), CONNECTED, NO_DETAIL);
        assertEquals(6, new JSONObject(plain).getJSONArray("sections").length());
        VehicleDetail.Values detail = new VehicleDetail.Values(Map.of(
                DiagnosticField.PACK_VOLTAGE, 900.0, DiagnosticField.INSULATION, 2.0,
                DiagnosticField.MOTOR_TEMP, 170.0), Map.of("ABS", 1), true, 3, Map.of("Tormoz pedali", "31"));
        String json = VehicleHealth.assess(car, telemetry(), empty(), CONNECTED, detail);
        JSONObject root = new JSONObject(json);
        assertEquals("ok", root.getString("tone"));
        assertEquals("Tekshirilgan qiymatlar me’yorda", root.getString("summary"));
        assertEquals(9, root.getJSONArray("sections").length());
        assertEquals("Tormoz pedali: 31 %", section(json, "signals").getJSONArray("notes").getString(0));
        assertEquals("Umumiy kuchlanish: 900 V",
                section(json, "battery").getJSONArray("unconfirmed").getString(0));
        assertEquals("170 °C", section(json, "motor").getString("value"));
        assertEquals("muted", tone(json, "faults"));
        assertEquals("ABS signali: 1", section(json, "faults").getJSONArray("unconfirmed").getString(2));
    }

    @Test
    public void cellSpreadAndBatteryTemperatureAreJudged() throws Exception {
        JSONObject car = status(2.18, 2.10, 2.15, 2.15, 13.7);
        String healthy = VehicleHealth.assess(car, telemetry(), empty(), CONNECTED, new VehicleDetail.Values(Map.of(
                DiagnosticField.CELL_HIGH, 3.237, DiagnosticField.CELL_LOW, 3.224,
                DiagnosticField.TEMP_HIGH, 2.0, DiagnosticField.TEMP_LOW, -1.0), Map.of(), null, null, Map.of()));
        assertEquals("ok", tone(healthy, "battery"));
        JSONArray notes = section(healthy, "battery").getJSONArray("notes");
        assertEquals("Yacheykalar: 3,224–3,237 V, farqi 13 mV", notes.getString(1));
        assertEquals("Batareya harorati: -1…2 °C", notes.getString(2));
        assertTrue(notes.getString(3).startsWith("Batareya sovuq"));
        assertEquals(0, section(healthy, "battery").getJSONArray("unconfirmed").length());

        String uneven = VehicleHealth.assess(car, telemetry(), empty(), CONNECTED, new VehicleDetail.Values(Map.of(
                DiagnosticField.CELL_HIGH, 3.326, DiagnosticField.CELL_LOW, 3.001,
                DiagnosticField.TEMP_HIGH, 70.0, DiagnosticField.TEMP_LOW, 20.0), Map.of(), null, null, Map.of()));
        assertEquals("warn", tone(uneven, "battery"));
        assertTrue(section(uneven, "battery").getJSONArray("notes").toString().contains("Batareya juda issiq"));
    }

    @Test
    public void malfunctionListAndIssueCountAreParsed() {
        assertEquals(false, VehicleDetail.hasEntries("[]"));
        assertEquals(true, VehicleDetail.hasEntries("[12]"));
        assertEquals(false, VehicleDetail.hasEntries(java.util.List.of()));
        assertNull(VehicleDetail.hasEntries(-1.0));
        assertEquals(Integer.valueOf(2), VehicleDetail.issueCount(
                BydSdkProbe.carStatusEntries("Row: 7 id=8, key=car_status_issue_num, value=2")));
        assertNull(VehicleDetail.issueCount(BydSdkProbe.carStatusEntries("Error: denied")));
    }

    @Test
    public void slowLeakIsFoundButWeatherIsNot() throws Exception {
        HealthHistory cold = empty();
        HealthHistory leak = empty();
        for (int day = 0; day < 8; day++) {
            double weather = 2.40 - day * 0.02;
            JSONObject all = status(weather, weather, weather, weather, 13.7);
            cold.record(100 + day, VehicleHealth.samples(all, telemetry()), NOW);
            JSONObject one = status(weather, weather, weather - day * 0.02, weather, 13.7);
            leak.record(100 + day, VehicleHealth.samples(one, telemetry()), NOW);
        }
        JSONObject current = status(2.26, 2.26, 2.12, 2.26, 13.7);
        assertEquals("ok", tone(VehicleHealth.assess(current, telemetry(), cold, CONNECTED, NO_DETAIL), "tyres"));
        String json = VehicleHealth.assess(current, telemetry(), leak, CONNECTED, NO_DETAIL);
        assertEquals("warn", tone(json, "tyres"));
        assertTrue(section(json, "tyres").getJSONArray("notes").toString().contains("Orqa chap: 7 kunda"));
    }

    @Test
    public void fadingAuxiliaryBatteryIsReported() throws Exception {
        HealthHistory history = empty();
        history.record(100, Map.of(HealthHistory.VOLTAGE, 13.7), NOW);
        history.record(110, Map.of(HealthHistory.VOLTAGE, 13.1), NOW);
        String json = VehicleHealth.assess(status(2.2, 2.2, 2.2, 2.2, 13.1), telemetry(), history, CONNECTED, NO_DETAIL);
        assertEquals("warn", tone(json, "aux"));
    }

    @Test
    public void voltageIsKeptOnlyWhileTheCarIsOn() throws Exception {
        JSONObject status = status(2.2, 2.2, 2.2, 2.2, 12.4);
        status.getJSONObject("body").put("powerLevel", 1);
        assertFalse(VehicleHealth.samples(status, telemetry()).containsKey(HealthHistory.VOLTAGE));
    }

    @Test
    public void historySurvivesRestartAndIgnoresBadInput() {
        HealthHistory history = empty();
        history.record(100, Map.of("fl", 2.0), NOW);
        history.record(100, Map.of("fl", 2.2), NOW);
        history.record(105, Map.of("fl", 2.0), NOW);
        history.record(1, Map.of("fl", 9.0), 1_000);
        HealthHistory restored = new HealthHistory(history.toJson());
        assertEquals(2, restored.dayCount());
        assertEquals(-0.1, restored.change("fl", 3, 30).difference(), 1e-9);
        assertNull(restored.change("fl", 6, 30));
        assertNull(restored.change("fr", 3, 30));
        assertEquals(0, new HealthHistory("{broken").dayCount());
        for (int day = 0; day < 300; day++) restored.record(200 + day, Map.of("fl", 2.0), NOW);
        assertEquals(180, restored.dayCount());
    }

    @SuppressWarnings("unused")
    public static class FakeDevice {
        public double getMaxCellVoltage() { return 0; }
        public int[] getCellTemps() { return null; }
        public String getBatteryHealthText() { return ""; }
        public int getCellVoltage(int cell) { return 0; }
        public void getCurrentReset() {}
        public int setCellVoltage() { return 0; }
    }

    @Test
    public void detailProbeCallsOnlyNumericGetters() {
        assertEquals(Set.of("getMaxCellVoltage", "getCellTemps"), BydSdkProbe.detailGetters(FakeDevice.class));
    }

    @Test
    public void lockBeltAndAvhCodesSeenOnTheCarAreNamed() {
        assertEquals("Eshiklar qulflangan", VehicleHealth.decodedLive("Eshik qulflari (1–5)", "2, 2, 2, 2, 2"));
        assertEquals("Eshiklar qulflanmagan", VehicleHealth.decodedLive("Eshik qulflari (1–5)", "1, 1, 1, 1, 2"));
        assertEquals("Eshiklar: 3 tasi qulflangan", VehicleHealth.decodedLive("Eshik qulflari (1–5)", "1, 2, 2, 2, 2"));
        assertEquals(null, VehicleHealth.decodedLive("Eshik qulflari (1–5)", "0, 2, 2, 2, 2"));
        assertEquals("Kamar taqilgan: yo‘lovchi", VehicleHealth.decodedLive("Xavfsizlik kamarlari (1–2)", "0, 1"));
        assertEquals("Kamarlar taqilmagan", VehicleHealth.decodedLive("Xavfsizlik kamarlari (1–2)", "0, 0"));
        assertEquals("AVH yoqilgan", VehicleHealth.decodedLive("Avtomatik ushlab turish (AVH)", "1"));
        assertEquals("Chiroqlar: gabarit, yaqin", VehicleHealth.decodedLive("Chiroqlar (1–8)", "1, 1, 0, 0, 0, 0, 0, 0"));
        assertEquals("Chiroqlar o‘chiq", VehicleHealth.decodedLive("Chiroqlar (1–8)", "0, 0, 0, 0, 0, 0, 0, 0"));
        assertEquals("Batareya toki: 112,6 A", VehicleHealth.decodedLive("Batareya toki (xom)", "6126"));
        assertEquals("Batareya toki: -27,8 A", VehicleHealth.decodedLive("Batareya toki (xom)", "4722"));
        assertEquals(null, VehicleHealth.decodedLive("Batareya toki (xom)", "0"));
        assertEquals("Tormoz qo‘yib yuborilgan", VehicleHealth.decodedLive("Tormoz pedali holati", "2"));
        assertEquals("To‘xtash tormozi yoqilgan", VehicleHealth.decodedLive("To‘xtash tormozi", "1"));
        assertEquals("Old yo‘lovchi o‘rindig‘i band", VehicleHealth.decodedLive("Old yo‘lovchi o‘rindig‘i", "1"));
        assertEquals("Gaz pedali: 70 %", VehicleHealth.decodedLive("Gaz pedali", "70"));
        assertEquals("Motor quvvati: 52 kW", VehicleHealth.decodedLive("Motor quvvati", "52"));
        assertEquals(null, VehicleHealth.decodedLive("Chiroqlar (1–8)", "3, 0, 0, 0, 0, 0, 0, 0"));
    }
}
