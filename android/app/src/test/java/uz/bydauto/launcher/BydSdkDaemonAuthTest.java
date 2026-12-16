package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** The real client handshake against the real daemon connection handler. */
public class BydSdkDaemonAuthTest {
    private interface ClientSide {
        void run(BufferedReader reader, PrintWriter writer) throws Exception;
    }

    private static void session(String daemonToken, ClientSide client) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread daemon = new Thread(() -> {
                try (Socket accepted = server.accept()) {
                    BydSdkDaemon.handle(accepted, null, daemonToken);
                } catch (Exception ignored) {
                    // The test asserts on the client side.
                }
            });
            daemon.start();
            try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), server.getLocalPort())) {
                socket.setSoTimeout(5_000);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter writer = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
                client.run(reader, writer);
            }
            daemon.join(5_000);
        }
    }

    @Test
    public void matchingTokensAuthenticateAndServeRequests() throws Exception {
        session("secret", (reader, writer) -> {
            assertTrue(BydSdk.ShellTransport.authenticate("secret", reader, writer));
            writer.println(new JSONObject().put("op", "noop"));
            assertEquals("unknown op", new JSONObject(reader.readLine()).optString("error"));
        });
    }

    @Test
    public void clientRejectsDaemonWithAnotherToken() throws Exception {
        session("daemon-token", (reader, writer) ->
                assertFalse(BydSdk.ShellTransport.authenticate("client-token", reader, writer)));
    }

    @Test
    public void requestsBeforeAuthenticationAreRefused() throws Exception {
        session("secret", (reader, writer) -> {
            writer.println(new JSONObject().put("op", "call").put("device", BydClimate.AC)
                    .put("method", "setAcWindLevel"));
            assertEquals("auth", new JSONObject(reader.readLine()).optString("error"));
            assertNull(reader.readLine());
        });
    }

    @Test
    public void wrongClientProofIsRefused() throws Exception {
        session("secret", (reader, writer) -> {
            writer.println(new JSONObject().put("op", "hello").put("nonce", "n1"));
            JSONObject challenge = new JSONObject(reader.readLine());
            writer.println(new JSONObject().put("op", "auth").put("proof",
                    BydSdkWire.proof("guess", "cli", challenge.getString("nonce"), "n1")));
            assertEquals("auth", new JSONObject(reader.readLine()).optString("error"));
        });
    }

    @Test
    public void procNetTcpRowsResolveTheClientUid() {
        String row = "  12: 0100007F:A1B2 0100007F:4DFB 01 00000000:00000000 00:00000000 00000000 10123 0 1 1 0";
        assertEquals(Integer.valueOf(10123), BydSdkDaemon.ownerFromRow(row, 0xA1B2, 0x4DFB));
        assertNull(BydSdkDaemon.ownerFromRow(row, 0x4DFB, 0xA1B2));
        String v6 = "  3: 0000000000000000FFFF00000100007F:A1B2 0000000000000000FFFF00000100007F:4DFB 01 "
                + "00000000:00000000 00:00000000 00000000  2000 0 1 1 0";
        assertEquals(Integer.valueOf(2000), BydSdkDaemon.ownerFromRow(v6, 0xA1B2, 0x4DFB));
    }
}
