package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MediaBridgeRankTest {
    private static final String DIAUTO = AppCatalog.DIAUTO;
    private static final String YANDEX = MediaBridge.YANDEX_MUSIC_PACKAGE;
    private static final String BYD = "com.byd.mediacenter";
    private static final int IGNORE = MediaBridge.RANK_IGNORE;

    private static int rank(String pkg, boolean playing, String title, String artist) {
        return MediaBridge.rankSession(pkg, playing, title, artist);
    }

    @Test
    public void playingDiAutoBeatsPlayingYandex() {
        assertTrue(rank(DIAUTO, true, "Song", "Artist") < rank(YANDEX, true, "Local", "Artist"));
    }

    @Test
    public void playingDiAutoWinsEvenWithPlaceholderTitle() {
        assertTrue(rank(DIAUTO, true, "Android Auto", "Connected") < rank(YANDEX, true, "Local", "A"));
    }

    @Test
    public void pausedDiAutoWithTrackBeatsIdleYandex() {
        assertTrue(rank(DIAUTO, false, "Song", "Artist") < rank(YANDEX, false, "Local", "A"));
    }

    @Test
    public void playingYandexBeatsPausedDiAuto() {
        assertTrue(rank(YANDEX, true, "Local", "A") < rank(DIAUTO, false, "Song", "Artist"));
    }

    @Test
    public void idleDiAutoPlaceholderIsIgnored() {
        assertEquals(IGNORE, rank(DIAUTO, false, "Android Auto", "Connected"));
        assertEquals(IGNORE, rank(DIAUTO, false, null, null));
    }

    @Test
    public void emptyIdleSystemSessionIsIgnored() {
        assertEquals(IGNORE, rank(BYD, false, null, null));
        assertEquals(IGNORE, rank(BYD, false, "", ""));
    }

    @Test
    public void otherPlayingPlayerBeatsPausedYandex() {
        assertTrue(rank(BYD, true, null, null) < rank(YANDEX, false, null, null));
    }
}
