package org.overengineer.bettacraft.compat.info;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaTooltip;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.genetics.GenotypeText;
import org.overengineer.bettacraft.tank.TankCare;

/**
 * Text lines of the info overlays (PLAN 10, OFFEN 33), built from the tags of {@link InfoData}. Only vanilla
 * components, so the same lines work on the client (Jade, WTHIT) and on the server (The One Probe sends them).
 * {@code details} = sneaking (Jade/WTHIT) or the extended probe mode (The One Probe, sneaking by default).
 */
public final class InfoLines {
    private InfoLines() {}

    private static String f1(float f) {
        return String.format(Locale.ROOT, "%.1f", f);
    }

    private static Component pct(float f) {
        int p = Math.round(f * 100);
        return Component.literal(p + "%").withStyle(p > 50 ? ChatFormatting.GREEN : p > 25 ? ChatFormatting.GOLD : ChatFormatting.RED);
    }

    /**
     * M11: "Glass: Light Blue Stained Glass (textured)" - the localized name of the glass block (the id for glass of a
     * removed mod) and the style. Used by the overlays and the water tab of the tank menu.
     */
    public static Component glassLine(String glassId, String style) {
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(glassId);
        Component name;
        if (id != null && net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id)) {
            name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id).getName();
        } else {
            name = Component.literal(glassId);
        }
        Component st = Component.translatable(org.overengineer.bettacraft.tank.TankStyle.byId(style).key());
        return Component.translatable("jade.bettacraft.tank.glass", name.copy().withStyle(ChatFormatting.AQUA), st);
    }

    /**
     * M64: the first line of the tank's overlay (instead of the block name "Tank"): the tank's name, or for a tank without one
     * its kind (aquarium, paludarium, terrarium).
     */
    public static Component tankTitle(CompoundTag d) {
        if (d == null || d.isEmpty()) return null;
        String name = d.getString("name");
        Component base;
        if (!name.isEmpty()) base = Component.literal(name);
        else {
            String kind = d.getString("kind");
            base = Component.translatable("gui.bettacraft.terrarium.mode." + (kind.isEmpty() ? "aquarium" : kind));
        }
        // M66: the water quality in the same line: "Black Orchid - 97 % (clean)"
        if (!hasQuality(d)) return base;
        String st = d.getString("quality_state");
        ChatFormatting col = "bad".equals(st) ? ChatFormatting.RED : "poor".equals(st) ? ChatFormatting.GOLD : ChatFormatting.GREEN;
        return Component.empty().append(base).append(Component.literal(" – ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("jade.bettacraft.tank.title_quality", Math.round(d.getFloat("quality") * 100),
                        Component.translatable("gui.bettacraft.water.state." + st).withStyle(col)));
    }

    /** M66: whether the title carries the water quality (a tank with water that is no terrarium). */
    private static boolean hasQuality(CompoundTag d) {
        return d.contains("quality") && !"terrarium".equals(d.getString("kind")) && d.getLong("water") > 0;
    }

    /**
     * Tank (the title comes from {@link #tankTitle}). M64: without {@code details} only what a keeper looks at all the time:
     * the air of a terrarium or paludarium and the water quality of a tank with water (not of a terrarium: its water is a
     * dish), and a hint that sneaking shows the rest (with the number of warnings). With {@code details} everything: glass,
     * water (not for a terrarium), climate details, animals, nest, filters, tankmates, small animals, salt, algae, floating
     * plants, evaporation, power, warnings and the list of animals with their health.
     */
    public static List<Component> tank(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || d.isEmpty()) return out;
        boolean terrarium = "terrarium".equals(d.getString("kind"));
        // M31: the air of a terrarium / paludarium (always; the kind is the title of an unnamed tank, else in the details)
        if (d.contains("air")) {
            out.add(Component.translatable("jade.bettacraft.tank.air", f1(d.getFloat("air")), Math.round(d.getFloat("rh")), f1(d.getFloat("uv")))
                    .withStyle(ChatFormatting.GREEN));
        }
        // M9: the water quality moved into the title (M66, see tankTitle)
        ListTag warn = d.getList("warnings", Tag.TAG_STRING);
        ListTag fw = d.getList("filter_warn", Tag.TAG_STRING);
        if (!details) {
            // M69.5 point 13: devices of the tank stand still for lack of power
            if (d.getBoolean("unpowered")) out.add(Component.translatable("jade.bettacraft.device.no_power").withStyle(ChatFormatting.RED));
            int n = warn.size() + fw.size();
            out.add(n > 0 ? Component.translatable("jade.bettacraft.sneak_warnings", n).withStyle(ChatFormatting.GOLD)
                    : Component.translatable("jade.bettacraft.sneak").withStyle(ChatFormatting.DARK_GRAY));
            return out;
        }
        if (d.contains("glass")) out.add(glassLine(d.getString("glass"), d.getString("style")));
        if (!terrarium) out.add(Component.translatable("jade.bettacraft.tank.water", f1(d.getFloat("temp"))));
        // M69.5: the other mods' fluid bars are hidden (M66); the amount of water is our own line, only while sneaking
        if (!terrarium && d.getLong("cap") > 0) out.add(Component.translatable("jade.bettacraft.tank.volume", String.format(java.util.Locale.ROOT, "%,d", d.getLong("water")),
                String.format(java.util.Locale.ROOT, "%,d", d.getLong("cap"))));
        if (d.contains("terra_mode")) {
            Component mode = Component.translatable(d.getString("terra_mode"));
            if (d.getBoolean("terra_fixed")) mode = Component.translatable("jade.bettacraft.tank.mode_fixed", mode); // M33.1
            out.add(mode.copy().withStyle(ChatFormatting.GREEN));
        }
        if (d.contains("air")) out.add(Component.translatable("jade.bettacraft.tank.climate_detail", f1(d.getFloat("bask")), Math.round(d.getFloat("land") * 100))
                .withStyle(ChatFormatting.GRAY));
        MutableComponent animals = Component.translatable("jade.bettacraft.tank.animals", d.getInt("count"), d.getInt("adults"));
        if (d.getBoolean("crowded")) animals.append(" ").append(Component.translatable("gui.bettacraft.tank.crowded").withStyle(ChatFormatting.RED));
        out.add(animals);
        String nest = d.getString("nest");
        if (!"none".equals(nest) && !nest.isEmpty()) {
            out.add(Component.translatable("jade.bettacraft.tank.nest", Component.translatable("jade.bettacraft.nest." + nest, d.getInt("eggs"))));
        }
        if (d.getInt("filters_out") + d.getInt("filters_in") > 0) {
            out.add(Component.translatable("jade.bettacraft.tank.filters", d.getInt("filters_out"), d.getInt("filters_in")));
        }
        // M19: tankmates by species, their clutches and the breeding box
        ListTag tm = d.getList("tankmates", Tag.TAG_COMPOUND);
        if (!tm.isEmpty()) {
            MutableComponent list = Component.empty();
            for (int i = 0; i < Math.min(3, tm.size()); i++) {
                if (i > 0) list.append(", ");
                list.append(tm.getCompound(i).getInt("n") + " ").append(Component.translatable(tm.getCompound(i).getString("k")));
            }
            if (tm.size() > 3) list.append(", …");
            out.add(Component.translatable("jade.bettacraft.tank.tankmates", list).withStyle(ChatFormatting.AQUA));
        }
        if (d.getInt("tm_eggs") > 0) out.add(Component.translatable("jade.bettacraft.tank.tm_eggs", d.getInt("tm_eggs")).withStyle(ChatFormatting.YELLOW));
        if (d.getInt("tm_box") >= 0 && d.contains("tm_box")) {
            out.add(Component.translatable("jade.bettacraft.tank.tm_box", d.getInt("tm_box")).withStyle(ChatFormatting.GRAY));
        }
        // M14: shrimp, crayfish, snails and the algae
        int[] cr = d.getIntArray("critters");
        if (cr.length == 4 && cr[0] + cr[1] + cr[2] > 0) {
            MutableComponent l = Component.translatable("jade.bettacraft.tank.critters", cr[0], cr[1], cr[2]);
            if (cr[3] > 0) l.append(" ").append(Component.translatable("jade.bettacraft.tank.critters_young", cr[3]));
            out.add(l.withStyle(ChatFormatting.GOLD));
            out.add(Component.translatable("jade.bettacraft.tank.stocking", f1(d.getFloat("stock"))).withStyle(ChatFormatting.GRAY));
        }
        // M20: salt water
        if (d.getFloat("salinity") >= org.overengineer.bettacraft.tank.Salinity.BRACKISH_FROM) {
            var kind = org.overengineer.bettacraft.tank.Salinity.kind(d.getFloat("salinity"));
            out.add(Component.translatable("jade.bettacraft.tank.salinity", String.format(java.util.Locale.ROOT, "%.1f", d.getFloat("salinity")),
                    Component.translatable("gui.bettacraft.reef.kind." + kind.name().toLowerCase(java.util.Locale.ROOT)), Math.round(d.getFloat("calcium")))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (d.getFloat("algae") >= 0.1F) {
            out.add(Component.translatable("jade.bettacraft.tank.algae", Math.round(d.getFloat("algae") * 100)).withStyle(ChatFormatting.DARK_GREEN));
        }
        // M12: floating plants
        if (d.getInt("plants") > 0) {
            out.add(Component.translatable("jade.bettacraft.tank.plants", d.getInt("plants"), Math.min(100, Math.round(d.getFloat("plant_cover") * 100)))
                    .withStyle(ChatFormatting.DARK_GREEN));
        }
        // M9: evaporation and power
        if (d.getDouble("evaporation") > 0) {
            out.add(Component.translatable("jade.bettacraft.tank.evaporation", f1((float) d.getDouble("evaporation"))).withStyle(ChatFormatting.GRAY));
        }
        if (d.contains("power")) {
            MutableComponent p = Component.translatable("jade.bettacraft.tank.power", d.getLong("power"), d.getLong("power_cap"), d.getInt("demand"));
            if (d.getBoolean("unpowered")) p.append(" ").append(Component.translatable("jade.bettacraft.no_power").withStyle(ChatFormatting.RED));
            out.add(p);
        } else if (d.getLong("store_cap") > 0) { // M69.5: the energy store, only while sneaking
            out.add(Component.translatable("jade.bettacraft.energy", String.format(java.util.Locale.ROOT, "%,d", d.getLong("store_fe")),
                    String.format(java.util.Locale.ROOT, "%,d", d.getLong("store_cap"))));
        }
        if (d.contains("drive_inputs")) { // M41
            out.add(d.getBoolean("drive_overstressed") && d.getInt("drive_fe") <= 0
                    ? Component.translatable("jade.bettacraft.tank.drive_overstressed", d.getInt("drive_inputs")).withStyle(ChatFormatting.RED)
                    : Component.translatable("jade.bettacraft.tank.drive", d.getInt("drive_fe"), d.getInt("drive_inputs")).withStyle(ChatFormatting.GRAY));
        }
        for (int i = 0; i < warn.size(); i++) {
            out.add(Component.translatable("gui.bettacraft.breeding.warn." + warn.getString(i)).withStyle(ChatFormatting.RED));
            if (warn.getString(i).equals("tm_shoal")) { // M62: which fish, how many of how many
                ListTag sh = d.getList("shoals", Tag.TAG_STRING);
                for (int k = 0; k < sh.size(); k++) {
                    var s = org.overengineer.bettacraft.tank.menu.TankView.Shoal.parse(sh.getString(k));
                    if (s != null) out.add(Component.literal("  ").append(Component.translatable("gui.bettacraft.shoal.line", s.name(), s.count(), s.need()))
                            .withStyle(ChatFormatting.GOLD));
                }
            }
        }
        for (int i = 0; i < fw.size(); i++) {
            String[] kp = fw.getString(i).split("[|]", 2);
            if (kp.length == 2) out.add(Component.translatable("gui.bettacraft.water.filter_warning." + kp[1], kp[0]).withStyle(ChatFormatting.RED));
        }
        {
            ListTag list = d.getList("list", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i);
                MutableComponent line = Component.literal("  ");
                if (e.contains("sex")) line.append("female".equals(e.getString("sex")) ? "♀ " : "♂ ");
                line.append(TankCare.argComponent(e.getString("name")));
                if (e.contains("lb", Tag.TAG_COMPOUND)) {
                    var lb = org.overengineer.bettacraft.genetics.livebearer.LivebearerGenome.load(e.getCompound("lb"), e.getBoolean("endler"));
                    line.append(" ").append(org.overengineer.bettacraft.genetics.livebearer.LivebearerText.name(lb.express("female".equals(e.getString("sex"))))
                            .withStyle(ChatFormatting.GOLD));
                }
                if (e.contains("stage") && !LifeStage.ADULT.id().equals(e.getString("stage"))) {
                    line.append(" (").append(Component.translatable(LifeStage.byId(e.getString("stage")).translationKey())).append(")");
                }
                line.append(" ").append(pct(e.getFloat("health")));
                if (e.getBoolean("sick")) line.append(" ").append(Component.translatable("gui.bettacraft.fish.sick").withStyle(ChatFormatting.RED));
                // M79.9: more than half hungry
                if (e.getBoolean("hungry")) line.append(" ").append(Component.translatable("jade.bettacraft.betta.hungry").withStyle(ChatFormatting.GOLD));
                out.add(line);
            }
        }
        return out;
    }

    /** External filter block and cabinet (M4). M69.5: the energy store's amount only with {@code details} (sneaking). */
    public static List<Component> filter(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || d.isEmpty()) return out;
        if (d.contains("storage")) {
            out.add(d.getBoolean("has_filter") ? Component.translatable("jade.bettacraft.cabinet.filter", d.getInt("heaters"))
                    : Component.translatable("jade.bettacraft.cabinet.no_filter").withStyle(ChatFormatting.GRAY));
            // M79.5: a cabinet's heaters work without a filter
            if (!d.getBoolean("has_filter") && d.getInt("heaters") > 0) out.add(Component.translatable("jade.bettacraft.filter.heaters", d.getInt("heaters"), d.getInt("heat")));
            // M79.6: the group's heater / cooler places: 2 per external filter in its cabinets
            if (d.getInt("heater_places") > 0) out.add(Component.translatable("jade.bettacraft.cabinet.heater_places", d.getInt("heaters_in"), d.getInt("heater_places"))
                    .withStyle(ChatFormatting.GRAY));
            out.add(Component.translatable("jade.bettacraft.cabinet.storage", d.getInt("storage")));
            if (d.getInt("group") > 1) { // M79.5: the cabinets under the tank are one
                int f = d.getInt("group_filters"), sp = d.getInt("group_sponged");
                out.add(Component.translatable("jade.bettacraft.cabinet.group", d.getInt("group"), f).withStyle(ChatFormatting.GRAY));
                if (f > 0) out.add(Component.translatable("jade.bettacraft.cabinet.group_sponges", sp, f).withStyle(sp < f ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            }
            int[] s = d.getIntArray("sump"); // M49
            if (s.length == 5) {
                out.add(Component.translatable("jade.bettacraft.cabinet.sump", s[0], s[1], s[2]).withStyle(ChatFormatting.AQUA));
                if (s[3] > 0) out.add(Component.translatable(s[4] > 0 ? "jade.bettacraft.cabinet.refugium" : "jade.bettacraft.cabinet.refugium_dark", s[3])
                        .withStyle(s[4] > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            }
        } else {
            out.add(Component.translatable("jade.bettacraft.filter.heaters", d.getInt("heaters"), d.getInt("heat")));
        }
        if (d.getInt("coolers") > 0) out.add(Component.translatable("jade.bettacraft.filter.coolers", d.getInt("coolers"), d.getInt("cool")));
        out.addAll(spring(d, details)); // M37
        if (d.contains("drive")) { // M41: the Create shaft of a cabinet
            Component side = Component.translatable("gui.bettacraft.cabinet.drive." + d.getString("drive"));
            int fe = d.getInt("drive_fe");
            out.add(d.getBoolean("drive_overstressed") ? Component.translatable("jade.bettacraft.cabinet.drive_overstressed", side).withStyle(ChatFormatting.RED)
                    : fe < 0 ? Component.translatable("jade.bettacraft.cabinet.drive_none", side).withStyle(ChatFormatting.GRAY)
                    : Component.translatable("jade.bettacraft.cabinet.drive", side, fe).withStyle(ChatFormatting.AQUA));
        }
        if (!d.getBoolean("has_filter")) return out;
        if (d.getBoolean("attached")) {
            String name = d.getString("tank");
            out.add(name.isEmpty() ? Component.translatable("jade.bettacraft.filter.tank_unnamed").withStyle(ChatFormatting.AQUA)
                    : Component.translatable("jade.bettacraft.filter.tank", name).withStyle(ChatFormatting.AQUA));
            if (d.getInt("below") > 0) out.add(Component.translatable("jade.bettacraft.filter.below", d.getInt("below")).withStyle(ChatFormatting.GRAY)); // M62
            if (d.getBoolean("unpowered")) out.add(Component.translatable("jade.bettacraft.no_power").withStyle(ChatFormatting.RED));
        } else {
            if (d.getBoolean("pond_ext")) { // M72: on a pond pump's lines it does nothing
                out.add(Component.translatable("jade.bettacraft.filter.pond_off").withStyle(ChatFormatting.RED));
                return out;
            }
            out.add(Component.translatable("jade.bettacraft.filter.no_tank").withStyle(ChatFormatting.GOLD));
            if (d.getBoolean("filter_block")) out.add(Component.translatable("jade.bettacraft.filter.link_hint").withStyle(ChatFormatting.GRAY)); // M62
        }
        return out;
    }

    /**
     * M37: "Spring: 40 % (9.6 h)" of a device with a spring (nothing while it may not be wound). M69.5: amounts of energy only with
     * {@code details} (sneaking): the store as a share without.
     */
    public static List<Component> spring(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null) return out;
        waterDevice(out, d); // M68 part B
        if (!d.contains("spring")) return out;
        int pct = d.getInt("spring");
        if (d.getBoolean("spring_store")) { // M67: the tank's one store (cabinet, external filter)
            out.add((details ? Component.translatable("jade.bettacraft.store", pct, String.format(java.util.Locale.ROOT, "%,d", d.getLong("store_fe")),
                    String.format(java.util.Locale.ROOT, "%,d", d.getLong("store_cap"))) : Component.translatable("jade.bettacraft.store_short", pct))
                    .withStyle(ChatFormatting.GOLD));
            return out;
        }
        out.add(Component.translatable("jade.bettacraft.spring", pct, d.getString("spring_hours"))
                .withStyle(pct <= 0 ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
        return out;
    }

    /**
     * M66, M68: what a pipe is and what it carries: its role (from its ring: a plain water line, an intake or return line of a filter,
     * fresh or waste water, a short circuit), its throughput a second (glass or steel) and, with the server's data ({@code d},
     * {@link InfoData#pipe}), what it moves now. A bundle: one line per pipe. Empty for any other block.
     */
    public static List<Component> pipe(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                       @javax.annotation.Nullable CompoundTag d) {
        List<Component> out = new ArrayList<>();
        int[] flows = d == null ? new int[0] : d.getIntArray("pipe_flow");
        if (state.getBlock() instanceof org.overengineer.bettacraft.plumbing.PipeBlock p) {
            pipeLines(out, null, state.getValue(org.overengineer.bettacraft.plumbing.PipeBlock.RING), p.steel(), flows.length > 0 ? flows[0] : -1, role(d, 0));
        } else if (state.getBlock() instanceof org.overengineer.bettacraft.plumbing.PipeBundleBlock) {
            int[] slots = org.overengineer.bettacraft.plumbing.Pipes.slotsAt(level, pos);
            int n = 0;
            for (int i = 0; i < slots.length; i++) {
                if (!org.overengineer.bettacraft.plumbing.PipeSlots.present(slots[i])) continue;
                pipeLines(out, ++n, org.overengineer.bettacraft.plumbing.PipeSlots.ring(slots[i]), org.overengineer.bettacraft.plumbing.PipeSlots.steel(slots[i]),
                        i < flows.length ? flows[i] : -1, role(d, i));
            }
        }
        return out;
    }

    /** M68 part B: the role key of pipe {@code i} from the server's data ("" without one). */
    private static String role(@javax.annotation.Nullable CompoundTag d, int i) {
        if (d == null) return "";
        var l = d.getList("pipe_role", net.minecraft.nbt.Tag.TAG_STRING);
        return i < l.size() ? l.getString(i) : "";
    }

    private static void pipeLines(List<Component> out, @javax.annotation.Nullable Integer slot, org.overengineer.bettacraft.plumbing.PipeRing ring, boolean steel, int flow, String roleKey) {
        // M68 part B: the four lines of the water change controller say which they are (two rings for four roles)
        boolean own = ring != org.overengineer.bettacraft.plumbing.PipeRing.SHORT && (roleKey.startsWith("fresh_") || roleKey.startsWith("waste_"));
        Component role = Component.translatable("jade.bettacraft.pipe.role." + (own ? roleKey : ring.getSerializedName()));
        Component line = slot == null ? role : Component.translatable("jade.bettacraft.pipe.slot", slot, role);
        ChatFormatting colour = switch (ring) {
            case NONE -> ChatFormatting.GRAY;
            case INTAKE -> ChatFormatting.BLUE;
            case RETURN -> ChatFormatting.GOLD;
            case FRESH -> ChatFormatting.GREEN;
            case WASTE -> ChatFormatting.DARK_RED;
            case SHORT -> ChatFormatting.RED;
        };
        out.add(line.copy().withStyle(colour));
        String rate = String.format(java.util.Locale.ROOT, "%,d", org.overengineer.bettacraft.plumbing.PipeBlock.rate(steel) * 20);
        if (flow >= 0) out.add(Component.translatable("jade.bettacraft.pipe.flow", String.format(java.util.Locale.ROOT, "%,d", flow), rate).withStyle(ChatFormatting.AQUA));
        else out.add(Component.translatable("jade.bettacraft.pipe.rate", rate).withStyle(ChatFormatting.AQUA));
    }

    /** M68 part B: the lines of the water change controller and the level sensor ({@link InfoData}'s spring data). */
    private static void waterDevice(List<Component> out, CompoundTag d) {
        if (d.contains("wc_status")) {
            org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity.Status st;
            try {
                st = org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity.Status.valueOf(d.getString("wc_status"));
            } catch (IllegalArgumentException e) {
                st = org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity.Status.WAITING;
            }
            out.add(org.overengineer.bettacraft.plumbing.ChangerTexts.status(st, d.getLong("wc_pending"), d.getInt("wc_last"), d.getInt("wc_top")));
            out.add(org.overengineer.bettacraft.plumbing.ChangerTexts.tanks(d.getInt("wc_tanks"), d.getInt("wc_filter"), d.getInt("wc_sensors")));
            out.add(org.overengineer.bettacraft.plumbing.ChangerTexts.lines(d.getInt("wc_flags")));
            out.addAll(org.overengineer.bettacraft.plumbing.ChangerTexts.warnings(d.getInt("wc_flags"), d.getInt("wc_tanks")));
        }
        if (d.contains("ls_status")) {
            String st = d.getString("ls_status").toLowerCase(java.util.Locale.ROOT);
            boolean low = st.equals("low");
            out.add(Component.translatable("jade.bettacraft.sensor.target", d.getInt("ls_target"),
                    Component.translatable("gui.bettacraft.level_sensor.status." + st)).withStyle(low ? ChatFormatting.GOLD : ChatFormatting.AQUA));
            if (d.getLong("ls_missing") > 0) out.add(Component.translatable("jade.bettacraft.sensor.missing", String.format(java.util.Locale.ROOT, "%,d", d.getLong("ls_missing"))).withStyle(ChatFormatting.GRAY));
            out.add(Component.translatable(low ? "jade.bettacraft.sensor.signal_on" : "jade.bettacraft.sensor.signal_off").withStyle(low ? ChatFormatting.RED : ChatFormatting.GRAY));
            out.add(Component.translatable(d.getBoolean("ls_served") ? "jade.bettacraft.sensor.served" : "jade.bettacraft.sensor.unserved")
                    .withStyle(d.getBoolean("ls_served") ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
    }

    /** M68 part B: the drain (client side only: it has no block entity). */
    public static List<Component> drain(net.minecraft.world.level.block.state.BlockState state) {
        List<Component> out = new ArrayList<>();
        if (!(state.getBlock() instanceof org.overengineer.bettacraft.plumbing.DrainBlock)) return out;
        out.add(Component.translatable(org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.DRAIN)
                ? "jade.bettacraft.drain" : "jade.bettacraft.drain.off").withStyle(ChatFormatting.GRAY));
        return out;
    }

    /**
     * M79.6: the culture jars on a block, one line per jar: the time it still needs, ripe, or waiting for light (9+); resting while
     * their switch is off. The same with and without sneaking.
     */
    public static List<Component> cultureJars(CompoundTag d) {
        List<Component> out = new ArrayList<>();
        if (d == null || !d.contains("culture_jars", Tag.TAG_LIST)) return out;
        boolean off = d.getBoolean("culture_jars_off");
        net.minecraft.nbt.ListTag list = d.getList("culture_jars", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Component name = Component.translatable(t.getString("item"));
            String k = "jade.bettacraft.culture_jars.";
            if (t.getBoolean("ripe")) out.add(Component.translatable(k + "ripe", name).withStyle(ChatFormatting.GREEN));
            else if (off) out.add(Component.translatable(k + "off", name).withStyle(ChatFormatting.GRAY));
            else if (t.getBoolean("light")) out.add(Component.translatable(k + "light", name, org.overengineer.bettacraft.food.CultureItem.MIN_LIGHT)
                    .withStyle(ChatFormatting.GOLD));
            else out.add(Component.translatable(k + "left", name, org.overengineer.bettacraft.food.CultureItem.timeLeft(t.getLong("left")))
                    .withStyle(ChatFormatting.AQUA));
        }
        return out;
    }

    /** Larva tub and artemia hatchery (M9). M69.5: its water only with {@code details} (sneaking), like every amount of water. */
    public static List<Component> culture(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || d.isEmpty() || !d.contains("artemia")) return out;
        boolean artemia = d.getBoolean("artemia");
        if (details) out.add(Component.translatable("jade.bettacraft.culture.water", String.format(java.util.Locale.ROOT, "%,d", d.getInt("water")),
                String.format(java.util.Locale.ROOT, "%,d", org.overengineer.bettacraft.food.CultureTubBlockEntity.WATER_CAPACITY)));
        out.add(Component.translatable(artemia ? "jade.bettacraft.culture.cysts" : "jade.bettacraft.culture.organic", d.getInt("uses")));
        out.add(Component.translatable("jade.bettacraft.culture.bottles", d.getInt("bottles"))); // M79.9: the larva tub fills bottles too
        out.add(Component.translatable("jade.bettacraft.culture.progress", Math.round(d.getFloat("progress") * 100)));
        if (d.getInt("ready") > 0) {
            out.add(Component.translatable(artemia ? "jade.bettacraft.culture.ready_nauplii" : "jade.bettacraft.culture.ready_larvae", d.getInt("ready"))
                    .withStyle(ChatFormatting.GREEN));
        }
        if (d.contains("blocked")) {
            out.add(Component.translatable("message.bettacraft.culture.blocked." + d.getString("blocked")).withStyle(ChatFormatting.GOLD));
        }
        return out;
    }

    /**
     * Betta: type, sex and stage always (from the entity, also without server data); health and the first genotype
     * line in a tank; all genotype lines and the generation with {@code details}.
     */
    /** M51: the hired aquarist (from his synced data): whom he works for and what he does. */
    public static List<Component> aquarist(org.overengineer.bettacraft.aquarist.AquaristEntity a) {
        List<Component> out = new ArrayList<>();
        String status = a.status();
        boolean bad = status.equals("no_workplace") || status.equals("no_bed") || status.equals("unpaid") || status.equals("off");
        if (!a.employerName().isEmpty()) {
            out.add(org.overengineer.bettacraft.aquarist.AquaristWords.tr(a, a.phase() == org.overengineer.bettacraft.aquarist.AquaristEntity.Phase.OFFERING ? "message.bettacraft.aquarist.offers_to"
                    : "message.bettacraft.aquarist.works_for", a.getName(), a.employerName()).withStyle(ChatFormatting.GRAY));
        }
        out.add(org.overengineer.bettacraft.aquarist.AquaristWords.tr(a, "gui.bettacraft.aquarist.status." + status).withStyle(bad ? ChatFormatting.RED : ChatFormatting.GREEN));
        return out;
    }

    public static List<Component> betta(BettaEntity b, CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null) d = new CompoundTag();
        MutableComponent stage = Component.translatable(b.lifeStage().translationKey());
        if (!b.isAdult() && d.contains("progress")) {
            stage = Component.translatable("gui.bettacraft.fish.stage_progress", stage, Math.round(d.getFloat("progress") * 100));
        }
        out.add(Component.translatable("jade.bettacraft.betta.type", BettaTooltip.type(b.genome())).withStyle(ChatFormatting.GOLD));
        out.add(Component.translatable("gui.bettacraft.fish.sex_stage", BettaTooltip.sex(b.isFemale()), stage));
        if (d.isEmpty()) return out;
        if (d.getBoolean("in_tank") || d.getBoolean("in_pond")) { // M71 part D: in a pond too
            MutableComponent h = Component.translatable("jade.bettacraft.betta.health", pct(d.getFloat("health")), pct(d.getFloat("satiation")));
            if (d.getBoolean("sick")) h.append(" ").append(Component.translatable("gui.bettacraft.fish.sick").withStyle(ChatFormatting.RED));
            else if (d.getBoolean("hungry")) h.append(" ").append(Component.translatable("jade.bettacraft.betta.hungry").withStyle(ChatFormatting.GOLD));
            out.add(h);
        }
        // M11: mirror training (mirror stick)
        if (d.getBoolean("trained")) out.add(Component.translatable("jade.bettacraft.betta.trained").withStyle(ChatFormatting.AQUA));
        if (d.getBoolean("genes_unknown") && details) out.add(Component.translatable("tooltip.bettacraft.genes.unknown").withStyle(ChatFormatting.GRAY)); // M22.3
        if (d.contains("genotype", Tag.TAG_COMPOUND)) {
            List<Component> g = GenotypeText.summary(BettaGenotype.load(d.getCompound("genotype")));
            if (details) {
                out.addAll(g);
                out.add(Component.translatable("gui.bettacraft.fish.generation", d.getInt("generation")).withStyle(ChatFormatting.GRAY));
            } else if (!g.isEmpty()) {
                out.add(g.getFirst());
            }
        }
        // M69.5: sneaking shows the genes and the generation (or that they are unknown): the hint, as for the tank
        if (!details && (d.getBoolean("genes_unknown") || d.contains("genotype", Tag.TAG_COMPOUND))) out.add(sneakHint());
        return out;
    }

    /** M69.5: "Sneak for details" (the last line of the short view of everything whose details show more). */
    public static Component sneakHint() {
        return Component.translatable("jade.bettacraft.sneak").withStyle(ChatFormatting.DARK_GRAY);
    }

    /**
     * M69.5: the lines of a block of ours that is no tank ({@link InfoData#block}), the same in Jade, WTHIT and The One Probe: the
     * cabinet or external filter, the culture tub, the spring and water devices, the pipes, the drain and the energy and fluid
     * stores ({@link #device}). Without {@code details} the short view and, when sneaking shows more, the sneak hint.
     */
    public static List<Component> block(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                        @javax.annotation.Nullable CompoundTag d, boolean details) {
        return details ? blockLines(level, pos, state, d, true) : withHint(blockLines(level, pos, state, d, false), blockLines(level, pos, state, d, true));
    }

    /** M69.5: the short view {@code plain}, with the sneak hint when the sneak view {@code details} shows more (unit tested). */
    public static List<Component> withHint(List<Component> plain, List<Component> details) {
        List<Component> out = new ArrayList<>(plain);
        if (!plain.equals(details)) out.add(sneakHint());
        return out;
    }

    private static List<Component> blockLines(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                              @javax.annotation.Nullable CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        CompoundTag t = d == null ? new CompoundTag() : d;
        if (t.contains("has_filter")) out.addAll(filter(t, details)); // with the spring
        else {
            out.addAll(culture(t, details));
            out.addAll(cultureJars(t)); // M79.6
            out.addAll(spring(t, details));
        }
        if (org.overengineer.bettacraft.plumbing.Pipes.isPipe(state)) out.addAll(pipe(level, pos, state, d));
        CompoundTag mbf = t;
        if (!t.contains("mbf_chambers") && level instanceof net.minecraft.world.level.Level lv) { // M72: no server data (WTHIT at an inlet): the client's copy
            CompoundTag c = InfoData.multiblockFilter(lv, pos, state);
            if (c != null) mbf = c;
        }
        out.addAll(multiblockFilter(mbf, details)); // M72
        if (!mbf.contains("mbf_chambers") && org.overengineer.bettacraft.filter.MultiblockFilter.isSegment(state)) // M72: a segment on no filter
            out.add(Component.translatable("jade.bettacraft.mb_filter.segment_alone").withStyle(ChatFormatting.GOLD));
        out.addAll(pond(t, details)); // M71 part D
        out.addAll(waterFeature(t, details)); // M74
        if (!t.contains("pp_pond") && level instanceof net.minecraft.world.level.Level lv) { // no server data (WTHIT): the client's guess
            CompoundTag guess = InfoData.pondPlant(lv, pos, state, false);
            if (guess != null) t = guess;
        }
        out.addAll(pondPlant(t, details));
        out.addAll(drain(state));
        out.addAll(adapter(t));
        out.addAll(device(t, details));
        return out;
    }

    /**
     * M72: a part of the multiblock filter: at a pond heater or cooler segment what it does (or that it is not counted); the
     * filter's size and cleaning (or its problem), its pond heater and cooler segments (and the ignored ones beyond six); with
     * {@code details} (sneaking) every pond it runs for (its share, cleaning and heating) and the number of tanks.
     */
    public static List<Component> multiblockFilter(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || !d.contains("mbf_chambers")) return out;
        String k = "jade.bettacraft.mb_filter.";
        if (d.contains("mbf_segment")) {
            String seg = d.getString("mbf_segment");
            if (!d.getBoolean("mbf_seg_counted")) out.add(Component.translatable(k + "segment_ignored", org.overengineer.bettacraft.filter.MultiblockFilter.MAX_SEGMENTS)
                    .withStyle(ChatFormatting.RED));
            else if (d.getBoolean("mbf_seg_off")) out.add(Component.translatable(k + "segment_off").withStyle(ChatFormatting.GRAY));
            else out.add(Component.translatable(k + "segment_" + seg, org.overengineer.bettacraft.filter.MultiblockFilter.SEGMENT_BLOCKS)
                    .withStyle(seg.equals("cooler") ? ChatFormatting.AQUA : ChatFormatting.GOLD));
        }
        String problem = d.getString("mbf_problem");
        if (!problem.equals("none")) out.add(Component.translatable("gui.bettacraft.mb_filter.problem." + problem,
                org.overengineer.bettacraft.filter.MultiblockFilter.maxChambers()).withStyle(ChatFormatting.GOLD));
        else out.add(Component.translatable(k + "size", d.getInt("mbf_chambers"), d.getLong("mbf_clean")).withStyle(d.getInt("mbf_flow") > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        if (d.getInt("mbf_heaters") + d.getInt("mbf_coolers") > 0)
            out.add(Component.translatable(k + "heaters", d.getInt("mbf_heaters"), d.getInt("mbf_heat"), d.getInt("mbf_coolers"), d.getInt("mbf_cool")));
        else out.add(Component.translatable(k + "no_heaters").withStyle(ChatFormatting.GRAY));
        if (d.getInt("mbf_ignored") > 0)
            out.add(Component.translatable(k + "ignored", d.getInt("mbf_ignored"), org.overengineer.bettacraft.filter.MultiblockFilter.MAX_SEGMENTS).withStyle(ChatFormatting.RED));
        if (d.getBoolean("mbf_heat_no_power")) out.add(Component.translatable(k + "heat_no_power").withStyle(ChatFormatting.RED));
        ListTag ponds = d.getList("mbf_ponds", Tag.TAG_COMPOUND);
        if (!details) {
            if (!ponds.isEmpty()) out.add(Component.translatable(k + "ponds", ponds.size()).withStyle(ChatFormatting.AQUA));
            return out;
        }
        for (int i = 0; i < ponds.size(); i++) {
            CompoundTag e = ponds.getCompound(i);
            out.add(Component.translatable(e.getBoolean("cooling") ? k + "pond_cool" : k + "pond", e.getString("at"), e.getInt("pct"), e.getLong("clean"), e.getLong("heat"))
                    .withStyle(ChatFormatting.AQUA));
        }
        out.add(Component.translatable(k + "tanks", d.getInt("mbf_tanks")).withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** M69.5 point 14: the drive adapter's state (Create), the same lines as in Create's goggles; nothing for other blocks. */
    public static List<Component> adapter(CompoundTag d) {
        List<Component> out = new ArrayList<>();
        if (d == null || !d.contains("adapter_state")) return out;
        out.add(switch (d.getInt("adapter_state")) {
            case 2 -> Component.translatable("goggles.bettacraft.drive_adapter.charging", d.getInt("adapter_fe")).withStyle(ChatFormatting.AQUA);
            case 3 -> Component.translatable("goggles.bettacraft.drive_adapter.overstressed").withStyle(ChatFormatting.RED);
            case 1 -> Component.translatable("goggles.bettacraft.drive_adapter.idle").withStyle(ChatFormatting.DARK_GRAY);
            default -> Component.translatable("goggles.bettacraft.drive_adapter.no_tank").withStyle(ChatFormatting.GOLD);
        });
        return out;
    }

    /** M69.5: the energy and fluid stores of a device ({@link InfoData}'s {@code dev_*}), only with {@code details} (sneaking). */
    public static List<Component> device(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d != null && d.getBoolean("no_power")) out.add(Component.translatable("jade.bettacraft.device.no_power").withStyle(ChatFormatting.RED)); // M69.5 point 13
        if (d == null || !details) return out;
        if (d.getLong("dev_fe_cap") > 0) out.add(Component.translatable("jade.bettacraft.energy", String.format(java.util.Locale.ROOT, "%,d", d.getLong("dev_fe")),
                String.format(java.util.Locale.ROOT, "%,d", d.getLong("dev_fe_cap"))).withStyle(ChatFormatting.GOLD));
        ListTag fl = d.getList("dev_fluids", Tag.TAG_COMPOUND);
        for (int i = 0; i < fl.size(); i++) {
            CompoundTag f = fl.getCompound(i);
            String id = f.getString("fluid");
            Component name = Component.translatable(id.isEmpty() ? "jade.bettacraft.fluid.empty" : id);
            out.add(Component.translatable("jade.bettacraft.fluid", name, String.format(java.util.Locale.ROOT, "%,d", f.getLong("n")),
                    String.format(java.util.Locale.ROOT, "%,d", f.getLong("cap"))).withStyle(ChatFormatting.AQUA));
        }
        return out;
    }

    /**
     * M69.5: an animal or mob that is no betta and no aquarist ({@link InfoData#animal}): sex and life stage, a guppy's strain, the
     * health in a tank; with {@code details} (sneaking) the tank it lives in. The same in Jade, WTHIT and The One Probe.
     */
    public static List<Component> animal(@javax.annotation.Nullable CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || d.isEmpty()) return out;
        boolean female = "female".equals(d.getString("sex"));
        String stage = d.getString("stage");
        Component st = Component.translatable(LifeStage.byId(stage.isEmpty() ? LifeStage.ADULT.id() : stage).translationKey());
        if (d.contains("sex")) out.add(Component.translatable("gui.bettacraft.fish.sex_stage", BettaTooltip.sex(female), st));
        else if (!stage.isEmpty() && !LifeStage.ADULT.id().equals(stage)) out.add(st.copy());
        if (d.contains("lb", Tag.TAG_COMPOUND)) {
            var lb = org.overengineer.bettacraft.genetics.livebearer.LivebearerGenome.load(d.getCompound("lb"), d.getBoolean("endler"));
            out.add(org.overengineer.bettacraft.genetics.livebearer.LivebearerText.name(lb.express(female)).withStyle(ChatFormatting.GOLD));
        }
        if (d.getBoolean("in_tank")) {
            MutableComponent h = Component.translatable("jade.bettacraft.animal.health", pct(d.getFloat("health")));
            if (d.getBoolean("sick")) h.append(" ").append(Component.translatable("gui.bettacraft.fish.sick").withStyle(ChatFormatting.RED));
            out.add(h);
            if (d.contains("kind")) {
                if (details) {
                    String name = d.getString("tank");
                    Component tank = name.isEmpty() ? Component.translatable("gui.bettacraft.terrarium.mode." + d.getString("kind")) : Component.literal(name);
                    out.add(Component.translatable("jade.bettacraft.animal.tank", tank).withStyle(ChatFormatting.GRAY));
                } else out.add(sneakHint());
            }
        } else if (d.getBoolean("in_pond")) { // M71 part D
            MutableComponent h = Component.translatable("jade.bettacraft.animal.health", pct(d.getFloat("health")));
            if (d.getBoolean("sick")) h.append(" ").append(Component.translatable("gui.bettacraft.fish.sick").withStyle(ChatFormatting.RED));
            out.add(h);
            if (details) out.add(pondHome(d));
            else out.add(sneakHint());
        }
        return out;
    }

    /** M71 part D: "Lives in a pond (water 18.5 °C)". */
    static Component pondHome(CompoundTag d) {
        return Component.translatable("jade.bettacraft.animal.pond", f1(d.getFloat("pond_temp"))).withStyle(ChatFormatting.GRAY);
    }

    /**
     * M71 part D: the pond pump: its status; in a working pond the size, temperature and animals, the water and the warnings;
     * with {@code details} (sneaking) the depth, the air, nitrate, salt, level and the devices on its lines.
     */
    public static List<Component> pond(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || !d.contains("pond_status")) return out;
        String st = d.getString("pond_status");
        String k = "jade.bettacraft.pond.";
        // M74: the roles of the pump's sides (those not "off" or with a line at them)
        int[] faces = d.getIntArray("pond_faces"), lanes = d.getIntArray("pond_face_lanes");
        if (faces.length == 6 && lanes.length == 6 && !st.equals("disabled")) {
            MutableComponent sides = null;
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                int i = dir.get3DDataValue();
                if (faces[i] == 0 && lanes[i] == 0) continue;
                org.overengineer.bettacraft.pond.PondFaceRole r = org.overengineer.bettacraft.pond.PondFaceRole.byIndex(faces[i]);
                Component one = Component.translatable(k + "side", Component.translatable("direction.bettacraft." + dir.getSerializedName()),
                        Component.translatable(r.nameKey()), lanes[i]);
                sides = sides == null ? Component.translatable(k + "sides", one) : sides.append(", ").append(one);
            }
            if (sides != null) out.add(sides.withStyle(ChatFormatting.GRAY));
            if (d.getInt("pond_lanes_wrong") > 0) out.add(Component.translatable(k + "lanes_wrong", d.getInt("pond_lanes_wrong")).withStyle(ChatFormatting.GOLD));
            if (d.getInt("pond_filter_issues") > 0) out.add(Component.translatable(k + "filter_issues", d.getInt("pond_filter_issues")).withStyle(ChatFormatting.GOLD));
            if (d.getInt("pond_features") > 0) {
                out.add(Component.translatable(k + "features", d.getInt("pond_features_running"), d.getInt("pond_features"), f1(d.getFloat("pond_features_o2")))
                        .withStyle(d.getBoolean("pond_features_no_power") ? ChatFormatting.RED : ChatFormatting.AQUA));
                if (d.getBoolean("pond_features_no_power")) out.add(Component.translatable(k + "features_no_power").withStyle(ChatFormatting.RED));
            }
        }
        switch (st) {
            case "pond" -> {
                out.add(Component.translatable(k + "pond", d.getInt("pond_water"), f1(d.getFloat("pond_temp")), d.getInt("pond_animals"))
                        .withStyle(d.getBoolean("pond_crowded") ? ChatFormatting.GOLD : ChatFormatting.AQUA));
                MutableComponent w = Component.translatable(k + "water", pct(d.getFloat("pond_quality")),
                        d.contains("pond_oxygen") ? f1(d.getFloat("pond_oxygen")) : "-");
                out.add(w.withStyle(d.getBoolean("pond_bad") ? ChatFormatting.RED : ChatFormatting.GRAY));
                if (d.getInt("pond_ext_off") > 0) out.add(Component.translatable(k + "external_off", d.getInt("pond_ext_off")).withStyle(ChatFormatting.RED)); // M72
                if (d.getBoolean("pond_frozen")) out.add(Component.translatable(k + "frozen").withStyle(ChatFormatting.AQUA));
                if (d.getBoolean("pond_crowded")) out.add(Component.translatable("message.bettacraft.pond.crowded").withStyle(ChatFormatting.GOLD));
                if (details) {
                    out.add(Component.translatable(k + "size", d.getInt("pond_depth"), d.getInt("pond_surface"), d.getInt("pond_plants")).withStyle(ChatFormatting.GRAY));
                    out.add(Component.translatable(k + "values", d.contains("pond_air") ? f1(d.getFloat("pond_air")) : "-", f1(d.getFloat("pond_nitrate")),
                            f1(d.getFloat("pond_salinity")), f1((float) d.getDouble("pond_level"))).withStyle(ChatFormatting.GRAY));
                    out.add(Component.translatable(k + "devices", d.getInt("pond_filters"), d.getInt("pond_heaters"), d.getInt("pond_air_pumps"),
                            d.getInt("pond_lines")).withStyle(ChatFormatting.GRAY));
                    out.add(Component.translatable(k + "clean", d.getLong("pond_clean")).withStyle(ChatFormatting.GRAY));
                }
            }
            case "disabled" -> out.add(Component.translatable("message.bettacraft.pond.disabled").withStyle(ChatFormatting.GRAY));
            case "secondary" -> {
                net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.of(d.getLong("pond_primary"));
                out.add(Component.translatable(k + "secondary", p.getX() + " " + p.getY() + " " + p.getZ()).withStyle(ChatFormatting.YELLOW));
            }
            case "too_big" -> out.add(Component.translatable(k + "too_big", d.getInt("pond_max")).withStyle(ChatFormatting.GOLD));
            default -> out.add(Component.translatable("gui.bettacraft.pond.status." + st).withStyle(ChatFormatting.GOLD));
        }
        if (!st.equals("pond") && !st.equals("disabled") && details) out.add(Component.translatable(k + "hint").withStyle(ChatFormatting.GRAY));
        return out;
    }

    /**
     * M74: a water feature: whether it runs (its flow and where the water comes from) or why not; with {@code details} its pond's
     * pump and its place in a cascade.
     */
    public static List<Component> waterFeature(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || !d.contains("wf_state")) return out;
        String k = "jade.bettacraft.water_feature.";
        String st = d.getString("wf_state");
        Component src = Component.translatable(k + "source." + d.getString("wf_source"));
        if (st.equals("running")) out.add(Component.translatable(k + "running", d.getInt("wf_flow"), src).withStyle(ChatFormatting.AQUA));
        else out.add(Component.translatable(k + st).withStyle(st.equals("idle") || st.equals("off") ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        if (details && d.contains("wf_pump")) {
            net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.of(d.getLong("wf_pump"));
            out.add(Component.translatable(k + "pump", p.getX() + " " + p.getY() + " " + p.getZ()).withStyle(ChatFormatting.GRAY));
        }
        if (d.getInt("wf_cascade") > 0) out.add(Component.translatable(k + "cascade", d.getInt("wf_cascade") + 1).withStyle(ChatFormatting.GRAY));
        return out;
    }

    /**
     * M71 part D: a pond plant or an aquarium plant / coral planted in a pond: the species (planted ones), the stage and whether it
     * grows in this pond (or why it rests), "no pond: decoration" outside one; with {@code details} its needs.
     */
    public static List<Component> pondPlant(CompoundTag d, boolean details) {
        List<Component> out = new ArrayList<>();
        if (d == null || !d.contains("pp_pond")) return out;
        String k = "jade.bettacraft.pond_plant.";
        org.overengineer.bettacraft.pond.plants.PondPlant p = d.contains("pp") ? org.overengineer.bettacraft.pond.plants.PondPlant.byId(d.getString("pp")) : null;
        if (p != null) {
            int age = Math.max(0, Math.min(2, d.getInt("pp_age")));
            out.add(Component.translatable(k + "stage." + age).withStyle(age == 2 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN));
        } else if (d.contains("pa")) {
            out.add(Component.translatable("block.bettacraft." + d.getString("pa")).withStyle(ChatFormatting.GOLD));
            out.add(Component.translatable(k + (d.getBoolean("pa_small") ? "small" : "grown")).withStyle(ChatFormatting.GREEN));
        }
        String pond = d.getString("pp_pond");
        ChatFormatting c = switch (pond) {
            case "grows", "pond" -> ChatFormatting.AQUA;
            case "none" -> ChatFormatting.GRAY;
            default -> ChatFormatting.GOLD;
        };
        out.add(Component.translatable(k + "pond." + pond).withStyle(c));
        if (details && p != null) {
            out.add(Component.literal(p.latin()).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            String form = p.form().name().toLowerCase(Locale.ROOT) + (p.bank() && (p.form() == org.overengineer.bettacraft.pond.plants.PondPlant.Form.TALL || p.form() == org.overengineer.bettacraft.pond.plants.PondPlant.Form.LOW) ? "_bank" : "");
            out.add(Component.translatable(k + "form." + form, Math.max(1, p.minDepth()), p.maxDepth()).withStyle(ChatFormatting.GRAY));
            out.add(Component.translatable(k + "needs", f1((float) p.tempMin()), f1((float) p.tempMax()), f1((float) p.saltMax())).withStyle(ChatFormatting.GRAY));
        }
        if (details && d.contains("pp_temp")) out.add(Component.translatable(k + "water", f1(d.getFloat("pp_temp"))).withStyle(ChatFormatting.GRAY));
        return out;
    }
}
