package org.overengineer.bettacraft.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.compat.info.InfoLines;

/**
 * M69.5 point 12: the rules of every overlay (Jade, WTHIT, The One Probe build the same lines from {@link InfoLines}), as an expected
 * list per kind of block and animal, without a client: the short view has no amount of water or energy (those are the sneak view's,
 * as our own lines), the sneak view has them when the data has them, the sneak hint is there exactly when sneaking shows more.
 */
class OverlayRulesTest {
    /** Keys that are amounts of water or energy: never unsneaked. */
    private static final Set<String> AMOUNTS = Set.of("jade.bettacraft.tank.volume", "jade.bettacraft.energy", "jade.bettacraft.fluid",
            "jade.bettacraft.store", "jade.bettacraft.culture.water", "jade.bettacraft.tank.power");

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(c -> c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString()).toList();
    }

    private static CompoundTag fluids(long n, long cap) {
        CompoundTag d = new CompoundTag();
        ListTag l = new ListTag();
        CompoundTag w = new CompoundTag();
        w.putString("fluid", "block.minecraft.water");
        w.putLong("n", n);
        w.putLong("cap", cap);
        l.add(w);
        d.put("dev_fluids", l);
        return d;
    }

    private static CompoundTag energy(CompoundTag d, long fe, long cap) {
        d.putLong("dev_fe", fe);
        d.putLong("dev_fe_cap", cap);
        return d;
    }

    private static CompoundTag cabinet(boolean filter) {
        CompoundTag d = new CompoundTag();
        d.putBoolean("has_filter", filter);
        d.putInt("heaters", 1);
        d.putInt("storage", 24);
        d.putBoolean("attached", true);
        d.putString("tank", "Riff");
        d.putInt("spring", 40);
        d.putBoolean("spring_store", true);
        d.putString("spring_hours", "3.0");
        d.putLong("store_fe", 300000);
        d.putLong("store_cap", 720000);
        return d;
    }

    private static CompoundTag culture() {
        CompoundTag d = new CompoundTag();
        d.putBoolean("artemia", false);
        d.putInt("water", 500);
        d.putInt("uses", 2);
        d.putFloat("progress", 0.4F);
        return d;
    }

    private static CompoundTag springDevice() {
        CompoundTag d = energy(new CompoundTag(), 50, 1000);
        d.putInt("spring", 70);
        d.putString("spring_hours", "12.0");
        return d;
    }

    /** The lines of one kind of block: the short view with the sneak hint as the overlays build it, or the sneak view. */
    private static List<Component> view(BiFunction<CompoundTag, Boolean, List<Component>> lines, CompoundTag d, boolean details) {
        return details ? lines.apply(d, true) : InfoLines.withHint(lines.apply(d, false), lines.apply(d, true));
    }

    private static List<Component> deviceView(CompoundTag d, boolean details) {
        List<Component> out = new java.util.ArrayList<>(d.contains("has_filter") ? InfoLines.filter(d, details) : InfoLines.spring(d, details));
        out.addAll(InfoLines.culture(d, details));
        out.addAll(InfoLines.device(d, details));
        return out;
    }

    /** The expected list: per block kind, the keys of the short view and of the sneak view. */
    private static final Map<String, CompoundTag> BLOCKS = Map.of(
            "cabinet with filter", cabinet(true),
            "cabinet without filter", cabinet(false),
            "culture tub", culture(),
            "reservoir", fluids(6000, 16000),
            "pump with energy and spring", springDevice(),
            "monitor (energy only)", energy(new CompoundTag(), 0, 2000));

    @Test
    void shortViewHasNoAmounts() {
        for (var e : BLOCKS.entrySet()) {
            List<String> plain = keys(view(OverlayRulesTest::deviceView, e.getValue(), false));
            for (String k : plain) assertFalse(AMOUNTS.contains(k), e.getKey() + ": an amount unsneaked: " + plain);
        }
    }

    @Test
    void sneakViewHasTheAmounts() {
        assertTrue(keys(view(OverlayRulesTest::deviceView, BLOCKS.get("reservoir"), true)).contains("jade.bettacraft.fluid"));
        assertTrue(keys(view(OverlayRulesTest::deviceView, BLOCKS.get("pump with energy and spring"), true)).contains("jade.bettacraft.energy"));
        assertTrue(keys(view(OverlayRulesTest::deviceView, BLOCKS.get("monitor (energy only)"), true)).contains("jade.bettacraft.energy"));
        assertTrue(keys(view(OverlayRulesTest::deviceView, BLOCKS.get("culture tub"), true)).contains("jade.bettacraft.culture.water"));
        assertTrue(keys(view(OverlayRulesTest::deviceView, BLOCKS.get("cabinet with filter"), true)).contains("jade.bettacraft.store"));
    }

    @Test
    void sneakHintExactlyWhenSneakingShowsMore() {
        for (var e : BLOCKS.entrySet()) {
            List<Component> plain = view(OverlayRulesTest::deviceView, e.getValue(), false);
            List<Component> details = view(OverlayRulesTest::deviceView, e.getValue(), true);
            boolean hint = keys(plain).contains("jade.bettacraft.sneak");
            assertTrue(hint, e.getKey() + ": sneaking shows more, the hint is missing: " + keys(plain));
            assertFalse(keys(details).contains("jade.bettacraft.sneak"), e.getKey() + ": no hint while sneaking");
        }
        // nothing more while sneaking: no hint (a cabinet without a spring and a store)
        CompoundTag plainCab = new CompoundTag();
        plainCab.putBoolean("has_filter", false);
        plainCab.putInt("storage", 3);
        assertFalse(keys(view(OverlayRulesTest::deviceView, plainCab, false)).contains("jade.bettacraft.sneak"));
    }

    @Test
    void cabinetShowsItsFilterAndTank() {
        assertEquals(List.of("jade.bettacraft.cabinet.filter", "jade.bettacraft.cabinet.storage", "jade.bettacraft.store_short", "jade.bettacraft.filter.tank",
                "jade.bettacraft.sneak"), keys(view(OverlayRulesTest::deviceView, cabinet(true), false)));
        // M79.5: a cabinet's heaters work without a filter: then they get their own line
        assertEquals(List.of("jade.bettacraft.cabinet.no_filter", "jade.bettacraft.filter.heaters", "jade.bettacraft.cabinet.storage", "jade.bettacraft.store_short",
                "jade.bettacraft.sneak"), keys(view(OverlayRulesTest::deviceView, cabinet(false), false)));
        // M79.6: the group's heater places (2 per external filter): their own line after the filter
        CompoundTag places = cabinet(true);
        places.putInt("heater_places", 2);
        places.putInt("heaters_in", 1);
        assertEquals(List.of("jade.bettacraft.cabinet.filter", "jade.bettacraft.cabinet.heater_places", "jade.bettacraft.cabinet.storage", "jade.bettacraft.store_short",
                "jade.bettacraft.filter.tank", "jade.bettacraft.sneak"), keys(view(OverlayRulesTest::deviceView, places, false)));
        CompoundTag empty = cabinet(false);
        empty.putInt("heaters", 0);
        assertEquals(List.of("jade.bettacraft.cabinet.no_filter", "jade.bettacraft.cabinet.storage", "jade.bettacraft.store_short", "jade.bettacraft.sneak"),
                keys(view(OverlayRulesTest::deviceView, empty, false)));
    }

    /** M69.5 point 13: a device that stands still for lack of power says so, sneaking or not; a running one does not. */
    @Test
    void noPowerLine() {
        CompoundTag d = springDevice();
        d.putBoolean("no_power", true);
        assertTrue(keys(view(OverlayRulesTest::deviceView, d, false)).contains("jade.bettacraft.device.no_power"), "unsneaked");
        assertTrue(keys(view(OverlayRulesTest::deviceView, d, true)).contains("jade.bettacraft.device.no_power"), "sneaking");
        assertFalse(keys(view(OverlayRulesTest::deviceView, springDevice(), false)).contains("jade.bettacraft.device.no_power"), "running");
        // a light on a tank without power: only that line, and no sneak hint (sneaking shows nothing more)
        CompoundTag light = new CompoundTag();
        light.putBoolean("no_power", true);
        assertEquals(List.of("jade.bettacraft.device.no_power"), keys(view(OverlayRulesTest::deviceView, light, false)));
        // an attached filter without power: its own line, the filter's
        CompoundTag cab = cabinet(true);
        cab.putBoolean("unpowered", true);
        assertTrue(keys(view(OverlayRulesTest::deviceView, cab, false)).contains("jade.bettacraft.no_power"));
    }

    /** M69.5 point 14: the drive adapter shows what Create's goggles show, sneaking or not (no tank, charging). */
    @Test
    void driveAdapterLine() {
        CompoundTag d = new CompoundTag();
        d.putInt("adapter_state", 0);
        d.putInt("adapter_fe", 0);
        assertEquals(List.of("goggles.bettacraft.drive_adapter.no_tank"), keys(InfoLines.adapter(d)));
        d.putInt("adapter_state", 2);
        d.putInt("adapter_fe", 256);
        assertEquals(List.of("goggles.bettacraft.drive_adapter.charging"), keys(InfoLines.adapter(d)));
        assertTrue(InfoLines.adapter(new CompoundTag()).isEmpty(), "nothing on other blocks");
    }

    @Test
    void animalLines() {
        CompoundTag a = new CompoundTag();
        a.putString("sex", "female");
        a.putString("stage", "adult");
        a.putFloat("health", 0.9F);
        a.putBoolean("in_tank", true);
        a.putString("tank", "");
        a.putString("kind", "aquarium");
        assertEquals(List.of("gui.bettacraft.fish.sex_stage", "jade.bettacraft.animal.health", "jade.bettacraft.sneak"), keys(InfoLines.animal(a, false)));
        assertEquals(List.of("gui.bettacraft.fish.sex_stage", "jade.bettacraft.animal.health", "jade.bettacraft.animal.tank"), keys(InfoLines.animal(a, true)));
        // a wild one: no health line, nothing more while sneaking
        CompoundTag w = new CompoundTag();
        w.putString("sex", "male");
        w.putString("stage", "juvenile");
        assertEquals(InfoLines.animal(w, false), InfoLines.animal(w, true));
    }
}
