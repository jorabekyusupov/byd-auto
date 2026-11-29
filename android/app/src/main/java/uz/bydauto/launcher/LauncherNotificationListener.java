package uz.bydauto.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

/**
 * Standard Android NotificationListenerService required by
 * {@link android.media.session.MediaSessionManager#getActiveSessions(ComponentName)}
 * to read live track metadata (title, artist, album art, playback position) from
 * Yandex Music and other active media apps on DiLink.
 */
public final class LauncherNotificationListener extends NotificationListenerService {
    static ComponentName componentName(Context context) {
        return new ComponentName(context.getApplicationContext(), LauncherNotificationListener.class);
    }

    static boolean isEnabled(Context context) {
        String flat = Settings.Secure.getString(
                context.getContentResolver(), "enabled_notification_listeners");
        if (flat == null || flat.isEmpty()) return false;
        ComponentName target = componentName(context);
        String full = target.flattenToString();
        String shortName = target.flattenToShortString();
        for (String entry : flat.split(":")) {
            if (full.equals(entry) || shortName.equals(entry)) return true;
        }
        return false;
    }
}
