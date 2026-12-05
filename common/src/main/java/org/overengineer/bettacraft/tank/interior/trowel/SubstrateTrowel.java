package org.overengineer.bettacraft.tank.interior.trowel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.progression.Progress;
import org.overengineer.bettacraft.tank.interior.InteriorFloorBlock;
import org.overengineer.bettacraft.tank.interior.InteriorFloorBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tank.interior.SubstrateCost;

/**
 * M75 (issue #1): one click of the substrate trowel on an interior floor block. The area is the trowel's {@link TrowelMode}
 * (a square, or the floor blocks of the same look connected to the clicked one inside {@link TrowelArea}). With linked blocks
 * each floor block gets one of them (weighted, {@link TrowelShape#pick}); a floor block that already shows its pick is skipped
 * (no cost). The material comes from the whole inventory: one block covers {@link SubstrateCost#factor()} floor blocks, the
 * trowel keeps the rest of a block as credit per block; when it runs out the floor is set from the click outwards (a spiral)
 * as far as it lasts. Without linked blocks the trowel removes the substrate. Every floor block stores what it cost and gives
 * exactly that back when it is replaced or removed. Creative and {@code interior.substrateCostsBlock = false}: free.
 * The floor blocks change in one go: the miniature gets them as one delta at its next flush.
 */
public final class SubstrateTrowel {
    private SubstrateTrowel() {}

    public enum Outcome { DONE, PARTIAL, NOTHING, OFF, LOCKED, NOT_FLOOR }

    /**
     * What a click did: floor blocks changed and wanted (those not yet showing their pick, or with a substrate to remove), whole
     * blocks taken from and given to the inventory, whether a fill stopped at the edge of its area, and the server time.
     */
    public record Result(Outcome outcome, int changed, int wanted, int taken, int given, boolean limited, long nanos) {}

    /** The last click (GameTests, the smoke and the measurement). */
    @Nullable
    public static volatile Result last;

    private static boolean sameLook(@Nullable BlockState a, @Nullable BlockState b) {
        return Objects.equals(a, b);
    }

    /** The look of a floor block: its substrate, or null for the bare floor. */
    @Nullable
    static BlockState look(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!s.getValue(InteriorFloorBlock.SUBSTRATE)) return null;
        return level.getBlockEntity(pos) instanceof InteriorFloorBlockEntity be ? be.substrate() : null;
    }

    /** Whether {@code pos} is a loaded floor block of the region {@code id}. */
    private static boolean floorOf(ServerLevel level, BlockPos pos, int id) {
        return InteriorRegion.idAt(pos.getX(), pos.getZ()) == id && level.isLoaded(pos) && Substrate.isFloor(level.getBlockState(pos));
    }

    /** The floor blocks one click covers, in spiral order from the click; {@code limited[0]}: a fill stopped at the area's edge. */
    public static List<BlockPos> targets(ServerLevel level, BlockPos clicked, TrowelMode mode, TrowelArea area, boolean[] limited) {
        int id = InteriorRegion.idAt(clicked.getX(), clicked.getZ());
        List<BlockPos> out = new ArrayList<>();
        if (mode.fill()) {
            BlockState look0 = look(level, clicked);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            TrowelShape.Fill f = TrowelShape.fill(area, (dx, dz) -> {
                m.set(clicked.getX() + dx, clicked.getY(), clicked.getZ() + dz);
                return floorOf(level, m, id) && sameLook(look(level, m), look0);
            });
            limited[0] = f.limited();
            for (TrowelShape.Offset o : f.offsets()) out.add(clicked.offset(o.dx(), 0, o.dz()));
        } else {
            for (TrowelShape.Offset o : TrowelShape.square(mode.size())) {
                BlockPos p = clicked.offset(o.dx(), 0, o.dz());
                if (floorOf(level, p, id)) out.add(p);
            }
        }
        return out;
    }

    /** Handles a click of the trowel in {@code hand} on the floor block {@code clicked}. */
    public static Result apply(ServerPlayer player, InteractionHand hand, BlockPos clicked) {
        long t0 = System.nanoTime();
        Result r = run(player, hand, clicked, t0);
        last = r;
        if (org.overengineer.bettacraft.debug.LogArea.INTERIOR.debug) org.overengineer.bettacraft.debug.LogArea.INTERIOR.debug(
                "Trowel at {}: {} {} of {} changed, {} taken, {} given, limited {}, {} us", clicked, r.outcome(), r.changed(), r.wanted(), r.taken(),
                r.given(), r.limited(), r.nanos() / 1000);
        return r;
    }

    private static Result run(ServerPlayer player, InteractionHand hand, BlockPos clicked, long t0) {
        ServerLevel level = player.serverLevel();
        if (!Features.enabled(Feature.SUBSTRATE_TROWEL)) {
            player.displayClientMessage(Component.translatable("message.bettacraft.trowel.off").withStyle(ChatFormatting.GOLD), true);
            return new Result(Outcome.OFF, 0, 0, 0, 0, false, System.nanoTime() - t0);
        }
        if (!Substrate.isFloor(level.getBlockState(clicked)) || InteriorManager.regionAt(level.getServer(), clicked) == null) {
            return new Result(Outcome.NOT_FLOOR, 0, 0, 0, 0, false, System.nanoTime() - t0);
        }
        if (!InteriorManager.canBuild(player, clicked)) {
            player.displayClientMessage(Component.translatable("message.bettacraft.tank.locked").withStyle(ChatFormatting.RED), true);
            return new Result(Outcome.LOCKED, 0, 0, 0, 0, false, System.nanoTime() - t0);
        }
        ItemStack trowel = player.getItemInHand(hand);
        TrowelData data = TrowelData.of(trowel);
        TrowelMode mode = data.trowelMode();
        TrowelArea area = TrowelArea.of(ServerConfig.getOr(ServerConfig.INTERIOR_TROWEL_FILL_AREA, TrowelArea.DEFAULT_TEXT));
        boolean[] limited = {false};
        List<BlockPos> targets = targets(level, clicked, mode, area, limited);

        // the linked blocks that can be a substrate (a removed mod's block or one blacklisted since is left out)
        List<Block> blocks = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        for (TrowelData.Link l : data.links()) {
            Block b = l.blockOrAir();
            if (b.defaultBlockState().isAir() || !Substrate.isValid(b) || blocks.contains(b)) continue;
            blocks.add(b);
            weights.add(l.weight());
        }
        boolean free = !SubstrateCost.costs() || player.getAbilities().instabuild;
        int per = free ? 0 : SubstrateCost.factor();
        long each = SubstrateCost.units(per);

        // credit per block (units, may grow past a block while floors are replaced; whole blocks are paid out at the end)
        Map<Block, Long> credit = new HashMap<>();
        for (var e : data.credit().entrySet()) {
            BuiltInRegistries.BLOCK.getOptional(e.getKey()).ifPresent(b -> credit.put(b, (long) e.getValue()));
        }
        Map<Item, Integer> stock = new HashMap<>(); // items still in the inventory (counted once)
        Map<Item, Integer> taken = new HashMap<>();
        int changed = 0, wanted = 0;
        boolean missing = false;
        int[] w = weights.stream().mapToInt(Integer::intValue).toArray();
        boolean[] allowed = new boolean[blocks.size()];
        for (BlockPos p : targets) {
            BlockState now = look(level, p);
            if (blocks.isEmpty()) { // removal
                if (now == null) continue;
                wanted++;
                SubstrateCost.Refund refund = new SubstrateCost.Refund();
                Substrate.clear(level, p, refund);
                fold(refund, credit);
                changed++;
                continue;
            }
            int prefer = TrowelShape.pick(w, null, p.getX(), p.getZ(), data.seed());
            if (now != null && now == blocks.get(prefer).defaultBlockState()) continue; // already its pick
            wanted++;
            boolean any = false;
            for (int i = 0; i < blocks.size(); i++) {
                allowed[i] = free || credit.getOrDefault(blocks.get(i), 0L) >= each || left(player.getInventory(), blocks.get(i).asItem(), stock, taken) > 0;
                any |= allowed[i];
            }
            if (!any) {
                missing = true;
                continue;
            }
            int pick = allowed[prefer] ? prefer : TrowelShape.pick(w, allowed, p.getX(), p.getZ(), data.seed());
            Block b = blocks.get(pick);
            BlockState to = b.defaultBlockState();
            if (now == to) { // the fallback pick is already there
                wanted--;
                continue;
            }
            if (!free) {
                long c = credit.getOrDefault(b, 0L);
                if (c < each) {
                    taken.merge(b.asItem(), 1, Integer::sum);
                    c += SubstrateCost.UNIT;
                }
                credit.put(b, c - each);
            }
            SubstrateCost.Refund refund = new SubstrateCost.Refund();
            Substrate.set(level, p, to, per, refund);
            fold(refund, credit);
            changed++;
        }

        // take the blocks used, give the whole blocks of the credit back, keep the rest in the trowel
        int takenTotal = 0;
        for (var e : taken.entrySet()) takenTotal += remove(player.getInventory(), e.getKey(), e.getValue());
        Map<ResourceLocation, Integer> keep = new HashMap<>();
        List<ItemStack> back = new ArrayList<>();
        int given = 0;
        for (var e : credit.entrySet()) {
            long u = e.getValue();
            long whole = u / SubstrateCost.UNIT;
            Item item = e.getKey().asItem();
            if (whole > 0 && item != net.minecraft.world.item.Items.AIR) {
                given += (int) whole;
                while (whole > 0) {
                    int n = (int) Math.min(whole, item.getDefaultMaxStackSize());
                    back.add(new ItemStack(item, n));
                    whole -= n;
                }
                u %= SubstrateCost.UNIT;
            }
            if (u > 0) keep.put(BuiltInRegistries.BLOCK.getKey(e.getKey()), (int) u);
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof SubstrateTrowelItem && !keep.equals(data.credit())) data.withCredit(keep).store(held);
        for (ItemStack s : back) if (!player.getInventory().add(s)) player.drop(s, false);

        Outcome outcome = changed == 0 && !missing ? Outcome.NOTHING : missing ? Outcome.PARTIAL : Outcome.DONE;
        message(player, blocks.isEmpty(), outcome, changed, wanted, takenTotal, given, limited[0], area);
        if (changed > 0) {
            BlockState sound = blocks.isEmpty() ? null : blocks.getFirst().defaultBlockState();
            SoundType st = sound == null ? SoundType.GRAVEL : org.overengineer.bettacraft.platform.Platform.get().soundType(sound, level, clicked, player);
            level.playSound(null, clicked, blocks.isEmpty() ? st.getBreakSound() : st.getPlaceSound(), SoundSource.BLOCKS, (st.getVolume() + 1) / 2, st.getPitch() * 0.8F);
            if (!blocks.isEmpty()) {
                Progress.award(player, Progress.SUBSTRATE);
                Progress.award(player, Progress.TROWEL, changed);
            }
        }
        return new Result(outcome, changed, wanted, takenTotal, given, limited[0], System.nanoTime() - t0);
    }

    private static void fold(SubstrateCost.Refund refund, Map<Block, Long> credit) {
        for (var e : refund.all().entrySet()) credit.merge(e.getKey(), e.getValue(), Long::sum);
    }

    /** How many of {@code item} the inventory still has after what this click took. */
    private static int left(Inventory inv, Item item, Map<Item, Integer> stock, Map<Item, Integer> taken) {
        int have = stock.computeIfAbsent(item, i -> count(inv, i));
        return have - taken.getOrDefault(item, 0);
    }

    /** Every stack of the item in the inventory (main, armour, off hand; renamed ones too); the trowel itself never counts. */
    static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** Removes up to {@code n} of the item from the inventory (the main inventory first, the hotbar last); returns how many. */
    static int remove(Inventory inv, Item item, int n) {
        int left = n;
        int size = inv.getContainerSize();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < size && left > 0; i++) {
                boolean hotbar = i < Inventory.getSelectionSize();
                if (hotbar != (pass == 1)) continue;
                ItemStack s = inv.getItem(i);
                if (!s.is(item)) continue;
                int k = Math.min(left, s.getCount());
                s.shrink(k);
                left -= k;
            }
        }
        inv.setChanged();
        return n - left;
    }

    private static void message(ServerPlayer player, boolean removal, Outcome outcome, int changed, int wanted, int taken, int given, boolean limited, TrowelArea area) {
        MutableComponent m;
        if (outcome == Outcome.NOTHING) {
            m = Component.translatable(removal ? "message.bettacraft.trowel.nothing_to_remove" : "message.bettacraft.trowel.nothing").withStyle(ChatFormatting.GRAY);
        } else if (removal) {
            m = Component.translatable("message.bettacraft.trowel.removed", changed, given).withStyle(ChatFormatting.GREEN);
        } else if (outcome == Outcome.PARTIAL) {
            m = Component.translatable("message.bettacraft.trowel.partial", changed, wanted).withStyle(ChatFormatting.GOLD);
        } else {
            m = Component.translatable("message.bettacraft.trowel.set", changed, taken).withStyle(ChatFormatting.GREEN);
        }
        if (limited) m.append(Component.translatable("message.bettacraft.trowel.limited", area.toString()).withStyle(ChatFormatting.GRAY));
        player.displayClientMessage(m, true);
    }

    /** Changes the trowel's mode by {@code step} (the mouse wheel with shift); shows the new one. */
    public static void cycleMode(ServerPlayer player, InteractionHand hand, int step) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof SubstrateTrowelItem) || step == 0) return;
        TrowelData d = TrowelData.of(stack);
        TrowelMode m = d.trowelMode().step(step);
        d.withMode(m).store(stack);
        player.displayClientMessage(Component.translatable("message.bettacraft.trowel.mode", Component.translatable(m.key())).withStyle(ChatFormatting.AQUA), true);
    }

    /**
     * Keeps the shares of a block left in a refund as credit of the first substrate trowel in the player's inventory (the
     * single shift + right-click on a floor set by the trowel); the whole blocks this makes stay in the refund to be paid out.
     * Without a trowel nothing changes (the shares are lost when the refund is paid out).
     */
    public static void keepCredit(ServerPlayer player, SubstrateCost.Refund refund) {
        ItemStack trowel = ItemStack.EMPTY;
        Inventory inv = player.getInventory();
        if (player.getMainHandItem().getItem() instanceof SubstrateTrowelItem) trowel = player.getMainHandItem();
        else if (player.getOffhandItem().getItem() instanceof SubstrateTrowelItem) trowel = player.getOffhandItem();
        else for (int i = 0; i < inv.getContainerSize() && trowel.isEmpty(); i++) if (inv.getItem(i).getItem() instanceof SubstrateTrowelItem) trowel = inv.getItem(i);
        if (trowel.isEmpty()) return;
        TrowelData d = TrowelData.of(trowel);
        Map<ResourceLocation, Integer> credit = new HashMap<>(d.credit());
        boolean any = false;
        for (var e : refund.all().entrySet()) {
            long rest = e.getValue() % SubstrateCost.UNIT;
            if (rest == 0) continue;
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(e.getKey());
            long sum = credit.getOrDefault(id, 0) + rest;
            credit.put(id, (int) (sum % SubstrateCost.UNIT));
            e.setValue(e.getValue() - rest + (sum / SubstrateCost.UNIT) * SubstrateCost.UNIT);
            any = true;
        }
        refund.all().values().removeIf(v -> v == 0);
        if (any) d.withCredit(credit).store(trowel);
    }
}
