package org.overengineer.bettacraft.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.compat.info.InfoLines;

/**
 * M64: the tank overlay (Jade, The One Probe, WTHIT): the title is the tank's name (or its kind), the short view has only the
 * terrarium air and the water quality (and the sneak hint), a terrarium shows no water line at all.
 */
class TankOverlayLinesTest {
    private static CompoundTag tank(String kind, String name, long water) {
        CompoundTag d = new CompoundTag();
        d.putString("name", name);
        d.putString("kind", kind);
        d.putFloat("temp", 25F);
        d.putLong("water", water);
        d.putLong("cap", 8000);
        d.putInt("count", 2);
        d.putInt("adults", 2);
        d.putString("nest", "none");
        d.putFloat("quality", 0.9F);
        d.putString("quality_state", "good");
        d.putDouble("evaporation", 12.0);
        if (!kind.equals("aquarium")) {
            d.putString("terra_mode", "gui.bettacraft.terrarium.mode." + kind);
            d.putFloat("air", 27F);
            d.putFloat("rh", 70F);
            d.putFloat("uv", 1.5F);
            d.putFloat("bask", 32F);
            d.putFloat("land", 0.5F);
        }
        return d;
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(c -> c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString()).toList();
    }

    @Test
    void titleIsTheNameOrTheKind() {
        // M66: the water quality is in the title line: "Living room – 90 % (good)"
        assertTrue(InfoLines.tankTitle(tank("aquarium", "Living room", 8000)).getString().startsWith("Living room – "));
        assertEquals("Living room", InfoLines.tankTitle(tank("aquarium", "Living room", 0)).getString());
        Component t = InfoLines.tankTitle(tank("terrarium", "", 0));
        assertEquals("gui.bettacraft.terrarium.mode.terrarium", ((TranslatableContents) t.getContents()).getKey());
    }

    @Test
    void shortViewHasOnlyAirAndWaterQuality() {
        assertEquals(List.of("jade.bettacraft.sneak"), keys(InfoLines.tank(tank("aquarium", "A", 8000), false)));
        assertEquals(List.of("jade.bettacraft.tank.air", "jade.bettacraft.sneak"),
                keys(InfoLines.tank(tank("paludarium", "P", 4000), false)));
        // a terrarium: the air, no water quality (its water is a dish)
        assertEquals(List.of("jade.bettacraft.tank.air", "jade.bettacraft.sneak"), keys(InfoLines.tank(tank("terrarium", "T", 500), false)));
        // warnings: their number in the hint
        CompoundTag w = tank("aquarium", "A", 8000);
        ListTag warn = new ListTag();
        warn.add(StringTag.valueOf("crowded"));
        w.put("warnings", warn);
        assertEquals("jade.bettacraft.sneak_warnings", keys(InfoLines.tank(w, false)).getLast());
    }

    @Test
    void terrariumHasNoWaterLine() {
        List<String> t = keys(InfoLines.tank(tank("terrarium", "T", 500), true));
        assertFalse(t.contains("jade.bettacraft.tank.water"), "no water line for a terrarium: " + t);
        assertFalse(t.contains("jade.bettacraft.tank.quality"), t.toString());
        assertEquals("T", InfoLines.tankTitle(tank("terrarium", "T", 500)).getString());
        assertTrue(t.contains("gui.bettacraft.terrarium.mode.terrarium"), "the kind in the details: " + t);
        List<String> a = keys(InfoLines.tank(tank("aquarium", "A", 8000), true));
        assertTrue(a.contains("jade.bettacraft.tank.water") && a.contains("jade.bettacraft.tank.evaporation") && a.contains("jade.bettacraft.tank.animals"), a.toString());
        assertFalse(a.contains("jade.bettacraft.sneak"), a.toString());
    }

    /** M69.5: the amount of water is our own line, only while sneaking (the other mods' fluid bars are hidden). */
    @Test
    void waterAmountOnlyWhileSneaking() {
        assertTrue(keys(InfoLines.tank(tank("aquarium", "A", 8000), true)).contains("jade.bettacraft.tank.volume"));
        assertFalse(keys(InfoLines.tank(tank("aquarium", "A", 8000), false)).contains("jade.bettacraft.tank.volume"));
        assertFalse(keys(InfoLines.tank(tank("terrarium", "A", 0), true)).contains("jade.bettacraft.tank.volume"));
    }

    /**
     * M69.5 point 9: the amounts of energy and water are our own lines and only while sneaking, in every overlay (the other mods'
     * energy and fluid bars are hidden on our blocks): the tank's store and water, the store of a cabinet or external filter as
     * a share without sneaking, a reservoir's water.
     */
    @Test
    void energyAndWaterOnlyWhileSneaking() {
        CompoundTag t = tank("aquarium", "A", 8000);
        t.putLong("store_fe", 1200);
        t.putLong("store_cap", 4000);
        List<String> sneaking = keys(InfoLines.tank(t, true)), plain = keys(InfoLines.tank(t, false));
        assertTrue(sneaking.contains("jade.bettacraft.energy") && sneaking.contains("jade.bettacraft.tank.volume"), sneaking.toString());
        assertFalse(plain.contains("jade.bettacraft.energy") || plain.contains("jade.bettacraft.tank.volume"), plain.toString());
        // the power line of a tank whose devices need power says the same: no second energy line
        t.putLong("power", 1200);
        t.putLong("power_cap", 4000);
        List<String> powered = keys(InfoLines.tank(t, true));
        assertTrue(powered.contains("jade.bettacraft.tank.power") && !powered.contains("jade.bettacraft.energy"), powered.toString());

        CompoundTag store = new CompoundTag();
        store.putInt("spring", 30);
        store.putBoolean("spring_store", true);
        store.putString("spring_hours", "2.0");
        store.putLong("store_fe", 1200);
        store.putLong("store_cap", 4000);
        assertEquals(List.of("jade.bettacraft.store_short"), keys(InfoLines.spring(store, false)));
        assertEquals(List.of("jade.bettacraft.store"), keys(InfoLines.spring(store, true)));

        // M69.5: a device's own stores (the reservoir's water, a pump's energy): only while sneaking
        CompoundTag reservoir = new CompoundTag();
        net.minecraft.nbt.ListTag fl = new net.minecraft.nbt.ListTag();
        CompoundTag water = new CompoundTag();
        water.putString("fluid", "block.minecraft.water");
        water.putLong("n", 6000);
        water.putLong("cap", 16000);
        fl.add(water);
        reservoir.put("dev_fluids", fl);
        reservoir.putLong("dev_fe", 10);
        reservoir.putLong("dev_fe_cap", 100);
        assertTrue(keys(InfoLines.device(reservoir, false)).isEmpty());
        assertEquals(List.of("jade.bettacraft.energy", "jade.bettacraft.fluid"), keys(InfoLines.device(reservoir, true)));
    }
}
