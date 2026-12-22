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
}
