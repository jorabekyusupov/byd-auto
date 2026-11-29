package uz.bydauto.launcher;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Pure Android {@link LocationManager} GPS/network reader for DiLink 3.0 (no GMS required).
 * Publishes live coordinates, heading, and accuracy to the Launcher's embedded map canvas.
 */
final class LocationBridge implements LocationListener {
    private static final long MIN_TIME_MS = 1_500L;
    private static final float MIN_DISTANCE_M = 2.0f;

    private final Context appContext;
    private final LocationManager manager;
    private volatile Location lastLocation;
    private boolean listening;

    LocationBridge(Context context) {
        this.appContext = context.getApplicationContext();
        this.manager = appContext.getSystemService(LocationManager.class);
    }

    boolean hasPermission() {
        return appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || appContext.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    void resume() {
        if (manager == null || !hasPermission()) return;
        seedLastKnown();
        if (listening) return;
        boolean started = false;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(provider, MIN_TIME_MS, MIN_DISTANCE_M,
                            this, Looper.getMainLooper());
                    started = true;
                }
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Provider absent or permission revoked.
            }
        }
        listening = started;
    }

    void pause() {
        if (manager == null || !listening) return;
        try {
            manager.removeUpdates(this);
        } catch (SecurityException ignored) {
            // Ignore.
        }
        listening = false;
    }

    @SuppressLint("MissingPermission")
    private void seedLastKnown() {
        if (manager == null || !hasPermission()) return;
        Location best = lastLocation;
        for (String provider : new String[]{
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (isBetter(candidate, best)) best = candidate;
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Provider absent.
            }
        }
        if (best != null) lastLocation = best;
    }

    private static boolean isBetter(Location candidate, Location current) {
        if (candidate == null) return false;
        if (current == null) return true;
        long timeDelta = candidate.getTime() - current.getTime();
        if (timeDelta > 60_000L) return true;
        if (timeDelta < -60_000L) return false;
        return candidate.getAccuracy() <= current.getAccuracy();
    }

    String snapshotJson() {
        boolean granted = hasPermission();
        if (granted && lastLocation == null) seedLastKnown();
        Location loc = lastLocation;
        JSONObject root = new JSONObject();
        try {
            root.put("permissionGranted", granted);
            if (loc != null) {
                root.put("hasFix", true);
                root.put("lat", loc.getLatitude());
                root.put("lon", loc.getLongitude());
                if (loc.hasBearing()) root.put("bearing", Math.round(loc.getBearing()));
                if (loc.hasSpeed()) root.put("speedKmh", Math.round(loc.getSpeed() * 36.0) / 10.0);
                if (loc.hasAccuracy()) root.put("accuracyM", Math.round(loc.getAccuracy()));
                root.put("updatedAt", loc.getTime());
            } else {
                root.put("hasFix", false);
            }
            return root.toString();
        } catch (JSONException impossible) {
            return "{\"permissionGranted\":false,\"hasFix\":false}";
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        if (isBetter(location, lastLocation)) {
            lastLocation = location;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {}

    @Override
    public void onProviderDisabled(String provider) {}
}
