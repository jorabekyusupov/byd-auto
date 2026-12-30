package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MediaBridgeRankTest {
    private static final String DIAUTO = AppCatalog.DIAUTO;
    private static final String PLAYER = "ru.yandex.music";
    private static final String BYD = "com.byd.mediacenter";
    private static final int IGNORE = MediaBridge.RANK_IGNORE;

    private static int rank(String pkg, boolean playing, String title, String artist) {
        return MediaBridge.rankSession(pkg, playing, title, artist);
    }

    @Test
    public void playingDiAutoBeatsAnotherPlayingPlayer() {
        assertTrue(rank(DIAUTO, true, "Song", "Artist") < rank(PLAYER, true, "Local", "Artist"));
    }

    @Test
    public void playingDiAutoWinsEvenWithPlaceholderTitle() {
        assertTrue(rank(DIAUTO, true, "Android Auto", "Connected") < rank(PLAYER, true, "Local", "A"));
    }

    @Test
    public void pausedDiAutoWithTrackBeatsAnotherPausedPlayer() {
        assertTrue(rank(DIAUTO, false, "Song", "Artist") < rank(PLAYER, false, "Local", "A"));
    }

    @Test
    public void playingPlayerBeatsPausedDiAuto() {
        assertTrue(rank(PLAYER, true, "Local", "A") < rank(DIAUTO, false, "Song", "Artist"));
    }

    @Test
    public void stoppedDiAutoPlaceholderComesLastButIsKept() {
        int idle = rank(DIAUTO, false, "Android Auto", "Connected");
        assertTrue(idle < IGNORE);
        assertTrue(rank(PLAYER, false, "Local", "A") < idle);
        assertEquals(idle, rank(DIAUTO, false, null, null));
    }

    @Test
    public void emptyIdleSessionIsIgnored() {
        assertEquals(IGNORE, rank(BYD, false, null, null));
        assertEquals(IGNORE, rank(BYD, false, "", ""));
        assertEquals(IGNORE, rank(PLAYER, false, null, null));
    }

    @Test
    public void playingRadioWithoutTrackBeatsPausedPlayer() {
        assertTrue(rank(BYD, true, null, null) < rank(PLAYER, false, "Local", "A"));
    }
}
