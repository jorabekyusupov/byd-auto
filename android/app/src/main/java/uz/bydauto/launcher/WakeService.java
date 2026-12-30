package uz.bydauto.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.os.SystemClock;

/**
 * Waits for the head unit's screen to come back on and then opens the launcher.
 *
 * <p>The head unit rarely starts from cold: with the car off it sleeps (the report of 2026-12-28
 * showed eleven hours of uptime after a night parked), so no boot broadcast arrives. The screen
 * turning on is the one sign every Android gives, and only a running process can receive it,
 * hence this service. A screen that was dark for less than {@link #MIN_OFF_MS} is taken for the
 * driver switching the display off and on, and nothing is opened.
 */
public final class WakeService extends Service {
    private static final String CHANNEL = "autostart_wait";
    private static final int NOTIFICATION = 2;
    static final long MIN_OFF_MS = 60_000;

    private long screenOffAt = -1;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long now = SystemClock.elapsedRealtime();
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                screenOffAt = now;
                AutoStart.note(context, "SCREEN_OFF", "ekran o‘chdi");
                return;
            }
            if (shouldOpen(screenOffAt, now)) AutoStart.open(context, "SCREEN_ON");
            else AutoStart.note(context, "SCREEN_ON", "ekran qisqa vaqtga o‘chgan, ochilmadi");
            screenOffAt = -1;
        }
    };

    /** Whether a screen that went dark at {@code offAt} and is on again at {@code now} means the car was started. */
    static boolean shouldOpen(long offAt, long now) {
        return offAt >= 0 && now - offAt >= MIN_OFF_MS;
    }

    static void sync(Context context) {
        Intent service = new Intent(context, WakeService.class);
        if (AutoStart.enabled(context)) context.startForegroundService(service);
        else context.stopService(service);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(
                CHANNEL, Texts.of(this, R.string.autostart_channel), NotificationManager.IMPORTANCE_MIN));
        startForeground(NOTIFICATION, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_return)
                .setContentTitle(Texts.of(this, R.string.autostart_title))
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build());
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screen, filter);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(screen);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
