package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OverlayReadoutTest {
    private static final String TELEMETRY =
            "{\"byd\":\"ready\",\"values\":{\"socPct\":{\"value\":96.6},\"estimatedRangeKm\":{\"value\":465.2}}}";

    @Test
    public void showsSpeedGearChargeAndRange() {
        OverlayReadout readout = OverlayReadout.from("{\"speedKmh\":71.6,\"gear\":\"D\"}", TELEMETRY);
        assertEquals("72", readout.speed());
        assertEquals("D", readout.gear());
        assertEquals("97%", readout.charge());
        assertEquals("465 km", readout.range());
        assertEquals("", readout.alert());
    }

    @Test
    public void namesOpenDoors() {
        OverlayReadout readout = OverlayReadout.from(
                "{\"speedKmh\":0,\"body\":{\"openDoors\":[\"Old chap\",\"Bagaj\"]}}", TELEMETRY);
        assertEquals("Ochiq: Old chap, Bagaj", readout.alert());
    }

    @Test
    public void leavingInParkNamesWhatStaysOpen() {
        String parked = "{\"speedKmh\":0,\"gear\":\"P\",\"body\":{\"openDoors\":[\"Old chap\"],"
                + "\"windowsClosed\":false,\"sunroofOpen\":true}}";
        assertEquals("Ochiq: Old chap · oyna ochiq · lyuk ochiq", OverlayReadout.from(parked, TELEMETRY).alert());
        assertEquals("Ochiq: Old chap", OverlayReadout.from(parked.replace("\"P\"", "\"D\""), TELEMETRY).alert());
    }

    @Test
    public void closedDoorsGiveNoAlert() {
        assertEquals("", OverlayReadout.from("{\"body\":{\"openDoors\":[]}}", TELEMETRY).alert());
    }

    @Test
    public void missingValuesShowDashes() {
        OverlayReadout readout = OverlayReadout.from("{\"status\":\"loading\"}", "{\"byd\":\"loading\",\"values\":{}}");
        assertEquals("—", readout.speed());
        assertEquals("", readout.gear());
        assertEquals("—", readout.charge());
        assertEquals("—", readout.range());
    }

    @Test
    public void unreadableSnapshotsShowDashes() {
        OverlayReadout readout = OverlayReadout.from("not json", "");
        assertEquals("—", readout.speed());
        assertEquals("—", readout.charge());
    }
}
