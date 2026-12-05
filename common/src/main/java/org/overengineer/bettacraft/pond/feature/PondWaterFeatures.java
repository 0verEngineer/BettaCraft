package org.overengineer.bettacraft.pond.feature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.filter.FilterPartBlock;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.filter.MultiblockFilter;
import org.overengineer.bettacraft.plumbing.DeviceEnergy;
import org.overengineer.bettacraft.plumbing.PipeBlock;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.PipePorts;
import org.overengineer.bettacraft.plumbing.Pipes;
import org.overengineer.bettacraft.pond.PondLines;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondScan;

/**
 * M74 ({@code features.ponds.waterFeatures}): the water features of a pond. Found with the pond's devices ({@code PondDevices}):
 * <ul>
 * <li>on a line at a side of the pump with the role "water feature": the pump feeds them, each with its share of the line's pipe
 * rate (at most {@code ponds.waterFeatureFlow}); with {@code power.costs} on the pump pays {@code ponds.waterFeatureFe} FE per tick
 * for each from its own store, without it they stand still;</li>
 * <li>on the line of a multiblock filter's outlet (or right in front of it): the filter's return feeds them, with its flow for the
 * pond (shared); they run while the filter pumps for the pond.</li>
 * </ul>
 * A feature counts for the pond only when its water falls into it ({@link #landing}): a spout's and a waterfall's into the first
 * water of the column in front of it (a waterfall stone found there instead, up to {@link WaterFeatureKind#CASCADE_DROP} lower, is the
 * next step of a cascade and runs with it), a fountain stands in the pond's water. Each care step of the pond sets every feature's
 * state ({@link WaterFeatureBlockEntity#feed}) and gives the pond its aeration ({@link #step}).
 */
public final class PondWaterFeatures {
    private PondWaterFeatures() {}

    /** The extra weight of each further stone of a cascade, and the most a cascade weighs. */
    public static final double CASCADE_STEP = 0.5, CASCADE_MAX = 3.0;

    /** A feature on a line of the pond: fed by the pump ({@code line}) or by a filter ({@code filter}); {@code chain}: the cascade. */
    public record Feed(List<WaterFeatureBlockEntity> chain, WaterFeatureBlockEntity.Source source, @Nullable PipeNetwork line,
                       @Nullable FilterPumpHeadBlockEntity filter, Landing landing) {
        public WaterFeatureBlockEntity first() {
            return chain.getFirst();
        }
    }

    /** Where a feature's water goes: whether into the pond ({@code pond}), the height of the surface, and the cascade below it. */
    public record Landing(boolean pond, double surfaceY, List<WaterFeatureBlockEntity> chain) {}

    public static boolean enabled() {
        return Features.enabled(Feature.POND_WATER_FEATURES);
    }

    /**
     * The features fed by the pump's water feature lines and by the outlets of {@code filters} (the pond's counted filters). M76 (N6):
     * every stone counts once: a lower stone of a cascade is fed with the cascade (its top stone's feed), also when it has a pipe of
     * its own (it used to be fed twice and its oxygen counted twice); a stone two cascades fall into belongs to the first of them.
     */
    public static List<Feed> find(Level level, PondPumpBlockEntity be, List<PondLines.Lane> lanes, List<FilterPumpHeadBlockEntity> filters) {
        List<Feed> found = new ArrayList<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        for (PondLines.Lane l : lanes) {
            if (l.use() != PondLines.Use.FEATURE) continue;
            for (WaterFeatureBlockEntity f : on(level, l.network())) {
                if (!seen.add(f.getBlockPos())) continue;
                Landing ld = landing(level, be, f);
                found.add(new Feed(ld.chain(), WaterFeatureBlockEntity.Source.PUMP, l.network(), null, ld));
            }
        }
        if (level instanceof ServerLevel sl) filterFeeds(level, sl, be, filters, seen, found);
        return once(found);
    }

    /** M76 (N6): the feeds with every stone in one of them: lower stones of a cascade are no feeds of their own, no stone in two chains. */
    static List<Feed> once(List<Feed> found) {
        java.util.Set<WaterFeatureBlockEntity> lower = new java.util.HashSet<>();
        for (Feed f : found) lower.addAll(f.chain().subList(1, f.chain().size()));
        java.util.Set<WaterFeatureBlockEntity> taken = new java.util.HashSet<>();
        List<Feed> out = new ArrayList<>();
        for (Feed f : found) {
            if (lower.contains(f.first()) || !taken.add(f.first())) continue;
            List<WaterFeatureBlockEntity> chain = new ArrayList<>();
            chain.add(f.first());
            for (WaterFeatureBlockEntity x : f.chain().subList(1, f.chain().size())) {
                if (!taken.add(x)) break; // the rest of this cascade is fed by another one
                chain.add(x);
            }
            if (chain.size() == f.chain().size()) out.add(f);
            else {
                Landing ld = new Landing(f.landing().pond(), f.landing().surfaceY(), List.copyOf(chain));
                out.add(new Feed(ld.chain(), f.source(), f.line(), f.filter(), ld));
            }
        }
        return out;
    }

    private static void filterFeeds(Level level, ServerLevel sl, PondPumpBlockEntity be, List<FilterPumpHeadBlockEntity> filters, java.util.Set<BlockPos> seen,
                                    List<Feed> out) {
        for (FilterPumpHeadBlockEntity h : filters) {
            if (h.isRemoved()) continue;
            for (BlockPos o : h.structure(sl).outlets()) {
                BlockState cs = level.getBlockState(o);
                if (!(cs.getBlock() instanceof FilterPartBlock)) continue;
                PipePorts.Line line = PipePorts.line(level, o, cs.getValue(FilterPartBlock.FACING));
                List<WaterFeatureBlockEntity> fs = new ArrayList<>();
                if (line.network() != null && !line.shortCircuit()) fs.addAll(on(level, line.network()));
                else if (line.direct() != null && level.getBlockEntity(line.direct()) instanceof WaterFeatureBlockEntity f) fs.add(f);
                for (WaterFeatureBlockEntity f : fs) {
                    if (!seen.add(f.getBlockPos())) continue;
                    Landing ld = landing(level, be, f);
                    out.add(new Feed(ld.chain(), WaterFeatureBlockEntity.Source.FILTER, null, h, ld));
                }
            }
        }
    }

    /** The features joined to the pipes of {@code net} (a pipe joined towards a feature's pipe side). */
    public static List<WaterFeatureBlockEntity> on(Level level, PipeNetwork net) {
        List<WaterFeatureBlockEntity> out = new ArrayList<>();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < net.size(); i++) {
            BlockPos node = net.node(i);
            BlockState ns = level.getBlockState(node);
            int sides = Pipes.joinedSides(level, node, ns, ns.getBlock() instanceof PipeBlock ? -1 : net.nodeSlot(i));
            for (Direction d : Direction.values()) {
                if ((sides & org.overengineer.bettacraft.plumbing.PipeSlots.bit(d)) == 0) continue;
                q.setWithOffset(node, d);
                if (!level.isLoaded(q)) continue;
                if (level.getBlockEntity(q) instanceof WaterFeatureBlockEntity f && !out.contains(f)) out.add(f);
            }
        }
        return out;
    }

    /** Whether the feature at {@code pos} lets its water fall into the pond of {@code be}. */
    public static boolean featureOfPond(Level level, PondPumpBlockEntity be, BlockPos pos) {
        return enabled() && level.getBlockEntity(pos) instanceof WaterFeatureBlockEntity f && landing(level, be, f).pond();
    }

    /** Whether a feature on the line {@code net} lets its water fall into the pond of {@code be} (a filter's return through it). */
    public static boolean feedsPond(Level level, PondPumpBlockEntity be, PipeNetwork net) {
        if (!enabled()) return false;
        for (WaterFeatureBlockEntity f : on(level, net)) if (landing(level, be, f).pond()) return true;
        return false;
    }

    /**
     * Where the water of {@code f} goes. A spout and a waterfall: down the column in front of it (a spout also two blocks out) to the
     * first block that is not air: water of the pond (the surface), or a waterfall stone (the next step of a cascade, followed on).
     * A fountain: its own block (waterlogged) or the one above is water of the pond; the surface is the top of that water.
     */
    public static Landing landing(Level level, PondPumpBlockEntity be, WaterFeatureBlockEntity f) {
        List<WaterFeatureBlockEntity> chain = new ArrayList<>();
        chain.add(f);
        WaterFeatureKind kind = f.kind();
        BlockPos pos = f.getBlockPos();
        if (kind == WaterFeatureKind.FOUNTAIN) {
            BlockPos w = PondScan.isWater(level.getFluidState(pos)) ? pos : pos.above();
            if (!be.contains(w)) return new Landing(false, Double.NaN, chain);
            BlockPos.MutableBlockPos q = w.mutable();
            for (int i = 0; i < 16 && PondScan.isWater(level.getFluidState(q.above())); i++) q.move(Direction.UP);
            return new Landing(true, q.getY() + level.getFluidState(q).getHeight(level, q), chain);
        }
        BlockPos cur = pos;
        for (int step = 0; step < 8; step++) {
            BlockState cs = level.getBlockState(cur);
            Direction facing = cs.hasProperty(WaterFeatureBlock.FACING) ? cs.getValue(WaterFeatureBlock.FACING) : Direction.NORTH;
            WaterFeatureKind k = cs.getBlock() instanceof WaterFeatureBlock b ? b.kind() : kind;
            int[] out = k == WaterFeatureKind.SPOUT ? new int[]{1, 2} : new int[]{1};
            BlockPos next = null;
            for (int dist : out) {
                BlockPos col = cur.relative(facing, dist);
                for (int dy = 0; dy <= WaterFeatureKind.MAX_DROP; dy++) {
                    BlockPos p = col.below(dy);
                    if (!level.isLoaded(p)) return new Landing(false, Double.NaN, chain);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir()) continue;
                    FluidState fs = s.getFluidState();
                    if (k == WaterFeatureKind.WATERFALL && dy >= 1 && dy <= WaterFeatureKind.CASCADE_DROP && s.getBlock() instanceof WaterFeatureBlock nb
                            && nb.kind() == WaterFeatureKind.WATERFALL && level.getBlockEntity(p) instanceof WaterFeatureBlockEntity nf && !chain.contains(nf)) {
                        chain.add(nf);
                        next = p;
                    } else if (PondScan.isWater(fs) && !(s.getBlock() instanceof WaterFeatureBlock)) {
                        if (be.contains(p)) return new Landing(true, p.getY() + fs.getHeight(level, p), chain);
                        return new Landing(false, p.getY() + fs.getHeight(level, p), chain);
                    }
                    break;
                }
                if (next != null) break;
            }
            if (next == null) return new Landing(false, Double.NaN, chain);
            cur = next;
        }
        return new Landing(false, Double.NaN, chain);
    }

    /** The oxygen weight of a running feed: its kind; a cascade 1 + 0.5 per further stone (at most 3). */
    public static double weight(Feed f) {
        WaterFeatureKind k = f.first().kind();
        if (k == WaterFeatureKind.WATERFALL) return Math.min(CASCADE_MAX, k.weight() + CASCADE_STEP * (f.chain().size() - 1));
        return k.weight();
    }

    /** What the features did in the last care step of a pond (for its snapshot, the menu and the overlays). */
    public record Result(int running, int total, double oxygen, int fePerTick, boolean noPower) {
        public static final Result NONE = new Result(0, 0, 0, 0, false);
    }

    /**
     * M74: one care step of the pond's features: each gets its state and flow, the pump pays the FE of those it feeds; returns the
     * aeration they add (oxygen exchange, before the pond's volume).
     */
    public static Result step(ServerLevel level, PondPumpBlockEntity be, List<Feed> feeds, boolean wet, int ticks) {
        if (feeds.isEmpty()) return Result.NONE;
        BlockPos pump = be.getBlockPos();
        if (!enabled()) {
            for (Feed f : feeds) for (WaterFeatureBlockEntity x : f.chain()) if (!x.fedThisTick(level)) x.feed(level, WaterFeatureBlockEntity.State.OFF, f.source(), pump, null, 0, f.landing().surfaceY(), 0);
            return new Result(0, feeds.size(), 0, 0, false);
        }
        int full = Math.max(1, ServerConfig.getOr(ServerConfig.POND_WATER_FEATURE_FLOW, 40));
        double perFeature = ServerConfig.getOr(ServerConfig.POND_WATER_FEATURE_OXYGEN, 5.0);
        // the pump's lines: their pipe rate shared by the features at the pond on them; the FE of all of them at once
        Map<PipeNetwork, Integer> onLine = new HashMap<>();
        Map<FilterPumpHeadBlockEntity, Integer> onFilter = new HashMap<>();
        int pumpFed = 0;
        for (Feed f : feeds) {
            if (!f.landing().pond()) continue;
            if (f.line() != null) {
                onLine.merge(f.line(), 1, Integer::sum);
                pumpFed++;
            } else if (f.filter() != null) onFilter.merge(f.filter(), 1, Integer::sum);
        }
        int fePerTick = DeviceEnergy.required() ? org.overengineer.bettacraft.tank.TankPower.feInt(ServerConfig.getOr(ServerConfig.POND_WATER_FEATURE_FE, 4)) * pumpFed : 0;
        boolean noPower = false;
        if (wet && pumpFed > 0 && fePerTick > 0) {
            int fe = fePerTick * Math.max(1, ticks);
            be.energy().drive(level, pump, fe); // M32 part c: Create's rotation
            noPower = !be.energy().use(fe);
        }
        Map<PipeNetwork, Integer> lineFlow = new HashMap<>();
        double oxygen = 0;
        int running = 0;
        for (Feed f : feeds) {
            WaterFeatureBlockEntity.State st;
            int flow = 0;
            BlockPos filterPos = f.filter() == null ? null : f.filter().getBlockPos();
            if (!f.landing().pond()) st = WaterFeatureBlockEntity.State.NOT_AT_POND;
            else if (!wet) st = WaterFeatureBlockEntity.State.NO_WATER;
            else if (f.line() != null) {
                if (noPower) st = WaterFeatureBlockEntity.State.NO_POWER;
                else {
                    flow = Math.min(full, f.line().rate() / Math.max(1, onLine.get(f.line())));
                    st = flow > 0 ? WaterFeatureBlockEntity.State.RUNNING : WaterFeatureBlockEntity.State.NO_WATER;
                }
            } else {
                int ff = f.filter() == null ? 0 : (int) Math.round(MultiblockFilter.pondFlow(level, pump, f.filter().getBlockPos()));
                flow = ff / Math.max(1, onFilter.getOrDefault(f.filter(), 1));
                st = flow > 0 ? WaterFeatureBlockEntity.State.RUNNING : WaterFeatureBlockEntity.State.NO_WATER;
            }
            if (st == WaterFeatureBlockEntity.State.RUNNING) {
                if (f.first().fedThisTick(level) && !pump.equals(f.first().pump())) continue; // another pond's step had it first
                running++;
                oxygen += perFeature * weight(f) * Math.min(1.0, flow / (double) full);
                if (f.line() != null) lineFlow.merge(f.line(), flow, Integer::sum);
            }
            for (int i = 0; i < f.chain().size(); i++) {
                f.chain().get(i).feed(level, st, f.source(), pump, filterPos, flow, f.landing().surfaceY(), i);
            }
        }
        for (var e : lineFlow.entrySet()) e.getKey().reportFlow(level, e.getValue());
        return new Result(running, feeds.size(), oxygen, fePerTick, noPower);
    }
}
