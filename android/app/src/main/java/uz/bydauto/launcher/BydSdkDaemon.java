package uz.bydauto.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * Standalone BYD SDK daemon, launched by {@link BydSdk}'s shell transport through the
 * on-device ADB bridge:
 *
 * <pre>
 * CLASSPATH=&lt;base.apk&gt; app_process /system/bin --nice-name=byd_sdk_daemon \
 *     uz.bydauto.launcher.BydSdkDaemon &lt;port&gt; &lt;token&gt; &lt;package&gt;
 * </pre>
 *
 * <p>It runs as {@code UID 2000} (shell) and therefore resolves the OEM SDK from the
 * same identity Panoptes uses for its background collector. The app talks to it over
 * loopback, and every request must carry the random token generated for this app
 * process. The daemon exposes only device probes and method calls; it is not a generic
 * shell.
 */
@SuppressLint("PrivateApi")
public final class BydSdkDaemon {
    private static final String TAG = "BydSdkDaemon";
    private static final int IDLE_ACCEPT_TIMEOUT_MS = 120_000;
    private static final int CLIENT_READ_TIMEOUT_MS = 600_000;

    private BydSdkDaemon() {}

    public static void main(String[] args) {
        if (args.length < 3) {
            System.err.println(TAG + ": usage: <port> <token> <package>");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(args[0]);
        } catch (NumberFormatException invalid) {
            System.err.println(TAG + ": invalid port " + args[0]);
            return;
        }
        String token = args[1];
        String packageName = args[2];

        bypassHiddenApi();
        if (Looper.myLooper() == null) Looper.prepare();
        Context context = createAppContext(packageName);
        if (context == null) {
            System.err.println(TAG + ": could not create app context");
            return;
        }
        System.out.println(TAG + ": context=" + context.getPackageName()
                + ", uid=" + android.os.Process.myUid());

        BydSdk sdk = BydSdk.daemon(context);
        Thread server = new Thread(() -> {
            try {
                runServer(port, token, sdk);
            } catch (Throwable failure) {
                System.err.println(TAG + ": server crashed: " + failure);
                quitMainLooper();
            }
        }, "BydSdkServer");
        server.setDaemon(true);
        server.start();

        // Keep the main thread dispatching BYD callback messages while the socket
        // server owns the blocking request loop.
        Looper.loop();
    }

    private static void runServer(int port, String token, BydSdk sdk) {
        try (ServerSocket server = new ServerSocket(port, 4,
                InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(IDLE_ACCEPT_TIMEOUT_MS);
            System.out.println(TAG + ": listening on 127.0.0.1:" + port);
            while (true) {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(CLIENT_READ_TIMEOUT_MS);
                    handle(client, sdk, token);
                } catch (SocketTimeoutException idle) {
                    System.out.println(TAG + ": idle timeout");
                    quitMainLooper();
                    return;
                } catch (IOException failure) {
                    System.err.println(TAG + ": accept failed: " + failure);
                    quitMainLooper();
                    return;
                }
            }
        } catch (IOException failure) {
            System.err.println(TAG + ": server failed on port " + port + ": " + failure);
            quitMainLooper();
        }
    }

    private static void quitMainLooper() {
        Looper main = Looper.getMainLooper();
        if (main != null) main.quitSafely();
    }

    private static void handle(Socket client, BydSdk sdk, String token) throws IOException {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8), true);

        String line;
        while ((line = reader.readLine()) != null) {
            JSONObject response = new JSONObject();
            try {
                JSONObject request = new JSONObject(line);
                if (!token.equals(request.optString("token", ""))) {
                    response.put("error", "auth");
                    writer.println(response);
                    return;
                }
                switch (request.optString("op", "")) {
                    case "hello":
                        response.put("ok", true);
                        break;
                    case "probe": {
                        String permission = request.isNull("permission")
                                ? null : request.optString("permission", null);
                        BydSdk.Device device = sdk.device(
                                request.optString("device", ""), permission);
                        response.put("state", device.state().name());
                        break;
                    }
                    case "call": {
                        BydSdk.Device device = sdk.device(
                                request.optString("device", ""), null);
                        if (!device.isAvailable()) {
                            response.put("state", device.state().name());
                            break;
                        }
                        Class<?>[] types = BydSdkWire.decodeTypes(
                                request.optJSONArray("types"));
                        Object[] arguments = BydSdkWire.decodeArguments(
                                request.optJSONArray("args"), types);
                        BydSdk.Reply reply = device.call(
                                request.optString("method", ""), types, arguments);
                        response = BydSdkWire.encodeReply(reply);
                        break;
                    }
                    case "reset":
                        sdk.invalidate(request.optString("device", ""));
                        response.put("ok", true);
                        break;
                    case "shutdown":
                        response.put("ok", true);
                        writer.println(response);
                        return;
                    default:
                        response.put("error", "unknown op");
                        break;
                }
            } catch (Throwable failure) {
                response = new JSONObject();
                try {
                    response.put("state", BydSdk.State.ERROR.name());
                    response.put("error", String.valueOf(failure));
                } catch (JSONException ignored) {
                    // The response is already as useful as it can be.
                }
            }
            writer.println(response);
            if (writer.checkError()) return;
        }
    }

    /**
     * Panoptes-style hidden-API exemption. The daemon needs ActivityThread and
     * getSystemContext, which may be on the hidden-API blocklist on some firmware.
     */
    private static void bypassHiddenApi() {
        try {
            Method forName = Class.class.getDeclaredMethod("forName", String.class);
            Method getDeclaredMethod = Class.class.getDeclaredMethod(
                    "getDeclaredMethod", String.class, Class[].class);
            Class<?> vmRuntime = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            Method getRuntime = (Method) getDeclaredMethod.invoke(
                    vmRuntime, "getRuntime", (Object) new Class<?>[0]);
            Method setHiddenApiExemptions = (Method) getDeclaredMethod.invoke(
                    vmRuntime, "setHiddenApiExemptions",
                    (Object) new Class<?>[]{String[].class});
            Object runtime = getRuntime.invoke(null);
            setHiddenApiExemptions.invoke(runtime, (Object) new String[]{"L"});
        } catch (Throwable ignored) {
            // The daemon still works on firmware where ActivityThread is accessible.
        }
    }

    private static Context createAppContext(String packageName) {
        try {
            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
            Object activityThread = resolveActivityThread(activityThreadClass);
            if (activityThread == null) {
                System.err.println(TAG + ": ActivityThread unavailable");
                return null;
            }
            Method getSystemContext = activityThreadClass.getMethod("getSystemContext");
            Context systemContext = (Context) getSystemContext.invoke(activityThread);
            if (systemContext == null) {
                System.err.println(TAG + ": system context unavailable");
                return null;
            }
            return systemContext.createPackageContext(packageName,
                    Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
        } catch (Exception failure) {
            System.err.println(TAG + ": createAppContext failed: " + failure);
            return null;
        }
    }

    private static Object resolveActivityThread(Class<?> activityThreadClass) {
        try {
            Method current = activityThreadClass.getMethod("currentActivityThread");
            Object currentThread = current.invoke(null);
            if (currentThread != null) return currentThread;
        } catch (Exception ignored) {
            // Fall through to systemMain.
        }

        final Object[] result = new Object[1];
        try {
            Thread systemMain = new Thread(() -> {
                try {
                    Method method = activityThreadClass.getMethod("systemMain");
                    result[0] = method.invoke(null);
                } catch (Exception ignored) {
                    // The manual constructor below is the last resort.
                }
            }, "BydSdkSystemMain");
            systemMain.setDaemon(true);
            systemMain.start();
            systemMain.join(10_000L);
            if (systemMain.isAlive()) {
                systemMain.interrupt();
                try {
                    Method current = activityThreadClass.getMethod("currentActivityThread");
                    Object currentThread = current.invoke(null);
                    if (currentThread != null) return currentThread;
                } catch (Exception ignored) {
                    // Continue to the manual constructor.
                }
            } else if (result[0] != null) {
                return result[0];
            }
        } catch (Exception ignored) {
            // Continue to the manual constructor.
        }

        try {
            try {
                Looper.prepareMainLooper();
            } catch (Exception ignored) {
                // Already prepared.
            }
            Constructor<?> constructor = activityThreadClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            Object activityThread = constructor.newInstance();
            try {
                Field currentField = activityThreadClass.getDeclaredField(
                        "sCurrentActivityThread");
                currentField.setAccessible(true);
                currentField.set(null, activityThread);
            } catch (Exception ignored) {
                // Some firmware names the field differently; getSystemContext may still work.
            }
            return activityThread;
        } catch (Exception failure) {
            System.err.println(TAG + ": manual ActivityThread failed: " + failure);
            return null;
        }
    }
}
