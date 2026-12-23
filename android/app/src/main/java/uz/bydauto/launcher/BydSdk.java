package uz.bydauto.launcher;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Single entry point for every BYD SDK access in the launcher.
 *
 * <p>The OEM SDK has two permission layers:
 * <ol>
 *   <li>a Java-side check in {@code BYDAuto*Device.getInstance(Context)} and in the
 *       device getters/setters, which calls
 *       {@code context.enforceCallingOrSelfPermission("android.permission.BYDAUTO_*")};</li>
 *   <li>the real Android/Binder check in the called service.</li>
 * </ol>
 *
 * <p>The launcher is a normal, non-platform-signed app, so layer 1 fails with
 * {@link SecurityException} before the SDK even reaches Binder. This class supplies a
 * {@link ContextWrapper} that reports only {@code android.permission.BYD*} as granted;
 * every other permission is still checked against the real application context.
 *
 * <p>When the local process is still denied, the same device is resolved in a
 * {@code UID 2000} daemon launched through the on-device ADB bridge. That is the
 * Panoptes-compatible path: the daemon owns a permissive Context and the app talks to
 * it over an authenticated loopback socket. Once a method succeeds via the shell
 * transport after a local miss or denial, that method stays on the shell transport for
 * a short sticky window and falls back to direct if the daemon becomes unreachable.
 *
 * <p><b>Scope:</b> this does not change the app UID or grant OS permissions. If a
 * particular HAL re-checks the caller UID in its own process, even the shell daemon
 * can return {@link State#DENIED}; the state is reported as-is.
 */
final class BydSdk {
    private static final String TAG = "BydSdk";
    private static final Class<?>[] NO_PARAMETERS = new Class<?>[0];
    private static final long SHELL_STICKY_MS = 60_000L;
    /** Pause between daemon starts that a diagnostic run waits for. */
    static final long SHELL_RETRY_PAUSE_MS = 2_000L;
    private static final long SLOW_READ_LOG_MS = 500L;
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();
    private static final Set<String> MISSING_METHODS = ConcurrentHashMap.newKeySet();

    /**
     * Result of an SDK device/method probe. {@link #NOT_SENT} means the request never
     * reached the HAL (for example the daemon lane was busy); {@link #OUTCOME_UNKNOWN}
     * means a write may or may not have taken effect.
     */
    enum State { OK, DENIED, SDK_MISSING, METHOD_MISSING, NO_DATA, ERROR, OUTCOME_UNKNOWN, NOT_SENT }

    /** One reflected SDK call. {@code value} is the raw return value when state is OK. */
    record Reply(State state, Object value, boolean deadBinder) {
        Reply(State state) {
            this(state, null, false);
        }

        Reply(State state, Object value) {
            this(state, value, false);
        }

        boolean isOk() {
            return state == State.OK;
        }

        /** Numeric value, including BYD event objects that expose intValue/doubleValue. */
        Double number() {
            return state == State.OK ? asNumber(value) : null;
        }

        double asDouble() {
            Double number = number();
            return number != null ? number : Double.NaN;
        }

        int asInt() {
            Double number = number();
            return number != null ? number.intValue() : Integer.MIN_VALUE;
        }
    }

    /** A resolved BYD device. A missing device still returns typed replies. */
    static final class Device {
        private final BydSdk owner;
        private final String className;
        private final String permission;
        private final State state;
        private final boolean osPermissionGranted;

        private Device(BydSdk owner, String className, String permission, State state,
                       boolean osPermissionGranted) {
            this.owner = owner;
            this.className = className;
            this.permission = permission;
            this.state = state;
            this.osPermissionGranted = osPermissionGranted;
        }

        String className() {
            return className;
        }

        String permission() {
            return permission;
        }

        State state() {
            return state;
        }

        boolean isAvailable() {
            return state == State.OK;
        }

        /** True when the OS reports the BYD permission as granted (normally false). */
        boolean osPermissionGranted() {
            return osPermissionGranted;
        }

        Reply call(String method) {
            return call(method, NO_PARAMETERS);
        }

        Reply call(String method, Class<?>[] parameterTypes, Object... arguments) {
            if (state != State.OK) return new Reply(state);
            return owner.call(this, method, parameterTypes, arguments, false);
        }

        Reply call(String method, Class<?> parameterType, Object argument) {
            return call(method, new Class<?>[]{parameterType}, argument);
        }

        /**
         * Vehicle write. It reaches the HAL at most once: another transport is tried only
         * when the previous one definitely did not execute it
         * ({@link BydSdk#definitelyNotExecuted}).
         * Any other failure becomes {@link State#OUTCOME_UNKNOWN} and is never retried.
         */
        Reply write(String method, Class<?>[] parameterTypes, Object... arguments) {
            if (state != State.OK) return new Reply(state);
            return owner.call(this, method, parameterTypes, arguments, true);
        }
    }

    interface ShellClient {
        String status();
        Reply probe(String className, String permission);
        Reply call(String className, String method, Class<?>[] parameterTypes,
                   Object[] arguments, boolean write);
        void invalidate(String className);

        /** Tries to reach the daemon now, ignoring the back-off of an earlier failed start. */
        default boolean connect() {
            return true;
        }
    }

    @SuppressLint("StaticFieldLeak")
    private static volatile BydSdk instance;

    private final Context baseContext;
    private final Context context;
    private final DirectTransport direct;
    private final ShellClient shell;
    private final Map<String, Device> devices = new ConcurrentHashMap<>();
    private final Map<String, Long> shellPreferredUntil = new ConcurrentHashMap<>();
    private final ReadCooldown cooldown = new ReadCooldown();
    private volatile String lastTransport = "direct";

    private BydSdk(Context context, boolean useApplicationContext, boolean allowShell) {
        this(context, useApplicationContext, null, allowShell);
    }

    BydSdk(Context context, boolean useApplicationContext, ShellClient customShell) {
        this(context, useApplicationContext, customShell, false);
    }

    private BydSdk(Context context, boolean useApplicationContext,
                   ShellClient customShell, boolean allowShell) {
        Context raw = context instanceof BydPermissionContext
                ? ((ContextWrapper) context).getBaseContext() : context;
        Context application = useApplicationContext ? raw.getApplicationContext() : null;
        this.baseContext = application != null ? application : raw;
        this.context = new BydPermissionContext(this.baseContext);
        this.direct = new DirectTransport(this);
        this.shell = customShell != null ? customShell : (allowShell ? new ShellTransport(this) : null);
    }

    static BydSdk get(Context context) {
        if (context == null) throw new IllegalArgumentException("context == null");
        BydSdk current = instance;
        if (current != null) return current;
        synchronized (BydSdk.class) {
            if (instance == null) instance = new BydSdk(context, true, true);
            return instance;
        }
    }

    /**
     * Daemon-side factory. The package context created by {@code createPackageContext}
     * must stay the base context, so do not normalize it through
     * {@link Context#getApplicationContext()}; there is no shell transport here.
     */
    static BydSdk daemon(Context packageContext) {
        return new BydSdk(packageContext, false, false);
    }

    /** Permissive context for SDK constructors that a caller must invoke directly. */
    Context context() {
        return context;
    }

    boolean bypassActive() {
        return context instanceof BydPermissionContext;
    }

    String transportName() {
        return lastTransport;
    }

    String shellStatus() {
        return shell != null ? shell.status() : "off";
    }

    /**
     * Blocks until the daemon answers or {@code attempts} starts have failed. A diagnostic
     * run needs this: during the back-off after a failed start every read falls back to
     * the direct transport, which has no BYD permission, so the whole report would say
     * "denied" although nothing is wrong with the car.
     */
    boolean connectShell(int attempts) {
        if (shell == null) return false;
        for (int attempt = 0; attempt < attempts; attempt++) {
            if (shell.connect()) return true;
            if (attempt + 1 < attempts && !sleepQuietly(SHELL_RETRY_PAUSE_MS)) return false;
        }
        return false;
    }

    private static boolean sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** True when the OEM SDK class can be loaded from the app classloader. */
    boolean classPresent(String className) {
        if (className == null || className.isEmpty()) return false;
        try {
            loadClass(className);
            return true;
        } catch (ClassNotFoundException | LinkageError | SecurityException missing) {
            return false;
        }
    }

    private Class<?> loadClass(String className) throws ClassNotFoundException {
        ClassLoader loader = baseContext.getClassLoader();
        if (loader == null) loader = BydSdk.class.getClassLoader();
        try {
            return Class.forName(className, false, loader);
        } catch (ClassNotFoundException first) {
            ClassLoader fallback = BydSdk.class.getClassLoader();
            if (fallback != null && fallback != loader) {
                return Class.forName(className, false, fallback);
            }
            throw first;
        }
    }

    /**
     * Resolve one BYD device class. If local resolution fails, try the shell daemon.
     * Only {@link State#OK} is cached so a later permission
     * grant or daemon start can recover without restarting the app.
     */
    Device device(String className, String permission) {
        if (className == null || className.isEmpty()) {
            return new Device(this, "", permission, State.SDK_MISSING, false);
        }
        Device cached = devices.get(className);
        if (cached != null) return cached;
        synchronized (devices) {
            cached = devices.get(className);
            if (cached != null) return cached;

            lastTransport = "direct";
            Reply probe = direct.probe(className, permission);
            if (probe.state != State.OK && shell != null) {
                Reply shellProbe = shell.probe(className, permission);
                if (shellProbe.state != State.ERROR && useShellReply(probe, shellProbe)) {
                    lastTransport = "shell";
                    probe = shellProbe;
                }
            }

            Device device = new Device(this, className, permission, probe.state,
                    direct.osPermissionGranted(permission));
            if (probe.state == State.OK) devices.put(className, device);
            return device;
        }
    }

    private Reply call(Device device, String method, Class<?>[] parameterTypes, Object[] arguments,
                       boolean write) {
        return write
                ? callWrite(device, method, parameterTypes, arguments)
                : callRead(device, method, parameterTypes, arguments);
    }

    int pausedReads() {
        return cooldown.count(monotonicMillis());
    }

    /** Lets a command read the current state and its result even if polling paused those reads. */
    void resumePausedReads() {
        cooldown.clear();
    }

    /** Reads are idempotent, so a failed transport may be followed by the other one. */
    private Reply callRead(Device device, String method, Class<?>[] parameterTypes, Object[] arguments) {
        String callKey = device.className + '#' + method;
        String readKey = callKey + Arrays.deepToString(arguments);
        long now = monotonicMillis();
        if (cooldown.paused(readKey, now)) return new Reply(State.ERROR);
        boolean shellFailed = false;
        if (shell != null && isShellPreferred(callKey, now)) {
            Reply shellReply = shellRead(device, method, parameterTypes, arguments, readKey);
            if (shellReply != null && shellReply.state != State.ERROR) {
                shellPreferredUntil.put(callKey, now + SHELL_STICKY_MS);
                lastTransport = "shell";
                return shellReply;
            }
            // The daemon answered with an error: asking it again would only repeat the wait.
            shellFailed = shellReply != null;
            shellPreferredUntil.remove(callKey);
            // Fall through to direct when the daemon is unreachable or errored.
        }

        lastTransport = "direct";
        Reply receiver = direct.probe(device.className, device.permission);
        long directStartedAt = monotonicMillis();
        Reply reply = receiver.isOk() ? invoke(receiver.value(), method, parameterTypes, arguments) : receiver;
        noteRead(readKey, reply, directStartedAt);
        Reply result = reply;
        if (shell != null && !shellFailed && (!receiver.isOk() || reply.state == State.DENIED
                || reply.state == State.METHOD_MISSING || reply.state == State.ERROR)) {
            Reply shellReply = shellRead(device, method, parameterTypes, arguments, readKey);
            if (shellReply != null && useShellReply(reply, shellReply)) {
                lastTransport = "shell";
                result = shellReply;
                if (shellReply.isOk() || shellReply.state == State.NO_DATA) {
                    shellPreferredUntil.put(callKey, now + SHELL_STICKY_MS);
                }
            }
        }
        if (result.deadBinder()) {
            // The cached handle points at a dead binder; force a fresh probe.
            invalidate(device.className);
        }
        return result;
    }

    private Reply shellRead(Device device, String method, Class<?>[] parameterTypes, Object[] arguments,
                            String readKey) {
        long startedAt = monotonicMillis();
        Reply reply = shell.call(device.className, method, parameterTypes, arguments, false);
        // Null means the daemon itself was unreachable, which says nothing about this sensor.
        if (reply != null) noteRead(readKey, reply, startedAt);
        return reply;
    }

    private void noteRead(String readKey, Reply reply, long startedAt) {
        long now = monotonicMillis();
        long took = now - startedAt;
        boolean paused = reply.state == State.ERROR && cooldown.failed(readKey, took, now);
        if (took >= SLOW_READ_LOG_MS) {
            Log.w(TAG, "slow read " + readKey + ": " + took + " ms, " + reply.state
                    + (paused ? ", paused for " + ReadCooldown.PAUSE_MS + " ms" : ""));
        }
    }

    private Reply callWrite(Device device, String method, Class<?>[] parameterTypes, Object[] arguments) {
        String refusal = BydSdkPolicy.check(device.className, method, parameterTypes, arguments, true);
        if (refusal != null) {
            Log.w(TAG, "write refused by policy: " + device.className + '#' + method + " (" + refusal + ")");
            return new Reply(State.DENIED);
        }
        String callKey = device.className + '#' + method;
        long now = monotonicMillis();
        boolean shellTried = false;
        if (shell != null && isShellPreferred(callKey, now)) {
            shellTried = true;
            Reply shellReply = shell.call(device.className, method, parameterTypes, arguments, true);
            if (shellReply != null && !definitelyNotExecuted(shellReply.state)) {
                lastTransport = "shell";
                return settleWrite(device, shellReply);
            }
            // null: the request was never written to the daemon socket.
            shellPreferredUntil.remove(callKey);
        }

        lastTransport = "direct";
        Reply receiver = direct.probe(device.className, device.permission);
        if (receiver.isOk()) {
            Reply reply = invoke(receiver.value(), method, parameterTypes, arguments);
            if (!definitelyNotExecuted(reply.state)) return settleWrite(device, reply);
            receiver = reply;
        }
        // Nothing reached the HAL on the direct path (no device handle, or a definite refusal).
        if (shell != null && !shellTried) {
            Reply shellReply = shell.call(device.className, method, parameterTypes, arguments, true);
            if (shellReply != null && useShellReply(receiver, shellReply)) {
                lastTransport = "shell";
                if (shellReply.isOk() || shellReply.state == State.NO_DATA) {
                    shellPreferredUntil.put(callKey, now + SHELL_STICKY_MS);
                }
                return settleWrite(device, shellReply);
            }
        }
        return receiver.state == State.ERROR || receiver.state == State.NO_DATA
                ? new Reply(State.NOT_SENT) : receiver;
    }

    /** States that prove the request did not execute, so another transport may try it. */
    static boolean definitelyNotExecuted(State state) {
        return state == State.DENIED || state == State.SDK_MISSING
                || state == State.METHOD_MISSING || state == State.NOT_SENT;
    }

    private Reply settleWrite(Device device, Reply reply) {
        if (reply.deadBinder()) invalidate(device.className);
        if (reply.state == State.ERROR) return new Reply(State.OUTCOME_UNKNOWN, null, reply.deadBinder());
        return reply;
    }

    private boolean isShellPreferred(String callKey, long now) {
        Long until = shellPreferredUntil.get(callKey);
        if (until == null) return false;
        if (now < until) return true;
        shellPreferredUntil.remove(callKey, until);
        return false;
    }

    private static long monotonicMillis() {
        try {
            return SystemClock.elapsedRealtime();
        } catch (RuntimeException | LinkageError unmocked) {
            return System.nanoTime() / 1_000_000L;
        }
    }

    private static boolean useShellReply(Reply directReply, Reply shellReply) {
        return !(directReply.state == State.DENIED && (shellReply.state == State.SDK_MISSING
                || shellReply.state == State.METHOD_MISSING));
    }

    /** Forget one device, e.g. after its binder died. It is re-resolved on next use. */
    void invalidate(String className) {
        if (className == null) return;
        devices.remove(className);
        String prefix = className + '#';
        shellPreferredUntil.keySet().removeIf(key -> key.startsWith(prefix));
        direct.invalidate(className);
        if (shell != null) shell.invalidate(className);
    }

    private static Reply invoke(Object receiver, String name, Class<?>[] parameterTypes,
                                Object... arguments) {
        if (receiver == null) return new Reply(State.NO_DATA);
        try {
            Method method = findMethod(receiver.getClass(), name, parameterTypes);
            if (method == null) return new Reply(State.METHOD_MISSING);
            Object value = method.invoke(receiver, arguments);
            return method.getReturnType() == void.class ? new Reply(State.OK) : returned(value);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
            if (cause instanceof SecurityException) return new Reply(State.DENIED);
            return new Reply(State.ERROR, null, isBinderDeath(cause));
        } catch (SecurityException denied) {
            return new Reply(State.DENIED);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            return new Reply(State.ERROR, null, isBinderDeath(failure));
        }
    }

    static boolean isBinderDeath(Throwable failure) {
        Throwable current = failure;
        for (int depth = 0; current != null && depth < 16; depth++, current = current.getCause()) {
            String name = current.getClass().getSimpleName();
            if ("DeadObjectException".equals(name) || "DeadSystemException".equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static Method findMethod(Class<?> type, String name, Class<?>[] parameterTypes) {
        Class<?>[] parameters = parameterTypes != null ? parameterTypes : NO_PARAMETERS;
        String key = type.getName() + '#' + name + Arrays.toString(parameters);
        Method cached = METHODS.get(key);
        if (cached != null) return cached;
        if (MISSING_METHODS.contains(key)) return null;

        Method found = null;
        boolean definitiveMiss = false;
        try {
            found = type.getMethod(name, parameters);
        } catch (NoSuchMethodException publicMiss) {
            definitiveMiss = true;
            for (Class<?> current = type; current != null && found == null;
                 current = current.getSuperclass()) {
                try {
                    found = current.getDeclaredMethod(name, parameters);
                    found.setAccessible(true);
                } catch (NoSuchMethodException absent) {
                    // Continue with the superclass.
                } catch (RuntimeException inaccessible) {
                    found = null;
                    definitiveMiss = false;
                    break;
                }
            }
        } catch (SecurityException denied) {
            found = null;
        }
        if (found != null) {
            METHODS.put(key, found);
        } else if (definitiveMiss) {
            MISSING_METHODS.add(key);
        }
        return found;
    }

    /**
     * The SDK caches the first Context in {@code AbsBYDAutoDevice.mContext}. If the
     * singleton was created earlier with a raw application Context (or by another
     * component), replace that field so later permission checks see the wrapper.
     */
    private static boolean installContext(Object device, Context permissive) {
        for (Class<?> type = device.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("mContext");
                field.setAccessible(true);
                if (field.get(device) != permissive) field.set(device, permissive);
                return true;
            } catch (NoSuchFieldException absent) {
                // Continue with the superclass.
            } catch (ReflectiveOperationException | RuntimeException failure) {
                Log.d(TAG, "mContext install failed on " + type.getName() + ": " + failure);
                return false;
            }
        }
        return false;
    }

    private static Reply returned(Object value) {
        return value == null ? new Reply(State.NO_DATA) : new Reply(State.OK, value);
    }

    /**
     * Normalize a BYD return value. Some SDK calls return an event object
     * ({@code BYDAutoEventValue}) that declares independent {@code doubleValue},
     * {@code intValue}, {@code longValue}, and {@code floatValue} fields, where the HAL
     * populates only the field matching the requested primitive width and leaves the others
     * at {@code 0}. Scan all candidate fields/getters so a default {@code doubleValue == 0.0}
     * never hides a populated {@code intValue}.
     */
    static Double asNumber(Object value) {
        if (value instanceof Number number) return number.doubleValue();
        if (value == null) return null;

        String[] names = {"doubleValue", "intValue", "longValue", "floatValue"};
        Double fallback = null;
        for (String name : names) {
            try {
                Field field = value.getClass().getField(name);
                Object raw = field.get(value);
                if (raw instanceof Number number) {
                    double candidate = number.doubleValue();
                    if (Double.isFinite(candidate) && candidate != 0.0) return candidate;
                    if (fallback == null) fallback = candidate;
                }
            } catch (NoSuchFieldException absent) {
                // Try the next field name.
            } catch (ReflectiveOperationException | RuntimeException failure) {
                // An inaccessible field must not hide a usable intValue field.
            }
        }
        if (fallback != null) return fallback;

        for (String name : names) {
            try {
                Method method = value.getClass().getMethod(name);
                Object raw = method.invoke(value);
                if (raw instanceof Number number) {
                    double candidate = number.doubleValue();
                    if (Double.isFinite(candidate) && candidate != 0.0) return candidate;
                    if (fallback == null) fallback = candidate;
                }
            } catch (NoSuchMethodException absent) {
                // Try the next method name.
            } catch (ReflectiveOperationException | RuntimeException failure) {
                // An inaccessible method must not hide a usable intValue method.
            }
        }
        return fallback;
    }

    /**
     * Only BYD permissions are masked. Everything else delegates to the real application
     * context, so normal Android permission handling stays intact.
     */
    private static final class BydPermissionContext extends ContextWrapper {
        BydPermissionContext(Context base) {
            super(base);
        }

        @Override
        public Context getApplicationContext() {
            return this;
        }

        @Override
        public int checkPermission(String permission, int pid, int uid) {
            return isBydPermission(permission) ? PackageManager.PERMISSION_GRANTED
                    : super.checkPermission(permission, pid, uid);
        }

        @Override
        public int checkCallingPermission(String permission) {
            return isBydPermission(permission) ? PackageManager.PERMISSION_GRANTED
                    : super.checkCallingPermission(permission);
        }

        @Override
        public int checkCallingOrSelfPermission(String permission) {
            return isBydPermission(permission) ? PackageManager.PERMISSION_GRANTED
                    : super.checkCallingOrSelfPermission(permission);
        }

        @Override
        public int checkSelfPermission(String permission) {
            return isBydPermission(permission) ? PackageManager.PERMISSION_GRANTED
                    : super.checkSelfPermission(permission);
        }

        @Override
        public void enforcePermission(String permission, int pid, int uid, String message) {
            if (!isBydPermission(permission)) {
                super.enforcePermission(permission, pid, uid, message);
            }
        }

        @Override
        public void enforceCallingPermission(String permission, String message) {
            if (!isBydPermission(permission)) {
                super.enforceCallingPermission(permission, message);
            }
        }

        @Override
        public void enforceCallingOrSelfPermission(String permission, String message) {
            if (!isBydPermission(permission)) {
                super.enforceCallingOrSelfPermission(permission, message);
            }
        }
    }

    static boolean isBydPermission(String permission) {
        return permission != null && permission.startsWith("android.permission.BYD");
    }

    /** Local reflection transport, also used inside the daemon. */
    private static final class DirectTransport {
        private final BydSdk owner;
        private final Map<String, Object> instances = new ConcurrentHashMap<>();

        DirectTransport(BydSdk owner) {
            this.owner = owner;
        }

        boolean osPermissionGranted(String permission) {
            return permission != null
                    && owner.baseContext.checkSelfPermission(permission)
                    == PackageManager.PERMISSION_GRANTED;
        }

        void invalidate(String className) {
            instances.remove(className);
        }

        Reply probe(String className, String permission) {
            Object cached = instances.get(className);
            if (cached != null) return new Reply(State.OK, cached);

            Class<?> type;
            try {
                type = owner.loadClass(className);
            } catch (ClassNotFoundException | LinkageError | SecurityException missing) {
                Log.d(TAG, "SDK class missing: " + className + " (" + missing + ")");
                return new Reply(State.SDK_MISSING);
            }

            Method getInstance;
            try {
                getInstance = type.getMethod("getInstance", Context.class);
            } catch (NoSuchMethodException missing) {
                Log.d(TAG, "No getInstance(Context): " + className);
                return new Reply(State.METHOD_MISSING);
            } catch (SecurityException denied) {
                return new Reply(State.DENIED);
            } catch (LinkageError | RuntimeException failure) {
                return new Reply(State.ERROR);
            }

            try {
                Object resolved = getInstance.invoke(null, owner.context);
                if (resolved == null) {
                    Log.d(TAG, "getInstance returned null: " + className);
                    return new Reply(State.NO_DATA);
                }
                boolean installed = installContext(resolved, owner.context);
                Log.d(TAG, "Device ready: " + className
                        + " (osPermission=" + osPermissionGranted(permission)
                        + ", contextInstalled=" + installed + ")");
                instances.put(className, resolved);
                return new Reply(State.OK, resolved);
            } catch (InvocationTargetException failure) {
                Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
                State state = cause instanceof SecurityException ? State.DENIED : State.ERROR;
                Log.d(TAG, "getInstance failed: " + className + " -> " + state + " (" + cause + ")");
                return new Reply(state);
            } catch (SecurityException denied) {
                Log.d(TAG, "getInstance denied: " + className + " (" + denied.getMessage() + ")");
                return new Reply(State.DENIED);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
                Log.d(TAG, "getInstance error: " + className + " (" + failure + ")");
                return new Reply(State.ERROR);
            }
        }
    }

    /**
     * UID 2000 daemon transport. The socket is bound to loopback. Both sides prove that
     * they hold the per-process random token with an HMAC challenge-response
     * ({@link BydSdkWire#proof}); the token itself never crosses the socket, so a process
     * that grabs the port first learns nothing and cannot answer the challenge. The daemon
     * also checks the connecting UID and serves only allowlisted calls
     * ({@link BydSdkPolicy}).
     */
    static final class ShellTransport implements ShellClient {
        private static final int BASE_PORT = 19979;
        private static final int PORT_TRIES = 3;
        /** Back-off after a failed start: 3 s, 6 s, 12 s, 24 s, then every 30 s. */
        private static final long FIRST_RETRY_MS = 3_000L;
        private static final long MAX_RETRY_MS = 30_000L;
        private static final long CONNECT_TIMEOUT_MS = 1_500L;
        /** app_process on DiLink can take several seconds to load the dex and bind the port. */
        private static final long FIRST_START_WAIT_MS = 12_000L;
        private static final long NEXT_START_WAIT_MS = 4_000L;
        private static final long CONNECT_RETRY_SLEEP_MS = 150L;
        private static final String DAEMON_CLASS = "uz.bydauto.launcher.BydSdkDaemon";
        private static final String TMP_DEX_DIR = "/data/local/tmp/byd_sdk_daemon";

        private final BydSdk owner;
        private final String token;
        private Socket socket;
        private BufferedReader reader;
        private PrintWriter writer;
        private long nextAttemptAt;
        private int failedStarts;
        private String lastError = "";

        ShellTransport(BydSdk owner) {
            this.owner = owner;
            byte[] secret = new byte[24];
            new SecureRandom().nextBytes(secret);
            this.token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        }

        @Override
        public synchronized boolean connect() {
            nextAttemptAt = 0L;
            return ensureLocked();
        }

        @Override
        public synchronized String status() {
            if (socket != null && !socket.isClosed()) return "connected";
            return "off" + (lastError.isEmpty() ? "" : ": " + lastError);
        }

        @Override
        public synchronized Reply probe(String className, String permission) {
            if (!ensureLocked()) return new Reply(State.ERROR);
            try {
                JSONObject request = new JSONObject();
                request.put("op", "probe");
                request.put("device", className);
                if (permission != null) request.put("permission", permission);
                JSONObject response = requestLocked(request);
                if (response.has("error")) {
                    lastError = response.optString("error");
                    return new Reply(State.ERROR);
                }
                return BydSdkWire.decodeReply(response);
            } catch (Exception failure) {
                closeLocked();
                lastError = String.valueOf(failure);
                return new Reply(State.ERROR);
            }
        }

        /** Null means the daemon could not be reached, or a read could not be recovered. */
        @Override
        public synchronized Reply call(String className, String method, Class<?>[] parameterTypes,
                                       Object[] arguments, boolean write) {
            JSONObject request = new JSONObject();
            try {
                request.put("op", "call");
                request.put("device", className);
                request.put("method", method);
                request.put("types", BydSdkWire.encodeTypes(parameterTypes));
                request.put("args", BydSdkWire.encodeArguments(arguments));
                request.put("write", write);
            } catch (JSONException failure) {
                lastError = String.valueOf(failure);
                return new Reply(write ? State.NOT_SENT : State.ERROR);
            }

            if (!ensureLocked()) return null;
            try {
                return readReplyLocked(request);
            } catch (IOException | JSONException failure) {
                closeLocked();
                lastError = String.valueOf(failure);
                if (write) return new Reply(State.OUTCOME_UNKNOWN);
            }

            if (!ensureLocked()) return null;
            try {
                return readReplyLocked(request);
            } catch (IOException | JSONException failure) {
                closeLocked();
                lastError = String.valueOf(failure);
                return null;
            }
        }

        @Override
        public synchronized void invalidate(String className) {
            if (socket == null || socket.isClosed()) return;
            try {
                JSONObject request = new JSONObject();
                request.put("op", "reset");
                request.put("device", className);
                requestLocked(request);
            } catch (Exception failure) {
                closeLocked();
                lastError = String.valueOf(failure);
            }
        }

        private Reply readReplyLocked(JSONObject request) throws IOException, JSONException {
            JSONObject response = requestLocked(request);
            if (!response.has("state")) throw new IOException("invalid SDK reply");
            if (response.has("error")) lastError = response.optString("error");
            return BydSdkWire.decodeReply(response);
        }

        private boolean ensureLocked() {
            if (socket != null && !socket.isClosed()) return true;
            long now = monotonicMillis();
            if (now < nextAttemptAt) return false;

            try {
                // Reuse a daemon that is already listening with this process token.
                for (int candidate = BASE_PORT; candidate < BASE_PORT + PORT_TRIES; candidate++) {
                    if (connectLocked(candidate, 0L) == Connect.OK) {
                        return startedLocked(now, candidate, "reused");
                    }
                }

                // A previous app process may still own these ports for up to two minutes.
                // The kill runs in the same ADB session as the dex copy: each session costs
                // a TCP connect and an RSA signature in the Android keystore.
                String classpath = prepareClasspathLocked(KILL_OLD_DAEMONS);
                for (int candidate = BASE_PORT; candidate < BASE_PORT + PORT_TRIES; candidate++) {
                    if (!launchLocked(classpath, candidate)) {
                        // ADB itself is unavailable; another port will not change that.
                        if (lastError.startsWith("adb ")) break;
                        continue;
                    }
                    long wait = candidate == BASE_PORT ? FIRST_START_WAIT_MS : NEXT_START_WAIT_MS;
                    if (connectLocked(candidate, wait) == Connect.OK) {
                        return startedLocked(now, candidate, "launched");
                    }
                }
            } catch (RuntimeException failure) {
                lastError = String.valueOf(failure);
            }
            failedStarts++;
            long retry = retryDelayMs(failedStarts);
            nextAttemptAt = monotonicMillis() + retry;
            if (lastError.isEmpty()) lastError = "daemon unavailable";
            Log.w(TAG, "SDK daemon unavailable after " + (monotonicMillis() - now)
                    + " ms (" + lastError + "); retry in " + retry + " ms");
            return false;
        }

        private boolean startedLocked(long startedAt, int port, String how) {
            lastError = "";
            nextAttemptAt = 0L;
            failedStarts = 0;
            Log.i(TAG, "SDK daemon " + how + " on port " + port + " in "
                    + (monotonicMillis() - startedAt) + " ms");
            return true;
        }

        static long retryDelayMs(int failedStarts) {
            if (failedStarts <= 1) return FIRST_RETRY_MS;
            long delay = FIRST_RETRY_MS << Math.min(failedStarts - 1, 4);
            return Math.min(delay, MAX_RETRY_MS);
        }

        static final String KILL_OLD_DAEMONS = "KILLED=0; for p in $(ps -A -o PID,ARGS "
                + "| grep ' byd_sdk_daemon$' | grep -v grep | awk '{print $1}'); "
                + "do kill -9 $p 2>/dev/null && KILLED=1; done; "
                + "[ $KILLED -eq 1 ] && sleep 1; true";

        /** Runs {@code preamble} over ADB first, in the dex-copy session when there is one. */
        private String prepareClasspathLocked(String preamble) {
            String apkPath = owner.baseContext.getPackageCodePath();
            StringBuilder classpath = new StringBuilder(apkPath);
            File external = owner.baseContext.getExternalFilesDir(null);
            File apkFile = new File(apkPath);
            List<File> dexFiles = external == null ? null
                    : extractDaemonDex(apkFile, new File(external, "byd-sdk-daemon"));
            if (dexFiles == null || dexFiles.isEmpty()) {
                LoopbackAdb.exec(preamble);
                return classpath.toString();
            }
            String tmp = copyDexToTmp(preamble, dexFiles, apkStamp(apkFile));
            for (File dex : dexFiles) {
                classpath.append(':').append(tmp != null
                        ? tmp + "/" + dex.getName()
                        : dex.getAbsolutePath());
            }
            return classpath.toString();
        }

        private boolean launchLocked(String classpath, int candidate) {
            String command = buildLaunchCommand(classpath, candidate, token,
                    owner.baseContext.getPackageName(), android.os.Process.myUid());
            LoopbackAdb.Result result = LoopbackAdb.exec(command);
            if (result.status() != LoopbackAdb.Status.CONNECTED) {
                lastError = "adb " + result.status().name().toLowerCase(Locale.ROOT);
                return false;
            }
            return true;
        }

        static String buildLaunchCommand(String classpath, int candidate,
                                         String token, String packageName, int clientUid) {
            return "if command -v nohup >/dev/null 2>&1; then NOHUP=nohup; else NOHUP=''; fi; "
                    + "CLASSPATH=" + shellQuote(classpath)
                    + " $NOHUP app_process /system/bin --nice-name=byd_sdk_daemon "
                    + DAEMON_CLASS + " " + candidate + " " + shellQuote(token) + " "
                    + shellQuote(packageName) + " " + clientUid
                    + " >/data/local/tmp/byd_sdk_daemon.log 2>&1 </dev/null &";
        }

        /**
         * app_process runs in the shell domain. Copy the extracted dex files to
         * /data/local/tmp so SELinux/FUSE does not have to grant it access to the
         * app-specific external directory. Returns null when the copy cannot be
         * verified; the caller then falls back to the external paths.
         */
        private static String copyDexToTmp(String preamble, List<File> dexFiles, String stamp) {
            LoopbackAdb.Result result = LoopbackAdb.exec(
                    preamble + "; " + buildCopyDexCommand(dexFiles, stamp));
            if (result.status() == LoopbackAdb.Status.CONNECTED
                    && result.details().contains("BYD_DEX_OK")) {
                return TMP_DEX_DIR;
            }
            return null;
        }

        static String buildCopyDexCommand(List<File> dexFiles, String stamp) {
            StringBuilder copy = new StringBuilder();
            copy.append("rm -rf ").append(TMP_DEX_DIR)
                    .append(" && mkdir -p ").append(TMP_DEX_DIR).append(" && ");
            for (File dex : dexFiles) {
                copy.append("cp ").append(shellQuote(dex.getAbsolutePath()))
                        .append(' ').append(TMP_DEX_DIR).append('/')
                        .append(dex.getName()).append(" && ");
            }
            copy.append("chmod 644 ").append(TMP_DEX_DIR).append("/*.dex")
                    .append(" && printf '%s' ").append(shellQuote(stamp))
                    .append(" > ").append(TMP_DEX_DIR).append("/.stamp")
                    .append(" && echo BYD_DEX_OK");

            return "if [ \"$(cat " + TMP_DEX_DIR + "/.stamp 2>/dev/null)\" = " + shellQuote(stamp)
                    + " ] && ls " + TMP_DEX_DIR + "/classes*.dex >/dev/null 2>&1; "
                    + "then echo BYD_DEX_OK; else " + copy + "; fi";
        }

        static String apkStamp(File apkFile) {
            return apkFile.length() + "-" + apkFile.lastModified();
        }

        /**
         * app_process may only open the primary classes.dex from an APK. Extract every
         * classes*.dex to the app's external files directory, skipping re-extraction when
         * the cached {@code .stamp} matches the current APK size and mtime.
         */
        @SuppressLint("SetWorldReadable")
        static List<File> extractDaemonDex(File apkFile, File directory) {
            if (apkFile == null || directory == null) return null;
            if (!directory.isDirectory() && !directory.mkdirs()) return null;

            String stamp = apkStamp(apkFile);
            File stampFile = new File(directory, ".stamp");
            List<File> cached = readCachedDex(directory, stampFile, stamp);
            if (cached != null) return cached;

            File[] existing = directory.listFiles();
            if (existing != null) {
                for (File old : existing) {
                    String name = old.getName();
                    if ((name.startsWith("classes") && name.endsWith(".dex")) || ".stamp".equals(name)) {
                        //noinspection ResultOfMethodCallIgnored
                        old.delete();
                    }
                }
            }

            List<File> files = new ArrayList<>();
            try (ZipFile zip = new ZipFile(apkFile)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (!name.startsWith("classes") || !name.endsWith(".dex")) continue;
                    File target = new File(directory, name);
                    try (InputStream input = zip.getInputStream(entry);
                         FileOutputStream output = new FileOutputStream(target)) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = input.read(buffer)) != -1) {
                            output.write(buffer, 0, read);
                        }
                    }
                    try {
                        target.setReadable(true, false);
                    } catch (SecurityException ignored) {
                        // External-storage permissions are managed by the FUSE daemon.
                    }
                    files.add(target);
                }
            } catch (IOException failure) {
                Log.d(TAG, "daemon dex extraction failed: " + failure);
                return null;
            }
            if (files.isEmpty()) return null;
            files.sort(Comparator.comparing(File::getName));
            try {
                Files.write(stampFile.toPath(), stamp.getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {
                // Next launch will simply re-extract.
            }
            return files;
        }

        private static List<File> readCachedDex(File directory, File stampFile, String expectedStamp) {
            if (!stampFile.isFile()) return null;
            try {
                String current = new String(
                        Files.readAllBytes(stampFile.toPath()), StandardCharsets.UTF_8).trim();
                if (!expectedStamp.equals(current)) return null;
            } catch (IOException unreadable) {
                return null;
            }
            File[] children = directory.listFiles();
            if (children == null) return null;
            List<File> files = new ArrayList<>();
            for (File child : children) {
                String name = child.getName();
                if (child.isFile() && name.startsWith("classes") && name.endsWith(".dex")) {
                    files.add(child);
                }
            }
            if (files.isEmpty()) return null;
            files.sort(Comparator.comparing(File::getName));
            return files;
        }

        enum Connect { OK, NO_LISTENER, WRONG_PEER }

        /**
         * Connects and authenticates, retrying while nothing listens on the port yet, for up
         * to {@code waitMs} (at least one attempt). A peer that answers but fails the
         * handshake is another daemon; waiting longer will not change that.
         */
        private Connect connectLocked(int candidate, long waitMs) {
            long deadline = monotonicMillis() + waitMs;
            while (true) {
                Socket candidateSocket = new Socket(Proxy.NO_PROXY);
                boolean answered = false;
                try {
                    candidateSocket.connect(
                            new InetSocketAddress("127.0.0.1", candidate),
                            (int) CONNECT_TIMEOUT_MS);
                    candidateSocket.setSoTimeout(5_000);
                    BufferedReader candidateReader = new BufferedReader(
                            new InputStreamReader(candidateSocket.getInputStream(),
                                    StandardCharsets.UTF_8));
                    PrintWriter candidateWriter = new PrintWriter(
                            new OutputStreamWriter(candidateSocket.getOutputStream(),
                                    StandardCharsets.UTF_8), true);
                    if (authenticate(token, candidateReader, candidateWriter)) {
                        socket = candidateSocket;
                        reader = candidateReader;
                        writer = candidateWriter;
                        return Connect.OK;
                    }
                    answered = true;
                } catch (IOException | JSONException ignored) {
                    // Not listening yet, or the daemon is still starting; retry briefly.
                }
                closeQuietly(candidateSocket);
                if (answered) return Connect.WRONG_PEER;
                if (monotonicMillis() + CONNECT_RETRY_SLEEP_MS > deadline) return Connect.NO_LISTENER;
                try {
                    Thread.sleep(CONNECT_RETRY_SLEEP_MS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return Connect.NO_LISTENER;
                }
            }
        }

        /**
         * Mutual challenge-response. The client accepts the peer only if it proves the
         * token over the client's fresh nonce, then proves the token over the daemon's.
         */
        static boolean authenticate(String token, BufferedReader reader, PrintWriter writer)
                throws IOException, JSONException {
            String clientNonce = BydSdkWire.newNonce();
            writer.println(new JSONObject().put("op", "hello").put("nonce", clientNonce));
            String line = reader.readLine();
            if (line == null) return false;
            JSONObject challenge = new JSONObject(line);
            String daemonNonce = challenge.optString("nonce", "");
            String serverProof = challenge.optString("proof", "");
            if (daemonNonce.isEmpty() || !BydSdkWire.proofMatches(serverProof,
                    BydSdkWire.proof(token, "srv", clientNonce, daemonNonce))) {
                return false;
            }
            writer.println(new JSONObject().put("op", "auth")
                    .put("proof", BydSdkWire.proof(token, "cli", daemonNonce, clientNonce)));
            line = reader.readLine();
            return line != null && new JSONObject(line).optBoolean("ok", false);
        }

        private JSONObject requestLocked(JSONObject request) throws IOException, JSONException {
            writer.println(request.toString());
            if (writer.checkError()) throw new IOException("could not write SDK request");
            String line = reader.readLine();
            if (line == null) throw new IOException("daemon closed the socket");
            return new JSONObject(line);
        }

        private void closeLocked() {
            closeQuietly(socket);
            socket = null;
            reader = null;
            writer = null;
        }

        private static void closeQuietly(Socket socket) {
            if (socket == null) return;
            try {
                socket.close();
            } catch (IOException ignored) {
                // Best effort.
            }
        }

        private static String shellQuote(String value) {
            return "'" + value.replace("'", "'\\''") + "'";
        }
    }
}
