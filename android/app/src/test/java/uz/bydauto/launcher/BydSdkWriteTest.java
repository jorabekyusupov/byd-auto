package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;

import android.content.ContextWrapper;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.Deque;

/** A vehicle write must reach the HAL at most once, whatever the transports report. */
public class BydSdkWriteTest {
    private static final String AC = BydClimate.AC;
    private static final Class<?>[] TWO_INTS = {int.class, int.class};

    /** Scripted daemon: each call pops the next reply; counts what was sent. */
    private static final class FakeShell implements BydSdk.ShellClient {
        final Deque<BydSdk.Reply> replies = new ArrayDeque<>();
        int writes;
        int reads;
        boolean deliverNull;

        @Override public String status() { return "fake"; }
        @Override public BydSdk.Reply probe(String className, String permission) {
            return new BydSdk.Reply(BydSdk.State.OK);
        }
        @Override public BydSdk.Reply call(String className, String method, Class<?>[] types,
                                          Object[] arguments, boolean write) {
            if (deliverNull) return null;
            if (write) writes++; else reads++;
            return replies.isEmpty() ? new BydSdk.Reply(BydSdk.State.OK) : replies.removeFirst();
        }
        @Override public void invalidate(String className) {}
    }

    private static BydSdk.Device acDevice(FakeShell shell) {
        BydSdk sdk = new BydSdk(new ContextWrapper(null), false, shell);
        // The BYD classes are absent on the JVM, so the direct path is SDK_MISSING
        // (never executed) and the daemon resolves the device.
        BydSdk.Device device = sdk.device(AC, BydClimate.AC_GET);
        assertEquals(BydSdk.State.OK, device.state());
        return device;
    }

    private static BydSdk.Reply windLevel(BydSdk.Device ac, int level) {
        return ac.write("setAcWindLevel", TWO_INTS, 0, level);
    }

    @Test
    public void daemonErrorBecomesOutcomeUnknownWithoutRetry() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        shell.replies.add(new BydSdk.Reply(BydSdk.State.ERROR));
        assertEquals(BydSdk.State.OUTCOME_UNKNOWN, windLevel(ac, 2).state());
        assertEquals(1, shell.writes);
    }

    @Test
    public void outcomeUnknownIsNotRetried() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        shell.replies.add(new BydSdk.Reply(BydSdk.State.OUTCOME_UNKNOWN));
        assertEquals(BydSdk.State.OUTCOME_UNKNOWN, windLevel(ac, 2).state());
        assertEquals(1, shell.writes);
    }

    @Test
    public void stickyShellErrorIsNotReplayedOnDirectOrShell() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        shell.replies.add(new BydSdk.Reply(BydSdk.State.OK));
        assertEquals(BydSdk.State.OK, windLevel(ac, 2).state());
        shell.replies.add(new BydSdk.Reply(BydSdk.State.ERROR));
        assertEquals(BydSdk.State.OUTCOME_UNKNOWN, windLevel(ac, 3).state());
        assertEquals(2, shell.writes);
    }

    @Test
    public void notSentFromStickyShellDoesNotResendToShell() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        shell.replies.add(new BydSdk.Reply(BydSdk.State.OK));
        windLevel(ac, 2);
        shell.replies.add(new BydSdk.Reply(BydSdk.State.NOT_SENT));
        BydSdk.Reply reply = windLevel(ac, 3);
        // Direct has no device on the JVM, and the shell is not asked a second time.
        assertEquals(BydSdk.State.SDK_MISSING, reply.state());
        assertEquals(2, shell.writes);
    }

    @Test
    public void unreachableDaemonSendsNothing() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        shell.deliverNull = true;
        assertEquals(BydSdk.State.SDK_MISSING, windLevel(ac, 2).state());
        assertEquals(0, shell.writes);
    }

    @Test
    public void writeOutsidePolicyIsRefusedBeforeAnyTransport() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        assertEquals(BydSdk.State.DENIED, windLevel(ac, 9).state());
        assertEquals(BydSdk.State.DENIED,
                ac.write("setAcWindLevel", new Class<?>[]{int.class}, 2).state());
        assertEquals(0, shell.writes);
    }

    @Test
    public void readErrorMayFallBack() {
        FakeShell shell = new FakeShell();
        BydSdk.Device ac = acDevice(shell);
        shell.replies.add(new BydSdk.Reply(BydSdk.State.OK, 3.0));
        assertEquals(3, ac.call("getAcWindLevel").asInt());
        assertEquals(1, shell.reads);
    }
}
