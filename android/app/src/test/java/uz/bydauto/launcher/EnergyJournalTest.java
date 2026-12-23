package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class EnergyJournalTest {
    private static final long T0 = 1_798_000_000_000L;
    private static final long MIN = 60_000L;
    private static final long HOUR = 60 * MIN;

    /** A reading with the head unit awake the whole time since {@code T0}. */
    private static EnergyJournal.Sample awake(long afterMs, double odo, double soc, double kwh, boolean charging) {
        return new EnergyJournal.Sample(T0 + afterMs, 1_000 + afterMs, 1_000 + afterMs, odo, soc, kwh,
                soc * 4, 13.6, charging, charging ? "AC" : null);
    }

    /** A reading after the head unit slept for {@code sleptMs} of the time since {@code T0}. */
    private static EnergyJournal.Sample afterSleep(long afterMs, long sleptMs, double odo, double soc, double kwh) {
        return new EnergyJournal.Sample(T0 + afterMs, 1_000 + afterMs, 1_000 + afterMs - sleptMs, odo, soc, kwh,
                soc * 4, 12.9, false, null);
    }

    private static JSONArray list(EnergyJournal journal, String name) throws Exception {
        return new JSONObject(journal.snapshotJson()).getJSONArray(name);
    }

    @Test
    public void nightOfSleepGivesOneParkingRecord() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 77_548.0, 41, 26.6, false));
        journal.observe(afterSleep(14 * HOUR, 14 * HOUR - MIN, 77_548.0, 40, 26.1));
        JSONObject record = list(journal, "parking").getJSONObject(0);
        assertEquals(1, list(journal, "parking").length());
        assertEquals(840, record.getInt("minutes"));
        assertEquals(0.5, record.getDouble("lostKwh"), 0.001);
        assertEquals(1.0, record.getDouble("lostSoc"), 0.001);
        assertEquals(36, record.getInt("avgWatts"));
        assertEquals(1.7, record.getDouble("socPerDay"), 0.001);
        assertEquals(13.6, record.getDouble("startV"), 0.001);
        assertEquals(12.9, record.getDouble("endV"), 0.001);
    }

    @Test
    public void headUnitSwitchedOffCountsAsStanding() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(5 * HOUR, 100.0, 60, 39.0, false));
        // The clock since boot starts again, so it is smaller than before.
        journal.observe(new EnergyJournal.Sample(T0 + 8 * HOUR, 40_000, 40_000, 100.0, 60, 38.9,
                240, 12.8, false, null));
        assertEquals(180, list(journal, "parking").getJSONObject(0).getInt("minutes"));
    }

    @Test
    public void anotherAppOnScreenIsNotStanding() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 100.0, 60, 39.0, false));
        journal.observe(awake(3 * HOUR, 100.0, 57, 37.0, false));
        assertEquals(0, list(journal, "parking").length());
    }

    @Test
    public void driveWhileLauncherWasHiddenIsNotStanding() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 100.0, 60, 39.0, false));
        journal.observe(afterSleep(10 * HOUR, 9 * HOUR, 112.4, 55, 35.8));
        assertEquals(0, list(journal, "parking").length());
    }

    @Test
    public void shortStopIsIgnored() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 100.0, 60, 39.0, false));
        journal.observe(afterSleep(15 * MIN, 14 * MIN, 100.0, 60, 39.0));
        assertEquals(0, list(journal, "parking").length());
    }

    @Test
    public void chargeSeenOnlyBeforeAndAfterIsRecordedWithoutPower() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 100.0, 30, 19.5, false));
        journal.observe(afterSleep(9 * HOUR, 9 * HOUR - MIN, 100.0, 90, 58.4));
        assertEquals("a charge is not standing loss", 0, list(journal, "parking").length());
        assertTrue(new JSONObject(journal.snapshotJson()).has("activeCharge"));
        journal.observe(awake(9 * HOUR + MIN, 100.0, 90, 58.4, false));
        JSONObject record = list(journal, "charges").getJSONObject(0);
        assertEquals(38.9, record.getDouble("kwh"), 0.001);
        assertEquals(60.0, record.getDouble("socGain"), 0.001);
        assertFalse(record.getBoolean("watched"));
        assertFalse(record.has("avgKw"));
        assertFalse(new JSONObject(journal.snapshotJson()).has("activeCharge"));
    }

    @Test
    public void watchedChargeGetsAveragePowerAndType() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 100.0, 40, 26.0, false));
        for (int minute = 10; minute <= 60; minute += 10) {
            journal.observe(awake(minute * MIN, 100.0, 40 + minute / 5.0, 26.0 + minute * 0.11, true));
        }
        journal.observe(awake(61 * MIN, 100.0, 52, 32.6, false));
        JSONObject record = list(journal, "charges").getJSONObject(0);
        assertEquals(60, record.getInt("minutes"));
        assertEquals(6.6, record.getDouble("kwh"), 0.001);
        assertEquals(6.6, record.getDouble("avgKw"), 0.001);
        assertEquals("AC", record.getString("type"));
        assertTrue(record.getBoolean("watched"));
    }

    @Test
    public void pluggedInWithoutGainIsNotASession() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(awake(0, 100.0, 100, 64.9, false));
        journal.observe(awake(5 * MIN, 100.0, 100, 64.9, true));
        journal.observe(awake(6 * MIN, 100.0, 100, 64.9, false));
        assertEquals(0, list(journal, "charges").length());
    }

    @Test
    public void stateSurvivesRestartOfTheApp() throws Exception {
        EnergyJournal before = new EnergyJournal((String) null);
        before.observe(awake(0, 77_548.0, 41, 26.6, false));
        EnergyJournal after = new EnergyJournal(before.stateJson());
        after.observe(new EnergyJournal.Sample(T0 + 12 * HOUR, 500, 500, 77_548.0, 41, 26.4,
                165, 12.9, false, null));
        JSONObject record = list(after, "parking").getJSONObject(0);
        assertEquals(720, record.getInt("minutes"));
        assertEquals(0.2, record.getDouble("lostKwh"), 0.001);
    }

    @Test
    public void unsetClockIsIgnored() throws Exception {
        EnergyJournal journal = new EnergyJournal((String) null);
        journal.observe(new EnergyJournal.Sample(1_000, 1_000, 1_000, 100.0, 60, 39.0, 240, 13.6, false, null));
        assertEquals("{}", new JSONObject(journal.stateJson()).optString("last", "{}"));
    }
}
