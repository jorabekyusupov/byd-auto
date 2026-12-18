package uz.bydauto.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Discovers installed navigation, media, and head-unit apps on DiLink 3.0 and builds
 * clean launch / deep-link intents for Yandex Navigator, Yandex Maps, Yandex Music,
 * DiAuto, and user-installed apps.
 */
final class AppCatalog {
    static final String YANDEX_MUSIC = "ru.yandex.music";
    static final String YANDEX_NAVI = "ru.yandex.yandexnavi";
    static final String YANDEX_MAPS = "ru.yandex.yandexmaps";
    static final String GOOGLE_MAPS = "com.google.android.apps.maps";
    static final String DIAUTO = "com.andrerinas.headunitrevived";

    private final Context appContext;
    private final PackageManager pm;

    AppCatalog(Context context) {
        this.appContext = context.getApplicationContext();
        this.pm = appContext.getPackageManager();
    }

    boolean isInstalled(String packageName) {
        if (packageName == null || packageName.isEmpty()) return false;
        return pm.getLaunchIntentForPackage(packageName) != null;
    }

    String resolveMapPackage(String preferredProvider) {
        boolean wantMaps = "maps".equals(preferredProvider);
        String primary = wantMaps ? YANDEX_MAPS : YANDEX_NAVI;
        String secondary = wantMaps ? YANDEX_NAVI : YANDEX_MAPS;
        if (isInstalled(primary)) return primary;
        if (isInstalled(secondary)) return secondary;
        if (isInstalled(GOOGLE_MAPS)) return GOOGLE_MAPS;
        return null;
    }

    String resolveMusicPackage(String activeMediaPackage) {
        // The phone is playing through DiAuto: open DiAuto, not the local player.
        if (DIAUTO.equals(activeMediaPackage) && isInstalled(DIAUTO)) return DIAUTO;
        if (isInstalled(YANDEX_MUSIC)) return YANDEX_MUSIC;
        if (activeMediaPackage != null && !activeMediaPackage.isEmpty()
                && !activeMediaPackage.equals(appContext.getPackageName())
                && isInstalled(activeMediaPackage)) {
            return activeMediaPackage;
        }
        return null;
    }

    Intent buildMapLaunchIntent(String preferredProvider, String query, double lat, double lon) {
        String pkg = resolveMapPackage(preferredProvider);
        if (pkg == null) return null;

        String uriText = buildMapRouteUri(pkg, query, lat, lon);
        if (uriText != null) {
            Intent deepLink = new Intent(Intent.ACTION_VIEW, Uri.parse(uriText))
                    .setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (deepLink.resolveActivity(pm) != null) {
                return deepLink;
            }
        }
        Intent launch = pm.getLaunchIntentForPackage(pkg);
        if (launch != null) launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return launch;
    }

    Intent buildAppLaunchIntent(String packageName) {
        if (packageName == null || packageName.isEmpty()) return null;
        Intent launch = pm.getLaunchIntentForPackage(packageName);
        if (launch != null) launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return launch;
    }

    static String buildMapRouteUri(String packageName, String query, double lat, double lon) {
        if (packageName == null) return null;
        boolean hasCoords = Double.isFinite(lat) && Double.isFinite(lon)
                && Math.abs(lat) <= 90.0 && Math.abs(lon) <= 180.0
                && (Math.abs(lat) > 0.0001 || Math.abs(lon) > 0.0001);
        String cleanQuery = query != null ? query.trim() : "";

        if (YANDEX_NAVI.equals(packageName)) {
            if (hasCoords) {
                return String.format(Locale.US,
                        "yandexnavi://build_route_on_map?lat_to=%.6f&lon_to=%.6f", lat, lon);
            }
            if (!cleanQuery.isEmpty()) {
                return "yandexnavi://map_search?text=" + encodeUrl(cleanQuery);
            }
            return null;
        }
        if (YANDEX_MAPS.equals(packageName)) {
            if (hasCoords) {
                return String.format(Locale.US,
                        "yandexmaps://maps.yandex.ru/?rtext=~%.6f,%.6f&rtt=auto", lat, lon);
            }
            if (!cleanQuery.isEmpty()) {
                return "yandexmaps://maps.yandex.ru/?text=" + encodeUrl(cleanQuery);
            }
            return null;
        }
        if (GOOGLE_MAPS.equals(packageName)) {
            if (hasCoords) {
                return String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lon);
            }
            if (!cleanQuery.isEmpty()) {
                return "geo:0,0?q=" + encodeUrl(cleanQuery);
            }
            return null;
        }
        return null;
    }

    private static String encodeUrl(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException impossible) {
            return value;
        }
    }

    String snapshotJson() {
        JSONObject root = new JSONObject();
        try {
            root.put("music", isInstalled(YANDEX_MUSIC));
            root.put("navigator", isInstalled(YANDEX_NAVI));
            root.put("maps", isInstalled(YANDEX_MAPS));
            root.put("googleMaps", isInstalled(GOOGLE_MAPS));
            root.put("diauto", isInstalled(DIAUTO));
            root.put("notificationAccess", LauncherNotificationListener.isEnabled(appContext));

            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(query, 0);
            String selfPkg = appContext.getPackageName();
            Set<String> seen = new HashSet<>();
            List<AppEntry> entries = new ArrayList<>();
            for (ResolveInfo info : resolved) {
                if (info == null || info.activityInfo == null) continue;
                String pkg = info.activityInfo.packageName;
                if (pkg == null || pkg.equals(selfPkg) || !seen.add(pkg)) continue;
                CharSequence rawLabel = info.loadLabel(pm);
                String label = rawLabel != null && rawLabel.length() > 0 ? rawLabel.toString().trim() : pkg;
                entries.add(new AppEntry(pkg, label));
            }
            entries.sort(Comparator.comparing(e -> e.label().toLowerCase(Locale.ROOT)));

            JSONArray apps = new JSONArray();
            for (AppEntry entry : entries) {
                apps.put(new JSONObject()
                        .put("packageName", entry.packageName())
                        .put("label", entry.label()));
            }
            root.put("apps", apps);
            return root.toString();
        } catch (JSONException impossible) {
            return "{\"music\":false,\"navigator\":false,\"maps\":false,\"diauto\":false,\"apps\":[]}";
        }
    }

    private record AppEntry(String packageName, String label) {}
}
