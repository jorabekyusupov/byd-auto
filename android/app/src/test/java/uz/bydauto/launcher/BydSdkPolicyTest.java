package uz.bydauto.launcher;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class BydSdkPolicyTest {
    private static final Class<?>[] ONE_INT = {int.class};
    private static final Class<?>[] TWO_INTS = {int.class, int.class};
    private static final Class<?>[] THREE_INTS = {int.class, int.class, int.class};
    private static final String BODYWORK = BydSdkProbe.BODYWORK;

    @Test
    public void gettersOnBydDevicesAreAllowed() {
        assertNull(BydSdkPolicy.check(BydTelemetry.STATISTIC, "getElecPercentageValue", null, null, false));
        assertNull(BydSdkPolicy.check(BydTelemetry.STATISTIC, "get", THREE_INTS, null, false));
    }

    @Test
    public void nonBydClassesAreRefused() {
        assertNotNull(BydSdkPolicy.check("java.lang.Runtime", "getRuntime", null, null, false));
        assertNotNull(BydSdkPolicy.check("android.hardware.bydauto.Foo$Bar", "getX", null, null, false));
    }

    @Test
    public void setterSentAsReadIsRefused() {
        assertNotNull(BydSdkPolicy.check(BydClimate.AC, "setAcWindLevel", TWO_INTS,
                new Object[]{0, 2}, false));
    }

    @Test
    public void unrelatedSettersAreRefused() {
        assertNotNull(BydSdkPolicy.check(BODYWORK, "setChildLockState", ONE_INT, new Object[]{1}, true));
        assertNotNull(BydSdkPolicy.check(BODYWORK, "setAllWindowState", ONE_INT, new Object[]{1}, true));
    }

    @Test
    public void launcherSettersAreAllowedInRange() {
        assertNull(BydSdkPolicy.check(BydClimate.AC, "setAcWindLevel", TWO_INTS, new Object[]{0, 7}, true));
        assertNull(BydSdkPolicy.check(BydClimate.SETTING, "setSeatHeatingState", TWO_INTS,
                new Object[]{2, 3}, true));
        assertNull(BydSdkPolicy.check(BydClimate.SETTING, "setEnergyFeedback", ONE_INT, new Object[]{2}, true));
        assertNull(BydSdkPolicy.check(BydSdkProbe.CHARGING, "setChargeStopCapacityState", ONE_INT,
                new Object[]{80}, true));
    }

    @Test
    public void outOfRangeArgumentsAreRefused() {
        assertNotNull(BydSdkPolicy.check(BydClimate.AC, "setAcWindLevel", TWO_INTS, new Object[]{0, 8}, true));
        assertNotNull(BydSdkPolicy.check(BydClimate.SETTING, "setSeatHeatingState", TWO_INTS,
                new Object[]{3, 2}, true));
        assertNotNull(BydSdkPolicy.check(BydSdkProbe.CHARGING, "setChargeStopCapacityState", ONE_INT,
                new Object[]{20}, true));
    }

    @Test
    public void genericSetOnlyForKnownFeatureIds() {
        int windLevel = BydClimate.resolveAcFeatureId("AC_WIND_LEVEL_SET", 0x1DE0000C);
        assertNull(BydSdkPolicy.check(BydClimate.AC, "set", THREE_INTS, new Object[]{1000, windLevel, 3}, true));
        assertNotNull(BydSdkPolicy.check(BydClimate.AC, "set", THREE_INTS, new Object[]{1000, 12345, 1}, true));
        // The old defrost "toggle 2" encoding is gone.
        int frontDefrost = BydClimate.resolveAcFeatureId("AC_DEFROST_FRONT_SET", 501219362);
        assertNull(BydSdkPolicy.check(BydClimate.AC, "set", THREE_INTS, new Object[]{1000, frontDefrost, 1}, true));
    }
}
