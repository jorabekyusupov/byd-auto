package uz.bydauto.launcher;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;

final class LoopbackAdb {
    private static final String TAG = "LauncherAdb";
    private static final String KEY_ALIAS = "byd-launcher-local-adb";
    private static final int PORT = 5555;
    private static final int LEGACY_VERSION = 0x01000000;
    private static final int MAX_PAYLOAD = 4096;
    private static final int MAX_OUTPUT = 8192;
    private static final int CNXN = 0x4e584e43;
    private static final int AUTH = 0x48545541;
    private static final int OPEN = 0x4e45504f;
    private static final int OKAY = 0x59414b4f;
    private static final int WRTE = 0x45545257;
    private static final int CLSE = 0x45534c43;
    private static final int TOKEN = 1;
    private static final int SIGNATURE = 2;
    private static final int PUBLIC_KEY = 3;
    private static final int STREAM = 1;
    // ADB sends the SHA-1 digest, so encode its PKCS#1 DigestInfo before raw RSA signing.
    private static final byte[] SHA1_DIGEST_INFO = {
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
    };
    private static final byte[] EMPTY = new byte[0];
    private static final byte[] DIAGNOSTIC = nulTerminated("shell:id -u; getprop ro.product.device; "
            + "getprop apps.setting.product.outswver; service check autoservice");

    enum Status { CONNECTED, OFFLINE, APPROVAL_REQUIRED, FAILED }

    /**
     * {@code keyChecked} is false when adbd accepted the connection without asking for a
     * key: then every app on the device can open a UID 2000 shell on port 5555.
     */
    record Result(Status status, String details, boolean keyChecked) {
        Result(Status status) { this(status, "", true); }
    }

    private record Packet(int command, int arg0, int arg1, byte[] payload) {
        boolean isToken() { return command == AUTH && arg0 == TOKEN && arg1 == 0 && payload.length == 20; }
    }

    private static final class AdbStatusException extends Exception {
        final Status status;
        AdbStatusException(Status status) { this.status = status; }
    }

    static Result inspect() {
        return run(DIAGNOSTIC);
    }

    /**
     * Run one shell command through the already-approved loopback ADB service and
     * return its stdout. ADB's OPEN payload is a service name, not a raw command, so
     * the {@code shell:} prefix is mandatory. The daemon launch uses this; normal
     * diagnostics keep using {@link #inspect()}.
     */
    static Result exec(String command) {
        String service = command.startsWith("shell:") ? command : "shell:" + command;
        return run(nulTerminated(service));
    }

    private static Result run(byte[] command) {
        try (Socket socket = new Socket(Proxy.NO_PROXY)) {
            try {
                socket.connect(new InetSocketAddress("127.0.0.1", PORT), 1500);
            } catch (IOException e) {
                Log.d(TAG, "Loopback connection unavailable", e);
                return new Result(Status.OFFLINE);
            }
            socket.setSoTimeout(3000);
            DataInputStream reader = new DataInputStream(socket.getInputStream());
            DataOutputStream writer = new DataOutputStream(socket.getOutputStream());
            try {
                boolean keyChecked = handshake(reader, writer, socket);
                return new Result(Status.CONNECTED, readStream(reader, writer, command), keyChecked);
            } catch (AdbStatusException status) {
                return new Result(status.status);
            }
        } catch (IOException | GeneralSecurityException e) {
            Log.w(TAG, "ADB command failed", e);
            return new Result(Status.FAILED);
        }
    }

    /** Returns whether adbd asked for (and accepted) the launcher key. */
    private static boolean handshake(DataInputStream reader, DataOutputStream writer, Socket socket)
            throws IOException, GeneralSecurityException, AdbStatusException {
        send(writer, CNXN, LEGACY_VERSION, MAX_PAYLOAD, nulTerminated("host::"));
        Packet reply = receive(reader);
        if (reply.command == CNXN) return false;
        if (!reply.isToken()) throw new AdbStatusException(Status.FAILED);

        KeyStore.PrivateKeyEntry identity = identity();
        Signature signer = Signature.getInstance("NONEwithRSA");
        signer.initSign(identity.getPrivateKey());
        signer.update(SHA1_DIGEST_INFO);
        signer.update(reply.payload);
        send(writer, AUTH, SIGNATURE, 0, signer.sign());
        reply = receive(reader);
        if (reply.isToken()) {
            RSAPublicKey key = (RSAPublicKey) identity.getCertificate().getPublicKey();
            send(writer, AUTH, PUBLIC_KEY, 0, adbPublicKey(key));
            socket.setSoTimeout(25_000);
            try {
                reply = receive(reader);
            } catch (SocketTimeoutException | EOFException | SocketException e) {
                throw new AdbStatusException(Status.APPROVAL_REQUIRED);
            }
            if (reply.isToken()) throw new AdbStatusException(Status.APPROVAL_REQUIRED);
            socket.setSoTimeout(3000);
        }
        if (reply.command != CNXN) throw new AdbStatusException(Status.FAILED);
        return true;
    }

    private static String readStream(DataInputStream reader, DataOutputStream writer, byte[] command)
            throws IOException {
        send(writer, OPEN, STREAM, 0, command);
        Packet reply = receive(reader);
        if (reply.command != OKAY || reply.arg0 == 0 || reply.arg1 != STREAM) {
            throw new IOException("ADB stream was not opened");
        }
        int remote = reply.arg0;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        // Bound frames even if a peer sends zero-length writes.
        for (int frame = 0; frame < 20; frame++) {
            reply = receive(reader);
            if (reply.arg0 != remote || reply.arg1 != STREAM) break;
            if (reply.command == CLSE) {
                send(writer, CLSE, STREAM, remote, EMPTY);
                return output.toString(StandardCharsets.UTF_8.name());
            }
            if (reply.command != WRTE || output.size() + reply.payload.length > MAX_OUTPUT) break;
            output.write(reply.payload);
            send(writer, OKAY, STREAM, remote, EMPTY);
        }
        throw new IOException("Invalid ADB stream response");
    }

    private static KeyStore.PrivateKeyEntry identity() throws IOException, GeneralSecurityException {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias(KEY_ALIAS)) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_NONE)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .build());
            generator.generateKeyPair();
        }
        return (KeyStore.PrivateKeyEntry) store.getEntry(KEY_ALIAS, null);
    }

    private static byte[] adbPublicKey(RSAPublicKey key) {
        BigInteger modulus = key.getModulus();
        BigInteger word = BigInteger.ONE.shiftLeft(32);
        int n0Inverse = modulus.modInverse(word).negate().intValue();
        BigInteger rr = BigInteger.ONE.shiftLeft(4096).mod(modulus);
        ByteBuffer buffer = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(64).putInt(n0Inverse);
        writeRsaWords(buffer, modulus);
        writeRsaWords(buffer, rr);
        buffer.putInt(key.getPublicExponent().intValue());
        return nulTerminated(Base64.encodeToString(buffer.array(), Base64.NO_WRAP) + " byd-launcher@localhost");
    }

    private static void writeRsaWords(ByteBuffer buffer, BigInteger value) {
        for (int i = 0; i < 64; i++) buffer.putInt(value.shiftRight(i * 32).intValue());
    }

    private static Packet receive(DataInputStream reader) throws IOException {
        byte[] bytes = new byte[24];
        reader.readFully(bytes);
        ByteBuffer header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int command = header.getInt();
        int arg0 = header.getInt();
        int arg1 = header.getInt();
        int length = header.getInt();
        int checksum = header.getInt();
        if (header.getInt() != ~command || length < 0 || length > MAX_PAYLOAD) throw new IOException("Invalid ADB header");
        byte[] payload = new byte[length];
        reader.readFully(payload);
        // Newer daemons can omit the checksum before version negotiation.
        if (checksum != checksum(payload) && !(checksum == 0 && (command == AUTH || command == CNXN))) {
            throw new IOException("Invalid ADB checksum");
        }
        return new Packet(command, arg0, arg1, payload);
    }

    private static void send(DataOutputStream writer, int command, int arg0, int arg1, byte[] payload) throws IOException {
        byte[] header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(command).putInt(arg0).putInt(arg1).putInt(payload.length)
                .putInt(checksum(payload)).putInt(~command).array();
        writer.write(header);
        writer.write(payload);
        writer.flush();
    }

    private static int checksum(byte[] payload) {
        int checksum = 0;
        for (byte value : payload) checksum += value & 0xff;
        return checksum;
    }

    private static byte[] nulTerminated(String value) {
        return (value + '\0').getBytes(StandardCharsets.US_ASCII);
    }
}
