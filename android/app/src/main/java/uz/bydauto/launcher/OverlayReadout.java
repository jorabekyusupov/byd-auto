package uz.bydauto.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The few values the bar over DiAuto shows, taken from the telemetry snapshots. */
record OverlayReadout(String speed, String gear, String charge, String range, String alert) {
    static final String NONE = "—";

    static OverlayReadout from(String statusJson, String telemetryJson) {
        String speed = NONE;
        String gear = "";
        String alert = "";
        try {
            JSONObject status = new JSONObject(statusJson);
            double kmh = status.optDouble("speedKmh", Double.NaN);
            if (!Double.isNaN(kmh)) speed = String.valueOf(Math.round(kmh));
            if (!status.isNull("gear")) gear = status.optString("gear", "");
            JSONObject body = status.optJSONObject("body");
            JSONArray open = body != null ? body.optJSONArray("openDoors") : null;
            if (open != null && open.length() > 0) {
                StringBuilder names = new StringBuilder("Ochiq: ");
                for (int i = 0; i < open.length(); i++) {
                    if (i > 0) names.append(", ");
                    names.append(open.optString(i));
                }
                alert = names.toString();
                // On the way out: the driver's door is open in Park and something else is too.
                if ("P".equals(gear) && "Old chap".equals(open.optString(0))) {
                    if (body.has("windowsClosed") && !body.optBoolean("windowsClosed")) alert += " · oyna ochiq";
                    if (body.optBoolean("sunroofOpen")) alert += " · lyuk ochiq";
                }
            }
        } catch (JSONException unreadable) {
            // The bar shows dashes until the next snapshot.
        }
        String charge = NONE;
        String range = NONE;
        try {
            JSONObject values = new JSONObject(telemetryJson).optJSONObject("values");
            Double soc = value(values, "socPct");
            Double km = value(values, "estimatedRangeKm");
            if (soc != null) charge = Math.round(soc) + "%";
            if (km != null) range = Math.round(km) + " km";
        } catch (JSONException unreadable) {
            // Same as above.
        }
        return new OverlayReadout(speed, gear, charge, range, alert);
    }

    private static Double value(JSONObject values, String metric) {
        JSONObject reading = values != null ? values.optJSONObject(metric) : null;
        if (reading == null) return null;
        double value = reading.optDouble("value", Double.NaN);
        return Double.isNaN(value) ? null : value;
    }
}
