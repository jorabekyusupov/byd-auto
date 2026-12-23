package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class DiagnosticFieldTest {
    @Test
    public void missingNamesUseSongPlusIds() {
        for (DiagnosticField field : DiagnosticField.ALL) {
            DiagnosticField.Id id = field.resolve();
            assertFalse(id.named());
            assertEquals(field.name(), 0x800, id.value() & 0xF00);
        }
    }

    @Test
    public void valuesAreScaledAndKeepTheRawReading() {
        assertEquals("3.326 V (raw 3326)", DiagnosticField.CELL_HIGH.describe(3326));
        DiagnosticField temperature = DiagnosticField.ALL.get(2);
        assertEquals("-9 °C (raw 31)", temperature.describe(31));
    }

    @Test
    public void noSignalMarkersAreNotShownAsReadings() {
        for (double marker : new double[]{-10011, 65535, 1048575}) {
            for (DiagnosticField field : DiagnosticField.ALL) {
                assertTrue(field.name(), Double.isNaN(field.convert(marker)));
            }
        }
    }

    @Test
    public void cellSpreadNeedsTwoBelievableVoltages() {
        assertEquals("3 mV", DiagnosticField.cellSpread(3.326, 3.323));
        assertNull(DiagnosticField.cellSpread(3.326, DiagnosticField.CELL_LOW.convert(65535)));
        assertNull(DiagnosticField.cellSpread(3.323, 3.326));
        assertNull(DiagnosticField.cellSpread(Double.NaN, 3.323));
    }

    @Test
    public void alarmSearchCoversKnownSpellings() {
        for (String name : BydSdkProbe.ALARM_NAMES) assertTrue(name, BydSdkProbe.ALARM_FIELD.matcher(name).find());
        assertTrue(BydSdkProbe.ALARM_FIELD.matcher("POWER_VOLTAGE_UNBALANCED_ALARM_CAN0").find());
        assertTrue(BydSdkProbe.ALARM_FIELD.matcher("INSTRUMENT_WATER_TEMP_METER_PERCENT").find());
        assertFalse(BydSdkProbe.ALARM_FIELD.matcher("AC_TEMP_OUT").find());
    }

    @Test
    public void carStatusRowsAreParsed() {
        List<BydSdkProbe.Entry> rows = BydSdkProbe.carStatusEntries(
                "Row: 6 id=7, key=car_status_issue, value=a, b\nRow: 7 id=8, key=car_status_issue_num, value=0\n\n"
                        + "package:/system/priv-app/X.apk\n");
        assertEquals("car_status_issue", rows.get(0).label());
        assertEquals("a, b", rows.get(0).value());
        assertEquals("0", rows.get(1).value());
        assertEquals("bor", rows.get(2).value());
        assertEquals(BydSdk.State.NO_DATA, BydSdkProbe.carStatusEntries("").get(0).state());
    }

    @Test
    public void systemStateRowsAreParsed() {
        List<BydSdkProbe.Entry> rows = BydSdkProbe.systemStateEntries(
                "sys.acc_status=ON\nsys.byd.cdr_recording=\n/system/framework/bmmcamera.jar=bor\nnoise");
        assertEquals(3, rows.size());
        assertEquals("sys.acc_status", rows.get(0).label());
        assertEquals("ON", rows.get(0).value());
        assertEquals("bo‘sh", rows.get(1).value());
        assertEquals(BydSdk.State.NO_DATA, BydSdkProbe.systemStateEntries("").get(0).state());
    }

    @Test
    public void reportCopyCommandQuotesDiskNames() {
        assertEquals("'/storage/A B'\\''s/x.txt'", ReportSaver.quote("/storage/A B's/x.txt"));
        String command = ReportSaver.copyCommand(new java.io.File("/a/from.txt"), new java.io.File("/storage/1A2B-3C4D/to.txt"));
        assertEquals("cp '/a/from.txt' '/storage/1A2B-3C4D/to.txt' && [ -s '/storage/1A2B-3C4D/to.txt' ] && sync && echo SAVED_OK",
                command);
        assertEquals("/storage/1A2B-3C4D", ReportSaver.volumeRoot(
                new java.io.File("/storage/1A2B-3C4D/Android/data/uz.bydauto.launcher/files")).getPath());
        assertEquals(null, ReportSaver.volumeRoot(new java.io.File("/data/user/0/x")));
        assertEquals("byd-launcher-hisobot-", ReportSaver.fileName(0).substring(0, 21));
    }

    @Test
    public void launcherStateLeavesOutPositionAndCoverArt() {
        String text = DeviceDiagnostics.launcherState("0.4.7 (21)", "BYD · Android 10", 1_800_000_000L, true, true,
                new String[][]{{"Media", "{\"title\":\"A\",\"artDataUrl\":\"data:image/png;base64,AAAA\"}"}, {"Xom", "not json"}});
        assertTrue(text.contains("Versiya · 0.4.7 (21)"));
        assertTrue(text.contains("Bo‘sh joy · 1800 MB"));
        assertTrue(text.contains("GPS · joylashuv aniqlangan"));
        assertTrue(text.contains("\"title\": \"A\""));
        assertTrue(!text.contains("artDataUrl") && !text.contains("base64"));
        assertTrue(text.contains("[Xom]\nnot json"));
    }
}
