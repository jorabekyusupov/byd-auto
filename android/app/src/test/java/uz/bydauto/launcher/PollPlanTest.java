package uz.bydauto.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;

public class PollPlanTest {
    /** Runs the plan like VehicleTelemetry does, with every group taking {@code readMs}. */
    private static Map<PollPlan.Group, List<Long>> simulate(long readMs, long untilMs) {
        PollPlan plan = new PollPlan();
        Map<PollPlan.Group, List<Long>> starts = new EnumMap<>(PollPlan.Group.class);
        for (PollPlan.Group group : PollPlan.Group.values()) starts.put(group, new ArrayList<>());
        for (long now = 0; now < untilMs; ) {
            PollPlan.Group group = plan.next(now);
            if (group == null) {
                now += plan.delayMs(now);
                continue;
            }
            starts.get(group).add(now);
            plan.finished(group, now, now + readMs);
            now += readMs;
        }
        return starts;
    }

    private static long longestGap(List<Long> starts) {
        long longest = 0;
        for (int i = 1; i < starts.size(); i++) longest = Math.max(longest, starts.get(i) - starts.get(i - 1));
        return longest;
    }

    @Test
    public void firstPassReadsEveryGroupInOrder() {
        PollPlan plan = new PollPlan();
        List<PollPlan.Group> order = new ArrayList<>();
        for (int i = 0; i < PollPlan.Group.values().length; i++) {
            order.add(plan.next(0));
            plan.finished(plan.next(0), 0, 0);
        }
        assertEquals(Arrays.asList(PollPlan.Group.values()), order);
        assertNull(plan.next(0));
        assertEquals(1_000, plan.delayMs(0));
    }

    @Test
    public void motionStaysCloseToOneSecondWhenReadsAreNormal() {
        Map<PollPlan.Group, List<Long>> starts = simulate(100, 60_000);
        assertTrue("gap " + longestGap(starts.get(PollPlan.Group.MOTION)),
                longestGap(starts.get(PollPlan.Group.MOTION)) <= 1_600);
        assertTrue(longestGap(starts.get(PollPlan.Group.MILEAGE)) < 30_000);
    }

    @Test
    public void slowBusStillServesEveryGroup() {
        Map<PollPlan.Group, List<Long>> starts = simulate(1_500, 300_000);
        for (PollPlan.Group group : PollPlan.Group.values()) {
            assertTrue(group + " " + starts.get(group).size(), starts.get(group).size() >= 3);
        }
        assertTrue(starts.get(PollPlan.Group.MOTION).size() > starts.get(PollPlan.Group.COMFORT).size());
    }

    @Test
    public void restartReadsEverythingAgain() {
        PollPlan plan = new PollPlan();
        for (PollPlan.Group group : PollPlan.Group.values()) plan.finished(group, 0, 0);
        assertNull(plan.next(10));
        plan.restart();
        assertEquals(PollPlan.Group.MOTION, plan.next(10));
    }

    @Test
    public void reportCoversOnlyNewReads() {
        PollPlan plan = new PollPlan();
        plan.finished(PollPlan.Group.MOTION, 0, 10);
        plan.finished(PollPlan.Group.MOTION, 1_000, 1_030);
        assertEquals("MOTION n=2 avg=20ms max=30ms;", plan.report());
        assertEquals("", plan.report());
    }

    @Test
    public void hungReadIsPausedAndClearedByCommands() {
        ReadCooldown cooldown = new ReadCooldown();
        assertFalse(cooldown.failed("Ac#a[]", 100, 0));
        assertFalse(cooldown.paused("Ac#a[]", 0));
        assertTrue(cooldown.failed("Ac#a[]", 4_000, 0));
        assertTrue(cooldown.failed("Tyre#b[1]", 4_000, 0));
        assertTrue(cooldown.paused("Ac#a[]", 29_999));
        assertFalse(cooldown.paused("Tyre#b[2]", 1));
        assertFalse(cooldown.paused("Ac#a[]", 30_000));
        assertTrue(cooldown.paused("Tyre#b[1]", 1));
        cooldown.clear();
        assertFalse(cooldown.paused("Tyre#b[1]", 1));
    }

    @Test
    public void statusPartsAreMerged() throws Exception {
        Map<BydVehicleStatus.Part, JSONObject> parts = new EnumMap<>(BydVehicleStatus.Part.class);
        assertEquals("loading", new JSONObject(BydVehicleStatus.merge(parts)).getString("status"));
        parts.put(BydVehicleStatus.Part.CHARGE, new JSONObject().put("chargeLimitSupported", false));
        assertEquals("loading", new JSONObject(BydVehicleStatus.merge(parts)).getString("status"));
        parts.put(BydVehicleStatus.Part.MOTION, new JSONObject().put("gear", "D").put("speedKmh", 42));
        JSONObject merged = new JSONObject(BydVehicleStatus.merge(parts));
        assertEquals("ready", merged.getString("status"));
        assertEquals("D", merged.getString("gear"));
        parts.put(BydVehicleStatus.Part.MOTION, new JSONObject());
        for (BydVehicleStatus.Part part : BydVehicleStatus.Part.values()) parts.putIfAbsent(part, new JSONObject());
        assertEquals("unavailable", new JSONObject(BydVehicleStatus.merge(parts)).getString("status"));
    }

    @Test
    public void doorsReadWithMotionJoinTheBodyValues() throws Exception {
        Map<BydVehicleStatus.Part, JSONObject> parts = new EnumMap<>(BydVehicleStatus.Part.class);
        JSONObject slowBody = new JSONObject().put("sunroofOpen", false);
        parts.put(BydVehicleStatus.Part.BODY, new JSONObject().put("body", slowBody));
        parts.put(BydVehicleStatus.Part.MOTION, new JSONObject().put("speedKmh", 0).put("doors", new JSONObject()
                .put("doorsClosed", false).put("doorParts", new JSONObject().put("bonnet", true))));
        JSONObject body = new JSONObject(BydVehicleStatus.merge(parts)).getJSONObject("body");
        assertFalse(body.getBoolean("sunroofOpen"));
        assertFalse(body.getBoolean("doorsClosed"));
        assertTrue(body.getJSONObject("doorParts").getBoolean("bonnet"));
        assertFalse(new JSONObject(BydVehicleStatus.merge(parts)).has("doors"));

        // When the doors stop answering they must not stay open in the next snapshot.
        parts.put(BydVehicleStatus.Part.MOTION, new JSONObject().put("speedKmh", 0));
        body = new JSONObject(BydVehicleStatus.merge(parts)).getJSONObject("body");
        assertFalse(body.has("doorsClosed"));
        assertFalse(slowBody.has("doorsClosed"));
    }
}
