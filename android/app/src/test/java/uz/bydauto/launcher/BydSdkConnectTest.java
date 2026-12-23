package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ContextWrapper;

import org.junit.Test;

/** A diagnostic run waits for the daemon instead of reading through the back-off. */
public class BydSdkConnectTest {
    private static final class FakeShell implements BydSdk.ShellClient {
        int failuresLeft;
        int attempts;

        @Override public String status() { return "fake"; }
        @Override public BydSdk.Reply probe(String className, String permission) {
            return new BydSdk.Reply(BydSdk.State.OK);
        }
        @Override public BydSdk.Reply call(String className, String method, Class<?>[] types,
                                          Object[] arguments, boolean write) {
            return new BydSdk.Reply(BydSdk.State.OK);
        }
        @Override public void invalidate(String className) {}
        @Override public boolean connect() {
            attempts++;
            return failuresLeft-- <= 0;
        }
    }

    private static BydSdk sdk(FakeShell shell) {
        return new BydSdk(new ContextWrapper(null), false, shell);
    }

    @Test
    public void connectedDaemonIsAskedOnce() {
        FakeShell shell = new FakeShell();
        assertTrue(sdk(shell).connectShell(2));
        assertEquals(1, shell.attempts);
    }

    @Test
    public void failedStartIsTriedAgain() {
        FakeShell shell = new FakeShell();
        shell.failuresLeft = 1;
        assertTrue(sdk(shell).connectShell(2));
        assertEquals(2, shell.attempts);
    }

    @Test
    public void givesUpAfterTheAllowedAttempts() {
        FakeShell shell = new FakeShell();
        shell.failuresLeft = 5;
        assertFalse(sdk(shell).connectShell(1));
        assertEquals(1, shell.attempts);
    }

    @Test
    public void noDaemonMeansNotConnected() {
        assertFalse(new BydSdk(new ContextWrapper(null), false, null).connectShell(2));
    }
}
