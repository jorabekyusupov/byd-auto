package uz.bydauto.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WakeServiceTest {
    @Test
    public void aLongDarkScreenMeansTheCarWasStarted() {
        assertTrue(WakeService.shouldOpen(1_000, 1_000 + WakeService.MIN_OFF_MS));
        assertTrue(WakeService.shouldOpen(0, 8 * 3_600_000L));
    }

    @Test
    public void aBriefBlankOrAnUnseenSwitchOffOpensNothing() {
        assertFalse(WakeService.shouldOpen(1_000, 20_000));
        assertFalse(WakeService.shouldOpen(-1, 5_000_000));
    }
}
