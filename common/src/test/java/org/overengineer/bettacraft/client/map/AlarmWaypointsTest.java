package org.overengineer.bettacraft.client.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.network.AlarmWaypointPayload;

/**
 * M76 (N9): an alarm waypoint the map mod did not take when it came (its map not ready yet, e.g. right at the login) is put in again
 * by the once-a-second tick, and only once it is there it is not asked again.
 */
class AlarmWaypointsTest {
    /** A map mod that refuses waypoints until it is ready. */
    private static final class LateMap implements MapWaypoints {
        boolean ready;
        int adds;
        final Map<UUID, BlockPos> shown = new HashMap<>();

        @Override
        public String id() {
            return "xaero";
        }

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public boolean add(UUID tank, net.minecraft.resources.Identifier dimension, BlockPos pos, String label) {
            adds++;
            if (!ready) return false;
            shown.put(tank, pos);
            return true;
        }

        @Override
        public void remove(UUID tank) {
            shown.remove(tank);
        }
    }

    @AfterEach
    void back() {
        AlarmWaypoints.mapsForTest(null);
    }

    private static void second() {
        for (int i = 0; i < 20; i++) AlarmWaypoints.tick();
    }

    @Test
    void aWaypointTheMapDidNotTakeIsPutInLater() {
        LateMap map = new LateMap();
        AlarmWaypoints.mapsForTest(List.of(map));
        second(); // the switches are noted once
        UUID tank = UUID.nameUUIDFromBytes("m76-n9".getBytes());
        BlockPos pos = new BlockPos(10, 64, -3);
        AlarmWaypoints.accept(new AlarmWaypointPayload(tank, true, net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), pos, "Reef", "temperature"));
        assertEquals(Set.of(), AlarmWaypoints.shownIn(tank), "the map was not ready: not shown");
        second();
        assertEquals(Set.of(), AlarmWaypoints.shownIn(tank), "still not ready");
        int tries = map.adds;
        assertTrue(tries >= 2, "asked again: " + tries);
        map.ready = true;
        second();
        assertEquals(Set.of("xaero"), AlarmWaypoints.shownIn(tank), "shown once the map is ready");
        assertEquals(pos, map.shown.get(tank));
        int after = map.adds;
        second();
        second();
        assertEquals(after, map.adds, "not asked again once it is there");
        AlarmWaypoints.accept(new AlarmWaypointPayload(tank, false, net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), pos, "Reef", "temperature"));
        assertTrue(map.shown.isEmpty() && AlarmWaypoints.shownIn(tank).isEmpty(), "the alarm cleared: gone");
        second();
        assertEquals(after, map.adds, "a cleared alarm is not put in again");
    }
    /**
     * M80.3 (F12, F13): a waypoint whose open alarms change is put into the map again (its label names the alarms still open); the
     * food tile of a monitor says that the feeder is nearly empty, not that the fish are hungry.
     */
    @Test
    void theLabelFollowsTheOpenAlarms() {
        LateMap map = new LateMap();
        map.ready = true;
        AlarmWaypoints.mapsForTest(List.of(map));
        second();
        UUID tank = UUID.nameUUIDFromBytes("m80.3-label".getBytes());
        BlockPos pos = new BlockPos(1, 2, 3);
        var dim = net.minecraft.resources.Identifier.withDefaultNamespace("overworld");
        AlarmWaypoints.accept(new AlarmWaypointPayload(tank, true, dim, pos, "Reef", "aquarist:warning.water_low,aquarist:warning.hungry"));
        int adds = map.adds;
        AlarmWaypoints.accept(new AlarmWaypointPayload(tank, true, dim, pos, "Reef", "aquarist:warning.water_low,aquarist:warning.hungry"));
        assertEquals(adds, map.adds, "the same alarms: not put in again");
        AlarmWaypoints.accept(new AlarmWaypointPayload(tank, true, dim, pos, "Reef", "aquarist:warning.water_low"));
        assertEquals(adds + 1, map.adds, "one alarm cleared: put in again with the new label");
        assertEquals(Set.of("xaero"), AlarmWaypoints.shownIn(tank));
        var food = AlarmWaypoints.value("food").getContents();
        assertTrue(food instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("waypoint.bettacraft.alarm.feeder_low"),
                "the feeder alarm: " + food);
        var hungry = AlarmWaypoints.value("aquarist:warning.hungry").getContents();
        assertTrue(hungry instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("aquarist.bettacraft.warning.hungry"),
                "a warning of the aquarist: " + hungry);
        AlarmWaypoints.accept(new AlarmWaypointPayload(tank, false, dim, pos, "Reef", "aquarist:warning.water_low"));
        assertTrue(map.shown.isEmpty());
    }
}
