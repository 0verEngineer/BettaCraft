package org.overengineer.bettacraft.compat.info;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FilterHost;
import org.overengineer.bettacraft.tank.BubbleNest;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankBreeding;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankEquipment;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankPower;
import org.overengineer.bettacraft.tank.TankWater;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegions;

/**
 * Server side of the info-mod integrations (Jade, The One Probe, WTHIT): collects what the overlays show into a plain
 * {@link CompoundTag}. Uses no class of any info mod, so every plugin shares it; {@link InfoLines} turns the tag into
 * text lines. Jade and WTHIT send the tag to the client, The One Probe uses it directly on the server.
 */
public final class InfoData {
    /** Key under which the plugins store the tag in their server data. */
    public static final String KEY = "bettacraft";
    private static final int MAX_LISTED = 12;

    private InfoData() {}

    /** Tank under {@code pos} (any block of it): name, water, animals, nest, warnings, filters; null if none. */
    public static CompoundTag tank(ServerLevel level, BlockPos pos) {
        TankBlockEntity c = TankMultiblock.getController(level, pos);
        if (c == null) return null;
        TankData t = c.getTank();
        CompoundTag out = new CompoundTag();
        out.putString("name", t.name());
        out.putString("kind", t.terrariumMode().id()); // M64: the title of an unnamed tank, no water line for a terrarium
        // M11: the glass the tank is made of and its style (textured / clean)
        out.putString("glass", c.getGlassId().toString());
        out.putString("style", c.getStyle().getSerializedName());
        out.putFloat("temp", t.waterTemp());
        out.putLong("water", t.waterMb());
        out.putLong("cap", t.capacityMb());
        // M31: a terrarium or paludarium and its climate
        // M33.1: a fixed tank type shows even for an aquarium
        boolean fixed = org.overengineer.bettacraft.terrarium.WaterLimit.setting(t) != org.overengineer.bettacraft.terrarium.TankModeSetting.AUTO;
        if (fixed) out.putBoolean("terra_fixed", true);
        if (t.terrariumMode().hasLand() || fixed) {
            out.putString("terra_mode", t.terrariumMode().translationKey());
            if (t.hasClimate()) {
                out.putFloat("air", t.airTemp());
                out.putFloat("rh", t.humidity());
                out.putFloat("uv", t.uv());
                out.putFloat("bask", t.baskTemp());
                out.putFloat("land", t.landShare());
            }
        }
        List<Entity> live = TankInhabitants.liveInhabitants(level, t);
        out.putInt("count", live.size());
        out.putInt("adults", TankInhabitants.countAdults(live));
        out.putBoolean("crowded", c.isCrowded());
        BubbleNest n = t.nest();
        out.putString("nest", TankBreeding.nestState(t));
        out.putInt("eggs", n == null ? 0 : n.eggCount());
        ListTag warn = new ListTag();
        for (String w : TankBreeding.warnings(level, c)) warn.add(StringTag.valueOf(w));
        out.put("warnings", warn);
        if (warn.contains(StringTag.valueOf("tm_shoal"))) out.put("shoals", org.overengineer.bettacraft.tankmates.TankmateBreeding.smallShoals(level, c)); // M62
        ListTag fw = new ListTag(); // M40: multiblock filters that reach the tank without guards
        for (var e : org.overengineer.bettacraft.filter.MultiblockFilter.warnings(level, c).entrySet())
            fw.add(StringTag.valueOf(e.getKey().getX() + " " + e.getKey().getY() + " " + e.getKey().getZ() + "|" + e.getValue().key()));
        out.put("filter_warn", fw);
        BettaHealth.Params p = BettaCare.params();
        ListTag list = new ListTag();
        for (Entity e : live) {
            if (list.size() >= MAX_LISTED) break;
            CompoundTag i = new CompoundTag();
            i.putString("name", TankCare.nameArg(e));
            if (e instanceof BettaEntity b) {
                i.putString("sex", b.isFemale() ? "female" : "male");
                i.putString("stage", b.stage());
                i.putFloat("health", Math.min(b.health().healthFraction(p), b.getHealth() / b.getMaxHealth()));
                i.putBoolean("sick", b.health().isSick());
                if (b.health().satiation(p) < HUNGRY_BELOW) i.putBoolean("hungry", true); // M79.9
            } else if (e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m) {
                i.putString("sex", m.isFemale() ? "female" : "male");
                i.putString("stage", m.lifeStage().id());
                i.putFloat("health", Math.min(m.health().healthFraction(p), m.getHealth() / m.getMaxHealth()));
                i.putBoolean("sick", m.health().isSick());
                if (m.health().satiation(org.overengineer.bettacraft.entity.tankmate.TankmateCare.params(m.species())) < HUNGRY_BELOW) i.putBoolean("hungry", true);
                // M21.6: guppies and endlers with their genes: the genome, the client names the strain
                var lb = m.livebearerGenome();
                if (lb != null) {
                    i.put("lb", lb.save());
                    i.putBoolean("endler", m.species() == org.overengineer.bettacraft.tankmates.TankmateSpecies.ENDLER_GUPPY);
                }
            } else if (e instanceof LivingEntity le) {
                i.putFloat("health", le.getHealth() / le.getMaxHealth());
                if (hungry(le)) i.putBoolean("hungry", true); // M79.9
            }
            list.add(i);
        }
        out.put("list", list);
        // M19: the tankmates by species, their eggs and young in clutches and in the breeding box
        java.util.Map<String, Integer> mates = new java.util.LinkedHashMap<>();
        for (Entity e : live) if (e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m) mates.merge(m.species().translationKey(), 1, Integer::sum);
        ListTag tm = new ListTag();
        for (var e : mates.entrySet()) {
            CompoundTag x = new CompoundTag();
            x.putString("k", e.getKey());
            x.putInt("n", e.getValue());
            tm.add(x);
        }
        if (!tm.isEmpty()) out.put("tankmates", tm);
        int eggs = 0;
        for (var k : t.clutches()) if (k.kind != org.overengineer.bettacraft.tankmates.Clutch.Kind.BOX && k.hasYoung()) eggs += k.count;
        out.putInt("tm_eggs", eggs);
        out.putInt("tm_box", t.breedingBox() ? org.overengineer.bettacraft.tankmates.TankmateBreeding.boxFry(t) : -1);
        var r = InteriorRegions.get(level.getServer()).get(t.regionId());
        out.putInt("filters_out", TankEquipment.filters(level, c).size());
        out.putInt("filters_in", r == null || !r.built() ? 0 : InteriorManager.equipment(level.getServer(), r).filters().size());
        // M12: floating plants
        out.putInt("plants", t.plants().size());
        out.putFloat("plant_cover", (float) org.overengineer.bettacraft.tank.plants.TankPlants.coverage(t));
        // M14: shrimp, crayfish, snails (adults and young) and the algae on the glass
        out.putIntArray("critters", org.overengineer.bettacraft.critters.TankCritters.counts(t));
        out.putFloat("algae", (float) org.overengineer.bettacraft.tank.algae.TankAlgae.mean(t));
        if (t.salinity() > 0) out.putFloat("salinity", t.salinity()); // M20
        if (t.calcium() > 0) out.putFloat("calcium", t.calcium());
        out.putFloat("stock", (float) org.overengineer.bettacraft.tank.TankInhabitants.stocking(level, t));
        // M9: water quality, evaporation, power
        if (TankWater.qualityEnabled()) {
            out.putFloat("quality", t.waterQuality());
            out.putString("quality_state", TankWater.state(t).name().toLowerCase(java.util.Locale.ROOT));
        }
        out.putDouble("evaporation", TankWater.evaporationPerDay(level, t));
        // M69.5: the tank's energy store (shown while sneaking, also when no device needs power; the other mods' bars are hidden)
        long storeCap = TankPower.capacity(c);
        if (storeCap > 0) {
            out.putLong("store_fe", t.powerBuffer());
            out.putLong("store_cap", storeCap);
        }
        if (TankPower.anyRequired()) {
            out.putLong("power", t.powerBuffer());
            out.putLong("power_cap", TankPower.capacity(c));
            out.putInt("demand", c.lastDemand());
            if (c.driveInputs() > 0) { // M41: Create's rotation charges the buffer
                out.putInt("drive_fe", c.driveFe());
                out.putInt("drive_inputs", c.driveInputs());
                out.putBoolean("drive_overstressed", c.driveOverstressed());
            }
            out.putBoolean("unpowered", org.overengineer.bettacraft.tank.PowerLook.mask(c) != 0); // M69.5: every group (also air and misters)
        }
        return out;
    }

    /** Larva tub / artemia hatchery (M9): water, ingredient, progress, food, what is missing. */
    public static CompoundTag culture(ServerLevel level, BlockEntity be) {
        if (!(be instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity tub)) return null;
        CompoundTag out = new CompoundTag();
        out.putBoolean("artemia", tub.artemia());
        out.putInt("water", tub.water());
        out.putInt("uses", tub.ingredientUses());
        out.putInt("bottles", tub.items().getStackInSlot(org.overengineer.bettacraft.food.CultureTubBlockEntity.BOTTLES).getCount());
        out.putFloat("progress", (float) tub.progress());
        out.putInt("ready", tub.items().getStackInSlot(org.overengineer.bettacraft.food.CultureTubBlockEntity.OUTPUT).getCount());
        String b = tub.blocker(level);
        if (b != null) out.putString("blocked", b);
        return out;
    }

    /**
     * M79.6: the culture jars on a block ({@code culture_jars}): per jar its item, the game ticks it still needs, ripe, waiting for
     * light; {@code culture_jars_off} when the jars rest (their feature off). Null for every other block entity.
     */
    public static CompoundTag cultureJars(ServerLevel level, BlockEntity be) {
        if (!(be instanceof org.overengineer.bettacraft.food.CultureJarsBlockEntity cj) || cj.jars().isEmpty()) return null;
        CompoundTag out = new CompoundTag();
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        long now = level.getGameTime();
        for (var j : cj.jars()) {
            CompoundTag t = new CompoundTag();
            t.putString("item", j.culture().getItem().getDescriptionId());
            t.putLong("left", cj.remaining(j, now));
            t.putBoolean("ripe", j.ripe());
            t.putBoolean("light", cj.waitsForLight(j, now));
            list.add(t);
        }
        out.put("culture_jars", list);
        if (!org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.CULTURE_JARS)) out.putBoolean("culture_jars_off", true);
        return out;
    }

    /**
     * M72: a part of a multiblock filter: its pump head's state ({@code mbf_*}): chambers, cleaning, problem, its pond heater and
     * cooler segments (and the ignored ones beyond six), the ponds and tanks it runs for; at a segment whether that one counts. Null
     * for other blocks or without a pump head. Also on the client (the pump head syncs all of it): WTHIT has no server data for the
     * inlet, the outlet and the segments, which have no block entity.
     */
    @javax.annotation.Nullable
    public static CompoundTag multiblockFilter(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState s) {
        if (!(s.getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock)) return null;
        BlockPos head = org.overengineer.bettacraft.filter.MultiblockFilter.headNear(level, pos);
        if (head == null || !(level.getBlockEntity(head) instanceof org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity h)) return null;
        CompoundTag out = new CompoundTag();
        out.putString("mbf_problem", h.problem().name().toLowerCase(java.util.Locale.ROOT));
        out.putInt("mbf_chambers", h.chambers());
        out.putLong("mbf_clean", Math.round(h.cleanBlocks()));
        out.putInt("mbf_flow", h.flow());
        out.putInt("mbf_heaters", h.heaterCount());
        out.putInt("mbf_heat", h.heatBlocks());
        out.putInt("mbf_coolers", h.coolerCount());
        out.putInt("mbf_cool", h.coolBlocks());
        out.putInt("mbf_tanks", h.tanks().size());
        out.putBoolean("mbf_heat_no_power", h.heatNoPower());
        out.putInt("mbf_ignored", h.ignoredSegments().size());
        out.putBoolean("mbf_seg_off", h.segmentsOff());
        if (s.getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock f && f.part().segment()) {
            out.putString("mbf_segment", f.part() == org.overengineer.bettacraft.filter.FilterPartBlock.Part.POND_COOLER ? "cooler" : "heater");
            out.putBoolean("mbf_seg_counted", !h.ignoredSegments().contains(pos));
        }
        ListTag ponds = new ListTag();
        for (var l : h.pondLinks()) {
            CompoundTag e = new CompoundTag();
            e.putString("at", l.pump().getX() + " " + l.pump().getY() + " " + l.pump().getZ());
            e.putInt("pct", l.percent());
            e.putLong("clean", Math.round(l.clean()));
            e.putLong("heat", Math.round(l.heat() + l.cool()));
            e.putBoolean("cooling", l.cool() > 0);
            ponds.add(e);
        }
        out.put("mbf_ponds", ponds);
        return out;
    }

    /** External filter block or cabinet: heaters, attached tank, storage; null for other block entities. */
    public static CompoundTag filter(ServerLevel level, BlockEntity be) {
        if (!(be instanceof FilterHost host)) return null;
        // M69.5: a row of joined cabinets is one cabinet: every block of it shows the content of the whole row; M79.5: under a
        // tank the whole group (every cabinet under that tank, any shape)
        List<CabinetBlockEntity> row = be instanceof CabinetBlockEntity first ? cabinets(level, first) : List.of();
        FilterHost f = host;
        for (CabinetBlockEntity x : row) {
            if (x.hasFilter()) {
                f = x; // the block whose filter pumps into the tank (the first of the row with one)
                break;
            }
        }
        CompoundTag out = new CompoundTag();
        out.putBoolean("has_filter", f.hasFilter());
        int heaters = 0, heat = 0, coolers = 0, cool = 0;
        for (FilterHost x : row.isEmpty() ? List.of(host) : List.<FilterHost>copyOf(row)) {
            heaters += x.heaterCount() - x.coolerCount();
            heat += x.heaterBlocks();
            coolers += x.coolerCount();
            cool += x.coolerBlocks();
        }
        out.putInt("heaters", heaters);
        out.putInt("heat", heat);
        out.putInt("coolers", coolers);
        out.putInt("cool", cool);
        if (row.size() > 1) out.putInt("row", row.size());
        if (!row.isEmpty()) { // M79.6: the group's heater places (2 per external filter) and how many are used
            out.putInt("heater_places", org.overengineer.bettacraft.equipment.CabinetHeaters.places(row));
            out.putInt("heaters_in", org.overengineer.bettacraft.equipment.CabinetHeaters.count(row));
        }
        if (be instanceof CabinetBlockEntity first && row.size() > 1 && org.overengineer.bettacraft.equipment.CabinetGroup.tankAbove(level, first) != null) {
            out.putInt("group", row.size()); // M79.5: the cabinets under the tank, their filters and intake sponges
            out.putInt("group_filters", org.overengineer.bettacraft.equipment.CabinetGroup.withFilter(row).size());
            out.putInt("group_sponged", org.overengineer.bettacraft.equipment.CabinetGroup.sponged(row));
        }
        TankBlockEntity c = FilterHost.tankOf(level, f.tankBlockPos());
        boolean attached = c != null && TankEquipment.filters(level, c).contains(f);
        out.putBoolean("attached", attached);
        if (be instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity ef) {
            out.putBoolean("filter_block", true); // M62: a filter block that feeds no tank explains the sneak-click
            if (attached && ef.below() > 0) out.putInt("below", ef.below());
            // M72: on the lines of a pond pump it does nothing (ponds need a multiblock filter)
            if (!attached && org.overengineer.bettacraft.pond.PondDevices.pondOfExternalFilter(level, be.getBlockPos()) != null) out.putBoolean("pond_ext", true);
        }
        if (attached) {
            out.putString("tank", c.getTank().name());
            if (TankPower.filterRequired()) out.putBoolean("unpowered", !c.filterPowered());
        }
        if (f instanceof org.overengineer.bettacraft.winding.Windable w) putSpring(out, w); // M37
        if (be instanceof CabinetBlockEntity) {
            CabinetBlockEntity cab = (CabinetBlockEntity) f;
            for (CabinetBlockEntity x : row) {
                if (x.driveSide() != org.overengineer.bettacraft.equipment.DriveSide.NONE) {
                    cab = x; // the block with the Create shaft
                    break;
                }
            }
            // M41: the Create shaft on its drive side
            org.overengineer.bettacraft.tank.TankDrive.Bridge drive = org.overengineer.bettacraft.tank.TankDrive.BRIDGE;
            if (drive != null && cab.driveSide() != org.overengineer.bettacraft.equipment.DriveSide.NONE) {
                out.putString("drive", cab.driveSide().id());
                double fe = drive.cabinetFe(cab);
                out.putInt("drive_fe", fe < 0 ? -1 : (int) Math.round(fe));
                out.putBoolean("drive_overstressed", drive.cabinetOverstressed(cab));
            }
            int n = 0;
            for (CabinetBlockEntity x : row) for (int i = 0; i < x.storage().getSlots(); i++) n += x.storage().getStackInSlot(i).getCount();
            out.putInt("storage", n);
            for (CabinetBlockEntity x : row) {
                if (x.hasSump()) {
                    cab = x; // the block with the sump
                    break;
                }
            }
            if (cab.hasSump() && org.overengineer.bettacraft.equipment.Sump.enabled()) { // M49: the sump and its chambers
                var ch = org.overengineer.bettacraft.equipment.Sump.read(cab.sumpItem());
                int h = 0;
                for (int i = 0; i < 2; i++) if (!ch.get(org.overengineer.bettacraft.equipment.Sump.HEATER0 + i).isEmpty()) h++;
                int m = 0;
                for (int i = 0; i < 2; i++) if (!ch.get(org.overengineer.bettacraft.equipment.Sump.MEDIA0 + i).isEmpty()) m++;
                out.putIntArray("sump", new int[]{h, ch.get(org.overengineer.bettacraft.equipment.Sump.SKIMMER).isEmpty() ? 0 : 1, m,
                        ch.get(org.overengineer.bettacraft.equipment.Sump.ALGAE).getCount(), ch.get(org.overengineer.bettacraft.equipment.Sump.LIGHT).isEmpty() ? 0 : 1});
            }
        }
        return out;
    }

    /**
     * M79.5: the cabinets an overlay shows as one: under a tank its group ({@link org.overengineer.bettacraft.equipment.CabinetGroup}:
     * every cabinet under that tank), else the row of joined cabinets ({@link #cabinetRow}).
     */
    public static List<CabinetBlockEntity> cabinets(net.minecraft.world.level.Level level, CabinetBlockEntity cab) {
        if (org.overengineer.bettacraft.equipment.CabinetGroup.tankAbove(level, cab) != null) return org.overengineer.bettacraft.equipment.CabinetGroup.of(level, cab);
        return cabinetRow(level, cab);
    }

    /**
     * M69.5: the row of joined cabinets {@code cab} belongs to (side by side, facing the same way: {@link CabinetBlock#LEFT} /
     * {@link CabinetBlock#RIGHT}), from the left; at most {@link org.overengineer.bettacraft.equipment.CabinetFront#MAX_ROW} blocks.
     */
    public static List<CabinetBlockEntity> cabinetRow(net.minecraft.world.level.Level level, CabinetBlockEntity cab) {
        net.minecraft.world.level.block.state.BlockState s = cab.getBlockState();
        if (!(s.getBlock() instanceof CabinetBlock)) return List.of(cab);
        net.minecraft.core.Direction left = CabinetBlock.left(s.getValue(CabinetBlock.FACING));
        net.minecraft.core.BlockPos start = cab.getBlockPos();
        int max = org.overengineer.bettacraft.equipment.CabinetFront.MAX_ROW;
        for (int i = 0; i < max && level.getBlockState(start).getBlock() instanceof CabinetBlock && level.getBlockState(start).getValue(CabinetBlock.LEFT)
                && level.isLoaded(start.relative(left)); i++) start = start.relative(left);
        List<CabinetBlockEntity> out = new ArrayList<>();
        net.minecraft.core.BlockPos p = start;
        for (int i = 0; i < max; i++) {
            if (!level.isLoaded(p) || !(level.getBlockEntity(p) instanceof CabinetBlockEntity x)) break;
            out.add(x);
            if (!level.getBlockState(p).getValue(CabinetBlock.RIGHT)) break;
            p = p.relative(left.getOpposite());
        }
        if (!out.contains(cab)) return List.of(cab);
        return out;
    }

    /**
     * M69.5: the one entry point of every overlay for a block of ours that is no tank (Jade, WTHIT and The One Probe ask the same,
     * so every block shows the same in all three): the cabinet or external filter, the culture tub, the spring of a device or of the
     * multiblock filter it belongs to, the water devices, the pipes and the energy and fluid stores of the device
     * ({@link #device}). Null for blocks of other mods, for the tank ({@link #tank}) and when there is nothing to show.
     */
    public static CompoundTag block(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null || !level.isLoaded(pos)) return null;
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
        if (!ours(s) || s.getBlock() instanceof org.overengineer.bettacraft.tank.TankBlock) return null;
        BlockEntity be = level.getBlockEntity(pos);
        CompoundTag out = new CompoundTag();
        CompoundTag f = filter(level, be);
        if (f != null) out.merge(f);
        else {
            CompoundTag c = culture(level, be);
            if (c != null) out.merge(c);
            CompoundTag cj = cultureJars(level, be); // M79.6
            if (cj != null) out.merge(cj);
            CompoundTag sp = spring(level, pos, be);
            if (sp != null) out.merge(sp);
        }
        CompoundTag p = pipe(level, pos);
        if (p != null) out.merge(p);
        CompoundTag mb = multiblockFilter(level, pos, s); // M72
        if (mb != null) out.merge(mb);
        if (be instanceof org.overengineer.bettacraft.pond.PondPumpBlockEntity pump) out.merge(pond(level, pump)); // M71 part D
        if (be instanceof org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity wf) out.merge(waterFeature(wf)); // M74
        CompoundTag plant = pondPlant(level, pos, s, true);
        if (plant != null) out.merge(plant);
        device(out, level, pos, s, be);
        // M69.5 point 14: the drive adapter (Create): what Create's goggles show (no tank, idle, charging, overstressed)
        org.overengineer.bettacraft.tank.TankDrive.Bridge drive = org.overengineer.bettacraft.tank.TankDrive.BRIDGE;
        int[] adapter = drive == null ? null : drive.adapterState(level, pos);
        if (adapter != null) {
            out.putInt("adapter_state", adapter[0]);
            out.putInt("adapter_fe", adapter[1]);
        }
        // M69.5 point 13: a device that stands still for lack of power says so (an attached filter's own line is "unpowered")
        if (!out.getBooleanOr("unpowered", false) && org.overengineer.bettacraft.tank.PowerLook.lacksPower(level, pos, s, be)) out.putBoolean("no_power", true);
        return out.isEmpty() ? null : out;
    }

    /**
     * M69.5: the client's share of {@link #block} for an overlay whose server data only reaches block entities (WTHIT): a device of
     * ours without a block entity (a light on a tank, a heat mat) gets its "no power" from the client's tank state (the power-group
     * mask the tank syncs, {@link org.overengineer.bettacraft.tank.PowerLook}), the same rule as on the server. {@code d} (the
     * server's tag or null) is returned as it is for every other block.
     */
    @javax.annotation.Nullable
    public static CompoundTag clientBlock(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState s,
                                          @javax.annotation.Nullable CompoundTag d) {
        if (level == null || pos == null || !ours(s) || level.getBlockEntity(pos) != null) return d;
        if (d != null && (d.getBooleanOr("no_power", false) || d.getBooleanOr("unpowered", false))) return d;
        if (!org.overengineer.bettacraft.tank.PowerLook.lacksPower(level, pos, s, null)) return d;
        CompoundTag out = d == null ? new CompoundTag() : d.copy();
        out.putBoolean("no_power", true);
        return out;
    }

    /**
     * M71 part D: the pond pump: its status and the main values of its pond ({@code pond_*}); a second pump names the first.
     */
    public static CompoundTag pond(ServerLevel level, org.overengineer.bettacraft.pond.PondPumpBlockEntity be) {
        CompoundTag out = new CompoundTag();
        if (!org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.PONDS)) {
            out.putString("pond_status", "disabled");
            return out;
        }
        var snap = org.overengineer.bettacraft.pond.PondSnapshot.of(be);
        out.putString("pond_status", snap.status().key());
        if (snap.primary() != null) out.putLong("pond_primary", snap.primary().asLong());
        out.putInt("pond_max", org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.POND_MAX_WATER_BLOCKS, 1024));
        // M74: the roles of the pump's sides and the lines at them, the filters with only one way, the water features
        if (org.overengineer.bettacraft.pond.PondDevices.enabled()) {
            int[] faces = new int[6], lanes = new int[6];
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) faces[dir.get3DDataValue()] = be.role(dir).ordinal();
            int wrong = 0;
            for (org.overengineer.bettacraft.pond.PondLines.Lane l : be.devices().lanes()) {
                lanes[l.face().get3DDataValue()]++;
                if (l.use() == org.overengineer.bettacraft.pond.PondLines.Use.WRONG || l.use() == org.overengineer.bettacraft.pond.PondLines.Use.UNSET) wrong++;
            }
            out.putIntArray("pond_faces", faces);
            out.putIntArray("pond_face_lanes", lanes);
            out.putInt("pond_lanes_wrong", wrong);
            out.putInt("pond_filter_issues", be.devices().issues().size());
            var wf = be.waterFeatures();
            out.putInt("pond_features", be.devices().features().size());
            out.putInt("pond_features_running", wf.running());
            out.putFloat("pond_features_o2", Math.round(wf.oxygen() * 10) / 10F);
            out.putBoolean("pond_features_no_power", wf.noPower());
        }
        if (snap.status() != org.overengineer.bettacraft.pond.PondStatus.POND) return out;
        out.putInt("pond_water", snap.waterBlocks());
        out.putInt("pond_depth", snap.depth());
        out.putInt("pond_surface", snap.surface());
        out.putInt("pond_animals", snap.animals());
        out.putInt("pond_plants", snap.plants());
        out.putFloat("pond_temp", Math.round(snap.waterTemp() * 10) / 10F);
        if (!Float.isNaN(snap.airTemp())) out.putFloat("pond_air", Math.round(snap.airTemp() * 10) / 10F);
        out.putFloat("pond_quality", snap.quality());
        out.putFloat("pond_nitrate", Math.round(snap.nitrate() * 10) / 10F);
        if (!Float.isNaN(snap.oxygen())) out.putFloat("pond_oxygen", Math.round(snap.oxygen() * 10) / 10F);
        out.putFloat("pond_salinity", Math.round(snap.salinity() * 10) / 10F);
        out.putDouble("pond_level", Math.round(snap.levelPct() * 10) / 10.0);
        out.putBoolean("pond_frozen", snap.frozen());
        out.putBoolean("pond_crowded", snap.crowded());
        out.putBoolean("pond_bad", org.overengineer.bettacraft.pond.PondCare.waterBad(be));
        out.putInt("pond_filters", snap.filters());
        out.putInt("pond_ext_off", snap.externalFilters()); // M72: external filters do nothing for a pond
        out.putInt("pond_heaters", snap.heaters());
        out.putInt("pond_air_pumps", snap.airPumps());
        out.putInt("pond_lines", snap.lines());
        out.putLong("pond_clean", Math.round(snap.filterBlocks()));
        return out;
    }

    /** M74: a water feature: its kind, state, flow, where its water comes from and its pond's pump ({@code wf_*}). */
    public static CompoundTag waterFeature(org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity be) {
        CompoundTag out = new CompoundTag();
        out.putString("wf_kind", be.kind().key());
        out.putString("wf_state", be.state().key());
        out.putInt("wf_flow", be.flow());
        out.putString("wf_source", be.source().name().toLowerCase(java.util.Locale.ROOT));
        if (be.pump() != null) out.putLong("wf_pump", be.pump().asLong());
        out.putInt("wf_cascade", be.cascade());
        return out;
    }

    /**
     * M71 part D: a pond plant block (its root carries the age) or an aquarium plant or coral planted in a pond: the species,
     * the stage and whether it grows in a working pond ({@code pp_*}). {@code server}: with the pond and why it rests; on the
     * client (WTHIT has no server data for blocks without a block entity) only a guess whether it stands in a pond. Null for
     * other blocks.
     */
    @javax.annotation.Nullable
    public static CompoundTag pondPlant(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState s, boolean server) {
        CompoundTag out = new CompoundTag();
        if (s.getBlock() instanceof org.overengineer.bettacraft.pond.plants.PondPlantBlock b) {
            var p = b.plant();
            BlockPos root = b.root(s, pos);
            net.minecraft.world.level.block.state.BlockState rs = level.getBlockState(root);
            int age = rs.hasProperty(org.overengineer.bettacraft.pond.plants.PondPlantBlock.AGE) ? rs.getValue(org.overengineer.bettacraft.pond.plants.PondPlantBlock.AGE)
                    : s.getValue(org.overengineer.bettacraft.pond.plants.PondPlantBlock.AGE);
            out.putString("pp", p.id());
            out.putInt("pp_age", age);
            if (server) {
                var pond = org.overengineer.bettacraft.pond.plants.PondPlantLife.pondOf(level, root, p);
                out.putString("pp_pond", pond == null ? "none" : pondPlantReason(level, root, p, pond));
                if (pond != null) out.putFloat("pp_temp", Math.round(pond.waterTemp() * 10) / 10F);
            } else {
                out.putString("pp_pond", PondClientGuess.inPond(level, root) ? "pond" : "none");
            }
            return out;
        }
        org.overengineer.bettacraft.plants.PlantSpecies sp = null;
        boolean small = false;
        if (s.getBlock() instanceof org.overengineer.bettacraft.plants.wild.WildPlantBlock w && s.getValue(org.overengineer.bettacraft.plants.wild.WildPlantBlock.PLANTED)) {
            sp = w.species(s);
            small = s.getValue(org.overengineer.bettacraft.plants.wild.WildPlantBlock.TRIMMED);
        } else if (s.getBlock() instanceof org.overengineer.bettacraft.reef.WildCoralBlock c && s.getValue(org.overengineer.bettacraft.reef.WildCoralBlock.PLANTED)) {
            sp = c.species();
            small = s.getValue(org.overengineer.bettacraft.reef.WildCoralBlock.TRIMMED);
        }
        if (sp == null) return null;
        out.putString("pa", sp.id());
        out.putBoolean("pa_small", small);
        out.putBoolean("pa_coral", sp.marine());
        if (server) {
            var pond = org.overengineer.bettacraft.pond.Ponds.at(level, pos);
            if (pond == null) out.putString("pp_pond", "none");
            else {
                double rate = org.overengineer.bettacraft.pond.plants.PondAquaticPlants.rate(sp, pond, level.getMaxLocalRawBrightness(pos));
                out.putString("pp_pond", rate > 0 ? "grows" : pond.frozen() ? "ice" : "rests");
                out.putFloat("pp_temp", Math.round(pond.waterTemp() * 10) / 10F);
            }
        } else {
            out.putString("pp_pond", PondClientGuess.inPond(level, pos) ? "pond" : "none");
        }
        return out;
    }

    private static String pondPlantReason(net.minecraft.world.level.Level level, BlockPos root, org.overengineer.bettacraft.pond.plants.PondPlant p,
                                          org.overengineer.bettacraft.pond.Ponds.PondView pond) {
        if (!org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.POND_PLANTS)) return "off";
        if (pond.frozen()) return "ice";
        if (pond.salinityPpt() > p.saltMax()) return "salt";
        if (org.overengineer.bettacraft.pond.plants.PondPlantLife.temperatureFactor(p, pond.waterTemp()) <= 0) return "temp";
        int light = org.overengineer.bettacraft.pond.plants.PondPlantLife.light(level, root, p);
        if (org.overengineer.bettacraft.pond.plants.PondPlantLife.rate(p, pond, light) <= 0) return "light";
        return "grows";
    }

    /** M69.5: a block of this mod. */
    public static boolean ours(net.minecraft.world.level.block.state.BlockState s) {
        return org.overengineer.bettacraft.BettaCraft.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace());
    }

    /**
     * M69.5: the energy and fluid stores a device offers other mods (their own bars are hidden on our blocks, so the amounts are our
     * lines, shown while sneaking): {@code dev_fe} / {@code dev_fe_cap} and {@code dev_fluids} (fluid, amount, capacity per tank).
     * Not for the blocks that show a store of their own (a cabinet or external filter: the tank's store; the culture tub: its
     * water), not for pipes (they carry water, they store none) and not for blocks without a block entity (a light's energy is
     * the tank's store). A part of the multiblock filter shows the stores of its pump head.
     */
    private static void device(CompoundTag out, ServerLevel level, BlockPos pos, net.minecraft.world.level.block.state.BlockState s, BlockEntity be) {
        if (be == null && !(s.getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock)) return;
        if (be instanceof FilterHost || be instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity || org.overengineer.bettacraft.plumbing.Pipes.isPipe(s)) return;
        if (be instanceof org.overengineer.bettacraft.pond.PondPumpBlockEntity) return; // M71 part D: its fill handler is the pond's level, shown as such
        BlockPos at = pos;
        if (s.getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock) {
            BlockPos head = org.overengineer.bettacraft.filter.MultiblockFilter.headNear(level, pos);
            if (head == null) return;
            at = head;
        }
        var platform = org.overengineer.bettacraft.platform.Platform.get();
        var energy = platform.energyStorage(level, at, null);
        if (energy != null && energy.getMaxEnergyStored() > 0) {
            out.putLong("dev_fe", energy.getEnergyStored());
            out.putLong("dev_fe_cap", energy.getMaxEnergyStored());
        }
        var fluids = platform.fluidHandler(level, at, null);
        if (fluids != null) {
            ListTag l = new ListTag();
            for (int i = 0; i < fluids.getTanks() && l.size() < 4; i++) {
                int cap = fluids.getTankCapacity(i);
                if (cap <= 0) continue;
                var st = fluids.getFluidInTank(i);
                CompoundTag t = new CompoundTag();
                t.putString("fluid", st.isEmpty() ? "" : st.getDescriptionId());
                t.putLong("n", st.isEmpty() ? 0 : st.getAmount());
                t.putLong("cap", cap);
                l.add(t);
            }
            if (!l.isEmpty()) out.put("dev_fluids", l);
        }
    }

    /**
     * M69.5: an animal or mob that is no betta and no aquarist: one of ours (tankmates, frogs, terrarium animals, wild critters) or
     * any mob living in a tank (mobs in glass, animals of other mods): sex, life stage, health and the tank it lives in. Null for
     * other entities.
     */
    public static CompoundTag animal(Entity e) {
        if (e == null || e instanceof BettaEntity || e instanceof org.overengineer.bettacraft.aquarist.AquaristEntity) return null;
        boolean inTank = TankInhabitants.hasTankRef(e);
        boolean own = org.overengineer.bettacraft.BettaCraft.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace());
        // M71 part D: an animal of another mod or vanilla in a pond is cared for there too
        boolean inPond = !inTank && e.level() instanceof ServerLevel pl0 && org.overengineer.bettacraft.pond.PondCare.pondAnimal(e)
                && org.overengineer.bettacraft.pond.Ponds.at(pl0, e.blockPosition()) != null;
        if (!own && !inTank && !inPond) return null;
        if (!(e instanceof LivingEntity le)) return null;
        CompoundTag out = new CompoundTag();
        out.putBoolean("in_tank", inTank);
        float health = le.getHealth() / Math.max(1F, le.getMaxHealth());
        if (e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m) {
            out.putString("sex", m.isFemale() ? "female" : "male");
            out.putString("stage", m.lifeStage().id());
            health = Math.min(m.health().healthFraction(BettaCare.params()), health);
            out.putBoolean("sick", m.health().isSick());
            var lb = m.livebearerGenome();
            if (lb != null) {
                out.put("lb", lb.save());
                out.putBoolean("endler", m.species() == org.overengineer.bettacraft.tankmates.TankmateSpecies.ENDLER_GUPPY);
            }
        } else {
            if (e instanceof org.overengineer.bettacraft.terrarium.HerpEntity h) out.putString("sex", h.isFemale() ? "female" : "male");
            else if (e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity f) out.putString("sex", f.isFemale() ? "female" : "male");
            out.putString("stage", le.isBaby() ? org.overengineer.bettacraft.entity.betta.LifeStage.JUVENILE.id() : org.overengineer.bettacraft.entity.betta.LifeStage.ADULT.id());
        }
        out.putFloat("health", health);
        if (!inTank && e.level() instanceof ServerLevel pl) putPond(out, pl, e); // M71 part D
        if (inTank && e.level() instanceof ServerLevel level) {
            var ref = org.overengineer.bettacraft.registry.ModAttachments.TANK_REF.get(e);
            TankBlockEntity c = level.isLoaded(ref.controller()) ? TankMultiblock.getController(level, ref.controller()) : null;
            if (c != null) {
                out.putString("tank", c.getTank().name());
                out.putString("kind", c.getTank().terrariumMode().id());
            }
        }
        return out;
    }

    /** M37: a device with a spring (food maker, fertilizer maker, osmosis, water devices, filter pump head); null otherwise. */
    /**
     * M68: what the pipes at {@code pos} move now, mB per second (one value per pipe: a single pipe, or each slot of a bundle; -1 for
     * an empty slot), from their networks ({@link org.overengineer.bettacraft.plumbing.PipeNetwork#flow}).
     */
    public static CompoundTag pipe(ServerLevel level, net.minecraft.core.BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
        if (!org.overengineer.bettacraft.plumbing.Pipes.isPipe(s)) return null;
        int[] flows;
        ListTag roles = new ListTag(); // M68 part B: the role of each pipe's network (the four lines of the water change controller share two rings)
        if (s.getBlock() instanceof org.overengineer.bettacraft.plumbing.PipeBlock) {
            var n = org.overengineer.bettacraft.plumbing.PipeNetwork.of(level, pos, 0);
            flows = new int[]{n == null ? 0 : n.flow(level) * 20};
            roles.add(StringTag.valueOf(n == null || n.role() == null ? "" : n.role().key()));
        } else {
            int[] slots = org.overengineer.bettacraft.plumbing.Pipes.slotsAt(level, pos);
            flows = new int[slots.length];
            for (int i = 0; i < slots.length; i++) {
                if (!org.overengineer.bettacraft.plumbing.PipeSlots.present(slots[i])) {
                    flows[i] = -1;
                    roles.add(StringTag.valueOf(""));
                    continue;
                }
                var n = org.overengineer.bettacraft.plumbing.PipeNetwork.of(level, pos, i);
                flows[i] = n == null ? 0 : n.flow(level) * 20;
                roles.add(StringTag.valueOf(n == null || n.role() == null ? "" : n.role().key()));
            }
        }
        CompoundTag out = new CompoundTag();
        out.putIntArray("pipe_flow", flows);
        out.put("pipe_role", roles);
        return out;
    }

    /**
     * M68 part B: the water devices: the water change controller (status, what it serves, its ports, warnings), the level sensor (its
     * target, how far below, the redstone signal, whether a controller tops off its tank). Added to the spring's data.
     */
    private static void putWaterDevice(CompoundTag out, BlockEntity be) {
        if (be instanceof org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity w) {
            out.putString("wc_status", w.status().name());
            out.putLong("wc_pending", w.pendingMb());
            out.putInt("wc_last", w.lastMb());
            out.putInt("wc_top", w.lastTopOff());
            out.putInt("wc_tanks", w.tanks());
            out.putInt("wc_filter", w.filterTanks());
            out.putInt("wc_sensors", w.sensors());
            out.putInt("wc_flags", w.flags());
        } else if (be instanceof org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity s) {
            out.putString("ls_status", s.status().name());
            out.putInt("ls_target", s.target());
            out.putLong("ls_missing", s.missingMb());
            out.putBoolean("ls_served", s.served());
        }
    }

    public static CompoundTag spring(ServerLevel level, BlockEntity be) {
        return spring(level, be == null ? null : be.getBlockPos(), be);
    }

    /** M69.5: also for a block without a block entity (the inlet and outlet of the multiblock filter: their pump head's spring). */
    public static CompoundTag spring(ServerLevel level, BlockPos pos, BlockEntity be) {
        org.overengineer.bettacraft.winding.Windable w = be instanceof org.overengineer.bettacraft.winding.Windable x ? x
                : level == null || pos == null ? null : org.overengineer.bettacraft.winding.Winding.find(level, pos);
        CompoundTag out = new CompoundTag();
        if (w != null) putSpring(out, w);
        if (be != null) putWaterDevice(out, be); // M68 part B
        return out.isEmpty() ? null : out;
    }

    private static void putSpring(CompoundTag out, org.overengineer.bettacraft.winding.Windable w) {
        int pct = org.overengineer.bettacraft.winding.Winding.shown(w);
        if (pct < 0) return;
        out.putInt("spring", pct);
        if (org.overengineer.bettacraft.tank.TankStore.feedsTank(w)) { // M67: a cabinet or external filter shows the tank's store
            var c = org.overengineer.bettacraft.tank.TankStore.tankOf(((BlockEntity) w).getLevel(), w);
            if (c != null) {
                out.putBoolean("spring_store", true);
                out.putString("spring_hours", org.overengineer.bettacraft.tank.TankStore.hours(c));
                out.putLong("store_fe", c.getTank().powerBuffer());
                out.putLong("store_cap", TankPower.capacity(c));
            }
            return;
        }
        out.putString("spring_hours", org.overengineer.bettacraft.winding.Winding.hours(w.windStore()));
    }

    /** M79.9: an animal of the tank's list counts as hungry below half of its satiation (more than half of its hunger scale). */
    static final float HUNGRY_BELOW = 0.5F;

    /**
     * M79.9: whether an animal of the list (not a betta or tankmate) is more than half hungry: a terrarium animal by its days since
     * the last meal against the days it starves after, an animal of another mod with a profile by its health timers; an animal
     * without hunger (a Minecraft pet without a profile) never.
     */
    static boolean hungry(LivingEntity e) {
        if (e instanceof org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity a) return a.satiation() < HUNGRY_BELOW;
        var profile = org.overengineer.bettacraft.foreign.ForeignProfiles.of(e.getType());
        if (profile == null) return false;
        return org.overengineer.bettacraft.foreign.ForeignCare.health(e).satiation(org.overengineer.bettacraft.foreign.ForeignCare.params(profile)) < HUNGRY_BELOW;
    }

    /** Betta: care state (only meaningful in a tank), stage progress, genotype, generation. */
    public static CompoundTag betta(BettaEntity b) {
        BettaHealth.Params p = BettaCare.params();
        CompoundTag out = new CompoundTag();
        out.putBoolean("in_tank", b.isInTank() || TankInhabitants.hasTankRef(b));
        out.putFloat("progress", (float) b.stageProgress());
        out.putFloat("health", Math.min(b.health().healthFraction(p), b.getHealth() / b.getMaxHealth()));
        out.putFloat("satiation", b.health().satiation(p));
        out.putBoolean("hungry", b.health().isHungry(p));
        out.putBoolean("sick", b.health().isSick());
        // M22.3: the genotype only once analysed with the magnifier
        if (org.overengineer.bettacraft.genetics.GeneVisibility.visible(b.getBettaData().analysed())) out.put("genotype", b.genotype().save());
        else out.putBoolean("genes_unknown", true);
        out.putInt("generation", b.getBettaData().generation());
        out.putBoolean("flaring", b.isFlaring());
        out.putBoolean("trained", b.breeding().isTrained() && !b.isFemale());
        if (!out.getBooleanOr("in_tank", false) && b.level() instanceof ServerLevel level) putPond(out, level, b); // M71 part D
        return out;
    }

    /** M71 part D: an animal in the water of a working pond: {@code in_pond} and the pond's water temperature and pump. */
    private static void putPond(CompoundTag out, ServerLevel level, Entity e) {
        if (!org.overengineer.bettacraft.pond.PondCare.pondAnimal(e)) return;
        var pond = org.overengineer.bettacraft.pond.Ponds.at(level, e.blockPosition());
        if (pond == null) return;
        out.putBoolean("in_pond", true);
        out.putFloat("pond_temp", Math.round(pond.waterTemp() * 10) / 10F);
        out.putLong("pond_pump", pond.pumpPos().asLong());
    }
}
