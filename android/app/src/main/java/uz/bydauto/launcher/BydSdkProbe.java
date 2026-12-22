package uz.bydauto.launcher;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Stage 1 read-only BYD SDK capability audit for physical DiLink 3.0 devices.
 *
 * <p>Only read-only getters are invoked (through {@link BydSdk}, sharing the direct +
 * UID 2000 shell daemon transport). Setter discovery uses {@link Class#getMethods()}
 * reflection only and never invokes any vehicle actuator or setting mutator.
 */
final class BydSdkProbe {
    private static final String TAG = "BydProbe";
    static final String EXPORT_FILENAME = "byd-sdk-probe.txt";

    static final String GEARBOX = "android.hardware.bydauto.gearbox.BYDAutoGearboxDevice";
    static final String GEARBOX_GET = "android.permission.BYDAUTO_GEARBOX_GET";
    static final String SPEED = "android.hardware.bydauto.speed.BYDAutoSpeedDevice";
    static final String SPEED_GET = "android.permission.BYDAUTO_SPEED_GET";
    static final String CHARGING = "android.hardware.bydauto.charging.BYDAutoChargingDevice";
    static final String CHARGING_GET = "android.permission.BYDAUTO_CHARGING_GET";
    static final String TYRE = "android.hardware.bydauto.tyre.BYDAutoTyreDevice";
    static final String TYRE_GET = "android.permission.BYDAUTO_TYRE_GET";
    static final String PM2P5 = "android.hardware.bydauto.pm2p5.BYDAutoPM2p5Device";
    static final String PM2P5_GET = "android.permission.BYDAUTO_PM2P5_GET";
    static final String BODYWORK = "android.hardware.bydauto.bodywork.BYDAutoBodyworkDevice";
    static final String BODYWORK_GET = "android.permission.BYDAUTO_BODYWORK_GET";
    static final String ENERGY = "android.hardware.bydauto.energy.BYDAutoEnergyDevice";
    static final String ENERGY_GET = "android.permission.BYDAUTO_ENERGY_GET";
    static final String LIGHT = "android.hardware.bydauto.light.BYDAutoLightDevice";
    static final String LIGHT_GET = "android.permission.BYDAUTO_LIGHT_GET";
    static final String OTA = "android.hardware.bydauto.ota.BYDAutoOtaDevice";
    static final String OTA_GET = "android.permission.BYDAUTO_OTA_GET";

    private static final int STATISTIC_DEVICE_TYPE = 1014;
    private static final int MAX_DETAILS = 80;
    private static final int MAX_TEXT = 400;
    /** Fixed read-only query: only issue and service rows, never the rest of the provider. */
    static final String CAR_STATUS_COMMAND =
            "content query --uri content://com.byd.carStatusProvider/car_status 2>&1"
                    + " | grep -E 'key=car_status_(issue|maintenance)|Exception|Error' | head -c 1500;"
                    + " echo; pm path com.byd.diagnosticinfo";
    private static final Pattern STATISTIC_DETAIL = Pattern.compile(
            "^STATISTIC_.*(CELL|VOLT|TEMP|CURRENT|INSULAT|AVAIL)");
    /** Wanted alarms. Their Song Plus ids are unknown, so they are found by name and never guessed. */
    static final List<String> ALARM_NAMES = List.of(
            "GB_LEAKAGE_ALARM", "GB_VOLTAGE_UNBALANCE_ALARM", "GB_WATE_TEMP_ALARM");
    /** The same signals under other spellings, for example POWER_VOLTAGE_UNBALANCED_ALARM_CAN0. */
    static final Pattern ALARM_FIELD = Pattern.compile("LEAKAGE|UNBALANCE|WATER?_TEMP");
    private static final Pattern FAULT_FIELD = Pattern.compile("DTC|FAULT|MALFUNCTION|TROUBLE|FAILURE");
    private static final Pattern DETAIL_GETTER = Pattern.compile(
            "Cell|Volt|Temp|Current(?!Speed)|Insulat|Fault|Malfunction|Dtc|DTC|Health");
    private static final String[][] DETAIL_DEVICES = {
            {BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET},
            {BydTelemetry.POWER, BydTelemetry.POWER_GET},
            {BydTelemetry.VEHICLE_HEALTH, BydTelemetry.VEHICLE_HEALTH_GET},
            {CHARGING, CHARGING_GET},
            {ENERGY, ENERGY_GET},
            {BODYWORK, BODYWORK_GET},
            {"android.hardware.bydauto.sensor.BYDAutoSensorDevice", "android.permission.BYDAUTO_SENSOR_GET"},
            {"android.hardware.bydauto.engine.BYDAutoEngineDevice", "android.permission.BYDAUTO_ENGINE_GET"},
    };

    private static final Set<String> TARGET_SETTERS = Set.of(
            "setAcWindLevel",
            "setAcWindMode",
            "setAcCycleMode",
            "setAcCtrlMode",
            "setAcDefrostState",
            "setAcTemperatureControlMode",
            "setSteeringWheelHeatingState",
            "setChargeStopCapacityState",
            "setChargeStopSwitchState",
            "setSOCTarget",
            "setEnergyFeedback",
            "setEnergyMode",
            "setAllWindowState",
            "setSunroofPosition",
            "setSunroofState",
            "setMirrorFoldState",
            "setAutoExternalRearMirrorFoldState",
            "setWirelessChargingSwitchState",
            "setChildLockState",
            "setPadRotation",
            "setIALBrightness",
            "setIALColor",
            "setIALArea"
    );

    record Entry(String label, BydSdk.State state, String value) {}

    record Report(Map<String, List<Entry>> sections, Map<String, List<String>> setterSignatures) {
        static Report empty() {
            return new Report(Collections.emptyMap(), Collections.emptyMap());
        }
    }

    private BydSdkProbe() {}

    static Report run(Context context) {
        BydSdk sdk = BydSdk.get(context);
        Map<String, List<Entry>> sections = new LinkedHashMap<>();

        // 1. Driving: Gearbox & Speed
        BydSdk.Device gearbox = sdk.device(GEARBOX, GEARBOX_GET);
        BydSdk.Device speed = sdk.device(SPEED, SPEED_GET);
        List<Entry> driving = new ArrayList<>();
        driving.add(call0("Gearbox.getGearboxAutoModeType", gearbox, "getGearboxAutoModeType"));
        driving.add(call0("Gearbox.getGearboxState", gearbox, "getGearboxState"));
        driving.add(call0("Speed.getCurrentSpeed", speed, "getCurrentSpeed"));
        sections.put("Harakat (Gearbox / Speed)", driving);

        // 2. Charging & Consumption
        BydSdk.Device charging = sdk.device(CHARGING, CHARGING_GET);
        BydSdk.Device statistic = sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
        BydSdk.Device instrument = sdk.device(BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET);
        List<Entry> energy = new ArrayList<>();
        energy.add(call0("Charging.getChargingGunState", charging, "getChargingGunState"));
        energy.add(call0("Charging.getChargerWorkState", charging, "getChargerWorkState"));
        energy.add(call0("Charging.getChargingState", charging, "getChargingState"));
        energy.add(call0("Charging.getChargingType", charging, "getChargingType"));
        energy.add(call0("Charging.getChargePower", charging, "getChargePower"));
        energy.add(call0("Charging.getChargingRestTime", charging, "getChargingRestTime"));
        energy.add(call0("Instrument.getExternalChargingPower", instrument, "getExternalChargingPower"));
        energy.add(call0("Statistic.getLastElecConPHMValue", statistic, "getLastElecConPHMValue"));
        energy.add(call0("Statistic.getLast50KmPowerConsume", statistic, "getLast50KmPowerConsume"));
        energy.add(call0("Statistic.getTotalElecConPHMValue", statistic, "getTotalElecConPHMValue"));
        energy.add(call0("Statistic.getTotalElecConValue", statistic, "getTotalElecConValue"));
        energy.add(call0("Statistic.getDrivingTimeValue", statistic, "getDrivingTimeValue"));
        sections.put("Zaryad va sarf (Charging / Statistic)", energy);

        // 3. TPMS (4 wheels: 1=FL, 2=FR, 3=RL, 4=RR)
        BydSdk.Device tyre = sdk.device(TYRE, TYRE_GET);
        List<Entry> tpms = new ArrayList<>();
        tpms.add(callRange("Tyre.getTyrePressureValue(1..4)", tyre, "getTyrePressureValue", 1, 4));
        tpms.add(call1("Tyre.getTyrePressureValueByType(1)", tyre, "getTyrePressureValueByType", 1));
        tpms.add(callRange("Tyre.getTyreTemperature(1..4)", tyre, "getTyreTemperature", 1, 4));
        tpms.add(call1("Tyre.getTyreTemperatureValue(1)", tyre, "getTyreTemperatureValue", 1));
        tpms.add(callRange("Tyre.getTyreAirLeakState(1..4)", tyre, "getTyreAirLeakState", 1, 4));
        tpms.add(call0("Tyre.getTyreSystemState", tyre, "getTyreSystemState"));
        sections.put("Shinalar (TPMS)", tpms);

        // 4. Environment & Bodywork (PM2.5, 12V, Outside Temp, Doors, Windows, Sunroof, Key)
        BydSdk.Device pm25 = sdk.device(PM2P5, PM2P5_GET);
        BydSdk.Device bodywork = sdk.device(BODYWORK, BODYWORK_GET);
        BydSdk.Device ota = sdk.device(OTA, OTA_GET);
        BydSdk.Device ac = sdk.device(BydClimate.AC, BydClimate.AC_GET);
        BydSdk.Device setting = sdk.device(BydClimate.SETTING, BydClimate.SETTING_GET);
        List<Entry> body = new ArrayList<>();
        body.add(call0("PM2p5.getPM2p5Value", pm25, "getPM2p5Value"));
        body.add(call0("Instrument.getOutCarTemperature", instrument, "getOutCarTemperature"));
        body.add(call1("AC.getTemprature(4) (outside)", ac, "getTemprature", 4));
        body.add(call0("Ota.getBatteryPowerVoltage (12V)", ota, "getBatteryPowerVoltage"));
        body.add(call0("Bodywork.getBatteryPowerValue (12V)", bodywork, "getBatteryPowerValue"));
        body.add(call0("Bodywork.getBatteryCapacity", bodywork, "getBatteryCapacity"));
        body.add(call0("Bodywork.getBatteryVoltageLevel", bodywork, "getBatteryVoltageLevel"));
        BydSdk.Device vehicleHealth = sdk.device(BydTelemetry.VEHICLE_HEALTH, BydTelemetry.VEHICLE_HEALTH_GET);
        body.add(call0("VehicleHealth.getBatteryHealthStatus", vehicleHealth, "getBatteryHealthStatus"));
        body.add(call0("Bodywork.getPowerLevel", bodywork, "getPowerLevel"));
        body.add(call0("Statistic.getKeyBatteryLevel", statistic, "getKeyBatteryLevel"));
        body.add(call0("Setting.getKeyPowerLowInd", setting, "getKeyPowerLowInd"));
        body.add(callRange("Bodywork.getDoorState(1..6)", bodywork, "getDoorState", 1, 6));
        body.add(callRange("Bodywork.getWindowOpenPercent(1..4)", bodywork, "getWindowOpenPercent", 1, 4));
        body.add(call0("Bodywork.getSunroofPosition", bodywork, "getSunroofPosition"));
        sections.put("Havo va kuzov (PM2.5 / Bodywork / OTA)", body);

        // 5. Extended Climate & Settings (read-only getters)
        BydSdk.Device energyDev = sdk.device(ENERGY, ENERGY_GET);
        List<Entry> controls = new ArrayList<>();
        controls.add(call0("AC.getAcWindLevel", ac, "getAcWindLevel"));
        controls.add(call0("AC.getAcWindMode", ac, "getAcWindMode"));
        controls.add(call0("AC.getAcCycleMode", ac, "getAcCycleMode"));
        controls.add(call0("AC.getAcCtrlMode", ac, "getAcCtrlMode"));
        controls.add(call0("AC.getAcTemperatureControlMode", ac, "getAcTemperatureControlMode"));
        controls.add(call1("AC.getAcDefrostState(1)", ac, "getAcDefrostState", 1));
        controls.add(call1("AC.getAcDefrostState(2)", ac, "getAcDefrostState", 2));
        controls.add(call0("Setting.getSteeringWheelHeatingState", setting, "getSteeringWheelHeatingState"));
        controls.add(call0("Setting.getChargeStopCapacityState", setting, "getChargeStopCapacityState"));
        controls.add(call0("Setting.getSOCTarget", setting, "getSOCTarget"));
        controls.add(call0("Setting.getEnergyFeedback", setting, "getEnergyFeedback"));
        controls.add(call0("Setting.getAutoExternalRearMirrorState", setting, "getAutoExternalRearMirrorState"));
        controls.add(call0("Setting.getIALBrightness", setting, "getIALBrightness"));
        controls.add(call0("Setting.getIALColor", setting, "getIALColor"));
        controls.add(call0("Energy.getEnergyMode", energyDev, "getEnergyMode"));
        sections.put("Kengaytirilgan Iqlim va Sozlamalar (getterlar)", controls);

        sections.put("Song Plus diagnostika maydonlari", diagnosticFields(sdk));
        sections.put("Nosozliklar (faqat o‘qish)", faults(instrument, gearbox, charging, ota));
        sections.put("Ogohlantirish signallari (nomi bo‘yicha)", alarms(sdk));
        sections.put("BYD tizim holati (ADB)", carStatus());
        sections.put("Batareya tafsilotlari (yacheyka, harorat, kuchlanish)", batteryDetails(sdk, statistic));
        sections.put("Nosozlikka oid maydon nomlari (o‘qilmadi)", faultFields());

        // 6. Reflection-only setter signature discovery (ZERO invocations!)
        Map<String, List<String>> setters = new LinkedHashMap<>();
        inspectSetters("AC", BydClimate.AC, setters);
        inspectSetters("Setting", BydClimate.SETTING, setters);
        inspectSetters("Bodywork", BODYWORK, setters);
        inspectSetters("Charging", CHARGING, setters);
        inspectSetters("Energy", ENERGY, setters);
        inspectSetters("Light", LIGHT, setters);
        inspectGetters("VehicleHealth", BydTelemetry.VEHICLE_HEALTH, setters);

        return new Report(sections, setters);
    }

    /** Looks for cell and pack values whose names differ between firmware versions. Reads only. */
    private static List<Entry> batteryDetails(BydSdk sdk, BydSdk.Device statistic) {
        List<Entry> found = new ArrayList<>();
        featureIds(STATISTIC_DETAIL, "", "$Statistic", "$Instrument").forEach((name, id) -> {
            if (found.size() < MAX_DETAILS) found.add(feature(name, statistic, STATISTIC_DEVICE_TYPE, id));
        });
        for (String[] target : DETAIL_DEVICES) {
            Class<?> type;
            try {
                type = Class.forName(target[0]);
            } catch (ClassNotFoundException | LinkageError missing) {
                continue;
            }
            BydSdk.Device device = sdk.device(target[0], target[1]);
            for (String name : detailGetters(type)) {
                if (found.size() < MAX_DETAILS) found.add(call0(type.getSimpleName() + "." + name, device, name));
            }
        }
        return found;
    }

    /** Numeric getters without arguments; text is skipped because it can identify the car. */
    static Set<String> detailGetters(Class<?> type) {
        Set<String> names = new TreeSet<>();
        for (Method method : type.getMethods()) {
            Class<?> result = method.getReturnType();
            if (result.isArray()) result = result.getComponentType();
            if (method.getParameterCount() == 0 && result.isPrimitive() && result != void.class
                    && method.getName().startsWith("get")
                    && DETAIL_GETTER.matcher(method.getName()).find()) {
                names.add(method.getName());
            }
        }
        return names;
    }

    private static Entry feature(String label, BydSdk.Device device, int type, int id) {
        BydSdk.Reply reply = readFeature(device, type, id);
        return new Entry(label, reply.state(), reply.isOk() ? formatValue(reply.value()) : null);
    }

    private static BydSdk.Reply readFeature(BydSdk.Device device, int type, int id) {
        return device.call("get", new Class<?>[]{int.class, int.class}, type, id);
    }

    private static List<Entry> diagnosticFields(BydSdk sdk) {
        List<Entry> found = new ArrayList<>();
        double high = Double.NaN;
        double low = Double.NaN;
        for (DiagnosticField field : DiagnosticField.ALL) {
            DiagnosticField.Id id = field.resolve();
            BydSdk.Reply reply = field.read(sdk, id.value());
            double raw = reply.asDouble();
            if (field == DiagnosticField.CELL_HIGH) high = field.convert(raw);
            if (field == DiagnosticField.CELL_LOW) low = field.convert(raw);
            String label = field.title() + " · " + field.name() + " 0x" + Integer.toHexString(id.value())
                    + (id.named() ? "" : " (nomi yo‘q, zaxira raqam)");
            found.add(new Entry(label, reply.state(), reply.isOk() ? field.describe(raw) : null));
        }
        String spread = DiagnosticField.cellSpread(high, low);
        found.add(new Entry("Yacheykalar farqi", spread != null ? BydSdk.State.OK : BydSdk.State.NO_DATA, spread));
        return found;
    }

    /** What the car itself reports as faulty. The meaning of each number is not confirmed yet. */
    private static List<Entry> faults(BydSdk.Device instrument, BydSdk.Device gearbox,
                                      BydSdk.Device charging, BydSdk.Device ota) {
        List<Entry> found = new ArrayList<>();
        found.add(call0("Instrument.getABSFaultWarningLight", instrument, "getABSFaultWarningLight"));
        found.add(call0("Instrument.getSRSFaultWarningLight", instrument, "getSRSFaultWarningLight"));
        found.add(call0("Gearbox.getBrakeFluidLevel", gearbox, "getBrakeFluidLevel"));
        found.add(call0("Charging.getChargerFaultState", charging, "getChargerFaultState"));
        found.add(call0("Instrument.getMalfunctionList", instrument, "getMalfunctionList"));
        found.add(call0("Instrument.getMalfunctionInfos", instrument, "getMalfunctionInfos"));
        found.add(call0("Ota.getFaultCodeInfo", ota, "getFaultCodeInfo"));
        return found;
    }

    private static List<Entry> alarms(BydSdk sdk) {
        Map<String, Integer> ids = featureIds(ALARM_FIELD, "", "$Gb", "$Power", "$Instrument", "$Statistic", "$Engine");
        List<Entry> found = new ArrayList<>();
        for (String name : ALARM_NAMES) {
            if (!ids.containsKey(name)) found.add(new Entry(name, BydSdk.State.OK, "bu nom SDK’da yo‘q"));
        }
        ids.forEach((name, id) -> {
            if (found.size() >= MAX_DETAILS) return;
            String label = name + " 0x" + Integer.toHexString(id);
            if (name.startsWith("GB_")) {
                found.add(feature(label, sdk.device(DiagnosticField.GB, DiagnosticField.GB_GET), 1039, id));
            } else if (name.startsWith("POWER_")) {
                found.add(feature(label, sdk.device(BydTelemetry.POWER, BydTelemetry.POWER_GET), 1005, id));
            } else if (name.startsWith("INSTRUMENT_")) {
                found.add(feature(label, sdk.device(BydTelemetry.INSTRUMENT, BydTelemetry.INSTRUMENT_GET), 1007, id));
            } else if (name.startsWith("STATISTIC_")) {
                found.add(feature(label, sdk.device(BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET),
                        STATISTIC_DEVICE_TYPE, id));
            } else {
                found.add(new Entry(label, BydSdk.State.OK, "o‘qilmadi"));
            }
        });
        return found;
    }

    static List<Entry> carStatus() {
        LoopbackAdb.Result result = LoopbackAdb.exec(CAR_STATUS_COMMAND);
        if (result.status() != LoopbackAdb.Status.CONNECTED) {
            return List.of(new Entry("car_status", BydSdk.State.NO_DATA, null));
        }
        return carStatusEntries(result.details());
    }

    static List<Entry> carStatusEntries(String output) {
        List<Entry> found = new ArrayList<>();
        boolean viewer = false;
        for (String line : output.split("\\R")) {
            String text = line.trim();
            if (text.isEmpty()) continue;
            if (text.startsWith("package:")) {
                viewer = true;
                continue;
            }
            int key = text.indexOf("key=");
            int value = text.indexOf(", value=", Math.max(key, 0));
            if (key >= 0 && value > key) {
                found.add(new Entry(text.substring(key + 4, value), BydSdk.State.OK,
                        shorten(text.substring(value + ", value=".length()))));
            } else {
                found.add(new Entry("car_status", BydSdk.State.OK, shorten(text)));
            }
        }
        if (found.isEmpty()) found.add(new Entry("car_status", BydSdk.State.NO_DATA, null));
        found.add(new Entry("com.byd.diagnosticinfo", BydSdk.State.OK, viewer ? "bor" : "yo‘q"));
        return found;
    }

    private static String shorten(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT) + "…";
    }

    /** Names only: they show whether this firmware knows trouble codes at all. */
    private static List<Entry> faultFields() {
        List<Entry> found = new ArrayList<>();
        featureIds(FAULT_FIELD, "", "$Statistic", "$Instrument").forEach((name, id) -> {
            if (found.size() < MAX_DETAILS) {
                found.add(new Entry(name, BydSdk.State.OK, "0x" + Integer.toHexString(id)));
            }
        });
        return found;
    }

    private static Map<String, Integer> featureIds(Pattern wanted, String... groups) {
        Map<String, Integer> ids = new TreeMap<>();
        for (String suffix : groups) {
            try {
                for (Field field : Class.forName("android.hardware.bydauto.BYDAutoFeatureIds" + suffix).getFields()) {
                    if (field.getType() == int.class && Modifier.isStatic(field.getModifiers())
                            && wanted.matcher(field.getName()).find()) {
                        ids.put(field.getName(), field.getInt(null));
                    }
                }
            } catch (ReflectiveOperationException | LinkageError missing) {
                // Not every firmware has the nested classes.
            }
        }
        return ids;
    }

    private static void inspectGetters(String label, String className, Map<String, List<String>> out) {
        Set<String> found = new TreeSet<>();
        try {
            Class<?> type = Class.forName(className);
            for (Method m : type.getMethods()) {
                String name = m.getName();
                if (!name.startsWith("get") || "getClass".equals(name) || "getInstance".equals(name)) continue;
                Class<?>[] params = m.getParameterTypes();
                StringBuilder sig = new StringBuilder(name).append('(');
                for (int i = 0; i < params.length; i++) {
                    if (i > 0) sig.append(", ");
                    sig.append(params[i].getSimpleName());
                }
                sig.append(')');
                found.add(sig.toString());
            }
        } catch (ClassNotFoundException | LinkageError | SecurityException missing) {
            // Class absent on this device.
        }
        if (!found.isEmpty()) out.put(label + " getters", new ArrayList<>(found));
    }

    static File export(Context context, String reportText) {
        logReport(reportText);
        File dir = context.getExternalFilesDir(null);
        if (dir == null) return null;
        File out = new File(dir, EXPORT_FILENAME);
        try {
            Files.write(out.toPath(), reportText.getBytes(StandardCharsets.UTF_8));
            return out;
        } catch (IOException e) {
            Log.w(TAG, "Failed to write probe export", e);
            return null;
        }
    }

    private static void logReport(String text) {
        if (text == null || text.isEmpty()) return;
        Log.i(TAG, "=== BYD SDK PROBE START ===");
        for (String line : text.split("\n", -1)) {
            Log.i(TAG, line);
        }
        Log.i(TAG, "=== BYD SDK PROBE END ===");
    }

    private static Entry call0(String label, BydSdk.Device device, String method) {
        BydSdk.Reply reply = device.call(method);
        return new Entry(label, reply.state(), reply.isOk() ? formatValue(reply.value()) : null);
    }

    private static Entry call1(String label, BydSdk.Device device, String method, int arg) {
        BydSdk.Reply reply = device.call(method, int.class, arg);
        return new Entry(label, reply.state(), reply.isOk() ? formatValue(reply.value()) : null);
    }

    private static Entry callRange(String label, BydSdk.Device device, String method, int from, int to) {
        if (!device.isAvailable()) return new Entry(label, device.state(), null);
        List<String> values = new ArrayList<>();
        BydSdk.State firstFailure = null;
        boolean anyOk = false;
        for (int i = from; i <= to; i++) {
            BydSdk.Reply reply = device.call(method, int.class, i);
            if (reply.isOk()) {
                anyOk = true;
                values.add(formatValue(reply.value()));
            } else {
                if (firstFailure == null) firstFailure = reply.state();
                if (reply.state() == BydSdk.State.METHOD_MISSING
                        || reply.state() == BydSdk.State.SDK_MISSING
                        || reply.state() == BydSdk.State.DENIED) {
                    return new Entry(label, reply.state(), null);
                }
                values.add("—");
            }
        }
        if (anyOk) return new Entry(label, BydSdk.State.OK, "[" + String.join(", ", values) + "]");
        return new Entry(label, firstFailure != null ? firstFailure : BydSdk.State.NO_DATA, null);
    }

    private static void inspectSetters(String label, String className, Map<String, List<String>> out) {
        Set<String> found = new TreeSet<>();
        try {
            Class<?> type = Class.forName(className);
            for (Method m : type.getMethods()) {
                String name = m.getName();
                if (!TARGET_SETTERS.contains(name)) continue;
                Class<?>[] params = m.getParameterTypes();
                StringBuilder sig = new StringBuilder(name).append('(');
                for (int i = 0; i < params.length; i++) {
                    if (i > 0) sig.append(", ");
                    sig.append(params[i].getSimpleName());
                }
                sig.append(')');
                found.add(sig.toString());
            }
        } catch (ClassNotFoundException | LinkageError | SecurityException missing) {
            // Class absent or unreadable on this device; leave empty.
        }
        if (!found.isEmpty()) out.put(label, new ArrayList<>(found));
    }

    static String formatValue(Object value) {
        if (value == null) return "null";
        if (value instanceof Double d) {
            return formatNumber(d);
        }
        if (value instanceof Float f) {
            return formatNumber(f.doubleValue());
        }
        if (value instanceof Number n) {
            return formatNumber(n.doubleValue());
        }
        if (value instanceof int[] arr) return Arrays.toString(arr);
        if (value instanceof long[] arr) return Arrays.toString(arr);
        if (value instanceof double[] arr) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(formatNumber(arr[i]));
            }
            return sb.append(']').toString();
        }
        if (value instanceof float[] arr) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(formatNumber(arr[i]));
            }
            return sb.append(']').toString();
        }
        if (value instanceof boolean[] arr) return Arrays.toString(arr);
        if (value instanceof byte[] arr) return "bytes[" + arr.length + "]";
        Double num = BydSdk.asNumber(value);
        if (num != null) return formatNumber(num);
        return shorten(String.valueOf(value));
    }

    private static String formatNumber(double value) {
        if (!Double.isFinite(value)) return "NaN";
        if (Math.rint(value) == value && Math.abs(value) < 1e12) {
            return Long.toString((long) value);
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.ROOT);
        nf.setGroupingUsed(false);
        nf.setMaximumFractionDigits(3);
        return nf.format(value);
    }
}
