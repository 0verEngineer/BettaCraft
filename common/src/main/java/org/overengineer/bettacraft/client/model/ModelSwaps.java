package org.overengineer.bettacraft.client.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.interior.PlantMeshModel;
import org.overengineer.bettacraft.client.interior.SubstrateFloorModel;
import org.overengineer.bettacraft.client.tank.TankBakedModel;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.platform.client.ClientPlatform;
import org.overengineer.bettacraft.platform.client.DynamicModel;
import org.overengineer.bettacraft.registry.ModBlocks;

/**
 * M52: which baked models of our blocks are replaced by our dynamic models after baking (NeoForge: ModifyBakingResult;
 * Fabric: the model loading plugin's after-bake modifier), the same on both loaders: cabinets (planks or stone of the
 * block entity; the item: {@code client.item.BlockModelItem}), filter pipes and bundles (covers, arms), disguised water spouts and waterfall stones, the interior floor (its substrate) and the meshed plants.
 */
public final class ModelSwaps {
    private static volatile Map<BlockState, Function<BlockStateModel, DynamicModel>> swaps;

    private ModelSwaps() {}

    /**
     * The extra (standalone) models to load (M68: the bundle's arms are made in code, {@link PipeQuads}; M79.6: the culture jars,
     * {@link org.overengineer.bettacraft.client.render.CultureJarsRenderer}).
     */
    public static List<Identifier> extraModels() {
        return new ArrayList<>(org.overengineer.bettacraft.client.render.CultureJarsRenderer.models());
    }

    /** Before a new bake: forget sprites and the list (the blocks exist by then). */
    public static void beforeBake() {
        CabinetBakedModel.clearSprites();
        tank = null;
        WaterFeatureModel.clearSprites(); // M74: the face sprites of the disguises
        PipeQuads.clearCache(); // M68: the pipe quads hold the sprites of the old atlas
        org.overengineer.bettacraft.client.tank.TankFlanges.clearCache(); // M65: the bulkhead quads hold the sprite of the old atlas
    }

    /**
     * The model that replaces the baked one of a block state (M52b: models are per state since 1.21.5), or null to keep it.
     * {@code sprites}: the block atlas after stitching (the tank's edge and icon textures).
     */
    public static @Nullable BlockStateModel swap(BlockState state, BlockStateModel baked,
            Function<Identifier, net.minecraft.client.renderer.texture.TextureAtlasSprite> sprites) {
        if (baked instanceof DynamicModel || ClientPlatform.get().dynamic(baked) != null) return null;
        if (state.is(ModBlocks.TANK.get())) {
            // M52b: the tank on both loaders (1.21.1 NeoForge: its geometry loader "bettacraft:tank"); one model for all states
            TankBakedModel t = tank;
            if (t == null) tank = t = new TankBakedModel(sprites.apply(BettaCraft.id("block/tank_edge")), sprites.apply(BettaCraft.id("block/tank_clear_icon")),
                    sprites.apply(Identifier.withDefaultNamespace("block/glass")), null, org.overengineer.bettacraft.tank.TankStyle.TEXTURED, null);
            return ClientPlatform.get().wrap(t);
        }
        Function<BlockStateModel, DynamicModel> f = targets().get(state);
        if (f == null) return null;
        return ClientPlatform.get().wrap(f.apply(baked));
    }

    private static volatile @Nullable TankBakedModel tank;

    private static Map<BlockState, Function<BlockStateModel, DynamicModel>> targets() {
        Map<BlockState, Function<BlockStateModel, DynamicModel>> m = swaps;
        if (m != null) return m;
        m = new HashMap<>();
        for (BlockState s : ModBlocks.CABINET.get().getStateDefinition().getPossibleStates()) {
            m.put(s, b -> new CabinetBakedModel(b, null));
        }
        for (Block b : List.of(ModBlocks.GLASS_PIPE.get(), ModBlocks.STAINLESS_STEEL_PIPE.get())) { // M68: covers on every pipe
            for (BlockState s : b.getStateDefinition().getPossibleStates()) m.put(s, PipeModel::new);
        }
        for (BlockState s : ModBlocks.FILTER_PIPE_BUNDLE.get().getStateDefinition().getPossibleStates()) {
            m.put(s, PipeBundleModel::new);
        }
        for (Block b : List.of(ModBlocks.WATER_SPOUT.get(), ModBlocks.WATERFALL_STONE.get())) { // M74: disguised water features
            for (BlockState s : b.getStateDefinition().getPossibleStates()) m.put(s, WaterFeatureModel::new);
        }
        for (BlockState s : ModBlocks.INTERIOR_FLOOR.get().getStateDefinition().getPossibleStates()) {
            m.put(s, SubstrateFloorModel::new);
        }
        for (var e : ModBlocks.AQUATIC_PLANTS.entrySet()) {
            if (!e.getKey().meshed()) continue;
            for (BlockState s : e.getValue().get().getStateDefinition().getPossibleStates()) {
                if (s.getValue(AquaticPlantBlock.PART) == PlantPart.CUTTING) continue;
                m.put(s, PlantMeshModel::new);
            }
        }
        swaps = m;
        return m;
    }
}
