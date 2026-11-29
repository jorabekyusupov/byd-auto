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
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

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
    private static final long HAL_CALL_TIMEOUT_MS = 4_000L;

    private static final BoundedLane HAL_LANE = new BoundedLane("BydSdkHalCall");
    private static volatile Looper daemonLooper;
    private static volatile boolean running = true;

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
        prepareDaemonLooper();
        Context context = createAppContext(packageName);
        if (context == null) {
            System.err.println(TAG + ": could not create app context");
            return;
        }
        System.out.println(TAG + ": context=" + context.getPackageName()
                + ", uid=" + android.os.Process.myUid());

        BydSdk sdk = BydSdk.daemon(context);
        running = true;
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
        // server owns the blocking request loop. Recover if an OEM callback throws.
        while (running) {
            try {
                Looper.loop();
                break;
            } catch (Throwable failure) {
                System.err.println(TAG + ": looper error (recovered): " + failure);
            }
        }
    }

    private static void prepareDaemonLooper() {
        if (Looper.myLooper() == null) {
            if (Looper.getMainLooper() == null) {
                Looper.prepareMainLooper();
            } else {
                Looper.prepare();
            }
        }
        daemonLooper = Looper.myLooper();
    }

    private static void runServer(int port, String token, BydSdk sdk) {
        try (ServerSocket server = new ServerSocket(port, 4,
                InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(IDLE_ACCEPT_TIMEOUT_MS);
            System.out.println(TAG + ": listening on 127.0.0.1:" + port);
            while (running) {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(CLIENT_READ_TIMEOUT_MS);
                    if (handle(client, sdk, token)) {
                        quitMainLooper();
                        return;
                    }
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
        running = false;
        Looper looper = daemonLooper != null ? daemonLooper : Looper.getMainLooper();
        if (looper != null && looper != Looper.getMainLooper()) {
            try {
                looper.quitSafely();
                return;
            } catch (IllegalStateException ignored) {
                // Fall through to clean process exit.
            }
        }
        // Main looper sets mQuitAllowed=false on Android; exit cleanly instead of throwing.
        System.exit(0);
    }

    /** Returns true if the client requested daemon shutdown. */
    private static boolean handle(Socket client, BydSdk sdk, String token) throws IOException {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8), true);

        String line;
        while ((line = reader.readLine()) != null) {
            JSONObject response = new JSONObject();
            boolean shutdownRequested = false;
            try {
                JSONObject request = new JSONObject(line);
                if (!token.equals(request.optString("token", ""))) {
                    response.put("error", "auth");
                    writer.println(response);
                    return false;
                }
                switch (request.optString("op", "")) {
                    case "hello":
                        response.put("ok", true);
                        break;
                    case "probe": {
                        String deviceName = request.optString("device", "");
                        String permission = request.isNull("permission")
                                ? null : request.optString("permission", null);
                        BydSdk.Device device = HAL_LANE.call(
                                () -> sdk.device(deviceName, permission), HAL_CALL_TIMEOUT_MS);
                        response.put("state", device.state().name());
                        break;
                    }
                    case "call": {
                        String deviceName = request.optString("device", "");
                        String methodName = request.optString("method", "");
                        Class<?>[] types = BydSdkWire.decodeTypes(
                                request.optJSONArray("types"));
                        Object[] arguments = BydSdkWire.decodeArguments(
                                request.optJSONArray("args"), types);
                        BydSdk.Reply reply = HAL_LANE.call(() -> {
                            BydSdk.Device device = sdk.device(deviceName, null);
                            if (!device.isAvailable()) return new BydSdk.Reply(device.state());
                            BydSdk.Reply result = device.call(methodName, types, arguments);
                            if (result.deadBinder()) sdk.invalidate(deviceName);
                            return result;
                        }, HAL_CALL_TIMEOUT_MS);
                        response = BydSdkWire.encodeReply(reply);
                        break;
                    }
                    case "reset":
                        sdk.invalidate(request.optString("device", ""));
                        response.put("ok", true);
                        break;
                    case "shutdown":
                        response.put("ok", true);
                        shutdownRequested = true;
                        break;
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
            if (shutdownRequested) return true;
            if (writer.checkError()) return false;
        }
        return false;
    }

    /**
     * Single-thread bounded execution lane for HAL Binder calls. If a Binder call hangs,
     * the server returns a timeout error instead of freezing, and subsequent calls fail
     * fast until the wedged Binder thread unwinds (at most one thread is ever stranded).
     */
    static final class BoundedLane {
        private final ThreadPoolExecutor executor;
        private final AtomicBoolean stalled = new AtomicBoolean();

        BoundedLane(String threadName) {
            this.executor = new ThreadPoolExecutor(
                    1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(1),
                    runnable -> {
                        Thread worker = new Thread(runnable, threadName);
                        worker.setDaemon(true);
                        return worker;
                    },
                    new ThreadPoolExecutor.AbortPolicy());
        }

        <T> T call(Callable<T> action, long timeoutMs) throws Exception {
            if (stalled.get()) {
                if (executor.getActiveCount() != 0) {
                    throw new TimeoutException("hal call lane stalled");
                }
                stalled.set(false);
            }
            final Future<T> future;
            try {
                future = executor.submit(action);
            } catch (RejectedExecutionException busy) {
                throw new TimeoutException("hal call lane busy");
            }
            try {
                T result = future.get(timeoutMs, TimeUnit.MILLISECONDS);
                stalled.set(false);
                return result;
            } catch (TimeoutException timeout) {
                future.cancel(true);
                if (future instanceof Runnable runnable) executor.remove(runnable);
                stalled.set(true);
                throw timeout;
            } catch (ExecutionException failed) {
                stalled.set(false);
                Throwable cause = failed.getCause();
                if (cause instanceof Exception exception) throw exception;
                if (cause instanceof Error error) throw error;
                throw new RuntimeException(cause);
            } catch (InterruptedException interrupted) {
                future.cancel(true);
                if (future instanceof Runnable runnable) executor.remove(runnable);
                Thread.currentThread().interrupt();
                throw interrupted;
            }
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
        Context systemContext = null;
        try {
            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
            Object activityThread = resolveActivityThread(activityThreadClass);
            if (activityThread != null) {
                try {
                    Method getSystemContext = activityThreadClass.getMethod("getSystemContext");
                    systemContext = (Context) getSystemContext.invoke(activityThread);
                } catch (Exception failure) {
                    System.err.println(TAG + ": getSystemContext failed: " + failure);
                }
            } else {
                System.err.println(TAG + ": ActivityThread unavailable");
            }
            if (systemContext == null) {
                systemContext = createFallbackSystemContext(activityThreadClass, activityThread);
            }
            if (systemContext == null) {
                System.err.println(TAG + ": system context unavailable");
                return null;
            }
            try {
                Context packageContext = systemContext.createPackageContext(packageName,
                        Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
                if (packageContext != null) return packageContext;
            } catch (Exception failure) {
                System.err.println(TAG + ": createPackageContext failed, using systemContext: " + failure);
            }
            return systemContext;
        } catch (Exception failure) {
            System.err.println(TAG + ": createAppContext failed: " + failure);
            return systemContext;
        }
    }

    private static Context createFallbackSystemContext(Class<?> activityThreadClass,
                                                       Object activityThread) {
        try {
            Class<?> contextImpl = Class.forName("android.app.ContextImpl");
            Method createSystemContext = contextImpl.getDeclaredMethod(
                    "createSystemContext", activityThreadClass);
            createSystemContext.setAccessible(true);
            Object created = createSystemContext.invoke(null, activityThread);
            if (created instanceof Context context) return context;
            if (activityThread != null) {
                created = createSystemContext.invoke(null, (Object) null);
                if (created instanceof Context context) return context;
            }
        } catch (Exception failure) {
            System.err.println(TAG + ": ContextImpl.createSystemContext failed: " + failure);
        }
        return null;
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
