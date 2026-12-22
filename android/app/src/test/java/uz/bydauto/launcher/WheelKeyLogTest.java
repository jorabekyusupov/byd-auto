package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WheelKeyLogTest {
    @Test
    public void pressIsShownAtOnceAndCompletedOnRelease() {
        WheelKeyLog log = new WheelKeyLog();
        assertTrue(log.key(304, "304", 291, true, 0, 1_000));
        assertEquals("Kod 304 (ovoz tugmasi) · scan 291 · bosildi", log.text());
        assertFalse(log.key(304, "304", 291, true, 1, 1_050));
        assertTrue(log.key(304, "304", 291, false, 0, 1_200));
        assertEquals("Kod 304 (ovoz tugmasi) · scan 291 · 0,2 s", log.text());
    }

    @Test
    public void longPressAndNamedKeysAreMarked() {
        WheelKeyLog log = new WheelKeyLog();
        log.key(87, "KEYCODE_MEDIA_NEXT", 0, true, 0, 0);
        log.key(87, "KEYCODE_MEDIA_NEXT", 0, false, 0, 900);
        assertEquals("Kod 87 KEYCODE_MEDIA_NEXT · 0,9 s · uzoq bosish", log.text());
    }

    @Test
    public void releaseWithoutPressAndNotesAreKept() {
        WheelKeyLog log = new WheelKeyLog();
        log.key(24, "KEYCODE_VOLUME_UP", 115, false, 0, 10);
        log.note("x");
        assertEquals("Kod 24 KEYCODE_VOLUME_UP · scan 115 · qo‘yib yuborildi\nx", log.text());
    }

    @Test
    public void oldLinesScrollAwayWithoutMixingUpReleases() {
        WheelKeyLog log = new WheelKeyLog();
        log.key(1, "1", 0, true, 0, 0);
        for (int i = 0; i < 8; i++) log.note("n" + i);
        log.key(1, "1", 0, false, 0, 100);
        String[] lines = log.text().split("\n");
        assertEquals(8, lines.length);
        assertEquals("n1", lines[0]);
        assertEquals("Kod 1 · 0,1 s", lines[7]);
    }
}
