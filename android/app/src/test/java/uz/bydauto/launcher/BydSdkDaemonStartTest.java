package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BydSdkDaemonStartTest {
    @Test
    public void retryBacksOffFromThreeSecondsToThirty() {
        assertEquals(3_000L, BydSdk.ShellTransport.retryDelayMs(1));
        assertEquals(6_000L, BydSdk.ShellTransport.retryDelayMs(2));
        assertEquals(12_000L, BydSdk.ShellTransport.retryDelayMs(3));
        assertEquals(24_000L, BydSdk.ShellTransport.retryDelayMs(4));
        assertEquals(30_000L, BydSdk.ShellTransport.retryDelayMs(5));
        assertEquals(30_000L, BydSdk.ShellTransport.retryDelayMs(50));
    }

    @Test
    public void killPreambleAlwaysSucceedsSoTheCopyStillRuns() {
        // The copy command is chained after "; ", so the preamble must not abort the shell.
        assertTrue(BydSdk.ShellTransport.KILL_OLD_DAEMONS.endsWith("; true"));
        assertTrue(BydSdk.ShellTransport.KILL_OLD_DAEMONS.contains("byd_sdk_daemon$"));
    }
}
