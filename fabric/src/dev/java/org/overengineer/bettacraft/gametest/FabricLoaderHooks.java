package org.overengineer.bettacraft.gametest;

import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;

/** M52: the Fabric side of {@link LoaderHooks}. */
public final class FabricLoaderHooks implements LoaderHooks {
    @Override
    public void prepareRecipeLoader(RecipeManager loader, MinecraftServer server) {
    }

    /** Fabric decides the load conditions when it reads the files: here by hand ({@code fabric:load_conditions}). */
    @Override
    public boolean recipeAllowed(JsonElement json, MinecraftServer server) {
        if (!json.isJsonObject() || !json.getAsJsonObject().has(ResourceConditions_KEY)) return true;
        var parsed = ResourceCondition.LIST_CODEC.parse(JsonOps.INSTANCE, json.getAsJsonObject().get(ResourceConditions_KEY));
        var list = parsed.getOrThrow(msg -> new IllegalStateException("bad load conditions: " + msg));
        var registries = server.registryAccess();
        // M52b: the conditions read the registries through a RegistryInfoLookup (vanilla's adapter is package-private)
        net.minecraft.resources.RegistryOps.RegistryInfoLookup info = new net.minecraft.resources.RegistryOps.RegistryInfoLookup() {
            @Override
            @SuppressWarnings({"unchecked", "rawtypes"})
            public <T> java.util.Optional<net.minecraft.resources.RegistryOps.RegistryInfo<T>> lookup(
                    net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends T>> key) {
                return (java.util.Optional) registries.lookup((net.minecraft.resources.ResourceKey) key)
                        .map(r -> net.minecraft.resources.RegistryOps.RegistryInfo.fromRegistryLookup((net.minecraft.core.HolderLookup.RegistryLookup) r));
            }
        };
        for (ResourceCondition c : list) if (!c.test(info)) return false;
        return true;
    }

    private static final String ResourceConditions_KEY = "fabric:load_conditions";

    @Override
    public ServerPlayer fakePlayer(ServerLevel level, GameProfile profile) {
        return net.fabricmc.fabric.api.entity.FakePlayer.get(level, profile);
    }

    @Override
    public ForeignTank foreignTank(int capacityMb) {
        SingleVariantStorage<FluidVariant> tank = new SingleVariantStorage<>() {
            @Override
            protected FluidVariant getBlankVariant() {
                return FluidVariant.blank();
            }

            @Override
            protected long getCapacity(FluidVariant variant) {
                return (long) capacityMb * FluidConstants.BUCKET / 1000;
            }
        };
        return new ForeignTank() {
            @Override
            public IFluidHandler handler() {
                return org.overengineer.bettacraft.fabric.transfer.FabricTransfer.fromFabric(tank);
            }

            @Override
            public int amount() {
                return (int) (tank.amount * 1000 / FluidConstants.BUCKET);
            }

            @Override
            public boolean holds(Fluid fluid) {
                return !tank.isResourceBlank() && tank.variant.isOf(fluid);
            }

            @Override
            public int simulateFill(Fluid fluid) {
                try (Transaction t = Transaction.openOuter()) {
                    return (int) (tank.insert(FluidVariant.of(fluid), FluidConstants.BUCKET / 1000, t) * 1000 / FluidConstants.BUCKET);
                }
            }
        };
    }

    private static boolean protection;

    @Override
    public synchronized void installProtection() {
        if (protection) return;
        protection = true;
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                PROTECTED.contains(hit.getBlockPos()) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
    }

    /**
     * M76 (review H2, U2): two lookups of the same side of our block inside one transaction share their ledger (they cannot both
     * take the last bucket or the last items); ten thousand lookups leave nothing behind (no cache of wrappers that holds the
     * block entity).
     */
    @Override
    public String transferChecks(ServerLevel level, net.minecraft.core.BlockPos reservoir, net.minecraft.core.BlockPos foodMaker) {
        var water = net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant.of(net.minecraft.world.level.material.Fluids.WATER);
        long bucket = FluidConstants.BUCKET;
        var a = net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.find(level, reservoir, net.minecraft.core.Direction.UP);
        var b = net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.find(level, reservoir, net.minecraft.core.Direction.UP);
        if (a == null || b == null) return "the reservoir offers no fluid storage";
        if (a == b) return "the test needs two wrappers (one per lookup)";
        long got;
        try (Transaction t = Transaction.openOuter()) {
            got = a.extract(water, bucket, t) + b.extract(water, bucket, t);
            if (org.overengineer.bettacraft.fabric.transfer.FabricTransfer.openLedgers() != 1) return "one ledger for the reservoir, not "
                    + org.overengineer.bettacraft.fabric.transfer.FabricTransfer.openLedgers();
            t.commit();
        }
        if (got != bucket) return "two lookups in one transaction took " + got * 1000 / bucket + " mB of 1000";
        if (org.overengineer.bettacraft.fabric.transfer.FabricTransfer.openLedgers() != 0) return "the ledgers outlive their transaction";
        var ia = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(level, foodMaker, net.minecraft.core.Direction.DOWN);
        var ib = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(level, foodMaker, net.minecraft.core.Direction.DOWN);
        if (ia == null || ib == null) return "the food maker offers no item storage";
        var food = net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(net.minecraft.world.item.Items.BREAD);
        long items;
        try (Transaction t = Transaction.openOuter()) {
            items = ia.extract(food, 64, t) + ib.extract(food, 64, t);
            t.commit();
        }
        if (items != 10) return "two lookups of the food maker took " + items + " of 10 items";
        for (int i = 0; i < 10_000; i++) {
            var s = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(level, foodMaker, net.minecraft.core.Direction.NORTH);
            if (s == null) return "no item storage at lookup " + i;
            try (Transaction t = Transaction.openOuter()) {
                s.insert(food, 1, t); // simulated: aborted
            }
        }
        if (org.overengineer.bettacraft.fabric.transfer.FabricTransfer.openLedgers() != 0) return "ledgers left after 10000 lookups";
        for (var f : org.overengineer.bettacraft.fabric.transfer.FabricTransfer.class.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) || !java.util.Map.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                var m = (java.util.Map<?, ?>) f.get(null);
                if (m != null && !m.isEmpty()) return "a static map of FabricTransfer holds " + m.size() + " entries: " + f.getName();
            } catch (ReflectiveOperationException e) {
                return e.toString();
            }
        }
        return null;
    }

    @Override
    public Entity[] parts(Entity e) {
        return e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon d ? d.getSubEntities() : null;
    }

    /** FTB Quests (Architectury) hears the end of a player's tick through Architectury's event. */
    @Override
    public void playerTickPost(ServerPlayer player) {
        try {
            Class<?> tick = Class.forName("dev.architectury.event.events.common.TickEvent");
            Object event = tick.getField("PLAYER_POST").get(null);
            // through the public interfaces (the implementations are package private)
            Object invoker = Class.forName("dev.architectury.event.Event").getMethod("invoker").invoke(event);
            tick.getMethod("tick", Object.class)
                    .invoke(invoker, player);
        } catch (ClassNotFoundException e) {
            // no Architectury: nobody listens
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
