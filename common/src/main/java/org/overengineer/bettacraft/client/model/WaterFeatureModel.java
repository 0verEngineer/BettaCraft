package org.overengineer.bettacraft.client.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.platform.client.ClientPlatform;
import org.overengineer.bettacraft.platform.client.WrappedModel;
import org.overengineer.bettacraft.platform.model.ModelValues;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;

/**
 * M74 follow-up: the model of a water spout and a waterfall stone. Without a disguise it is the generated model; with one
 * ({@link WaterFeatureBlockEntity#DISGUISE}) every quad of it keeps its shape, shading and light but takes the sprite the
 * disguise block shows on that side (a log: its rings on top and bottom, its bark on the sides), the UVs moved into it like the
 * cabinet's planks ({@link CabinetBakedModel#retexture}); the spout's bronze nozzle stays. The tint of a tinted face (a grass
 * block's top) is not carried over: such a face stays grey (our block has no colour handler).
 */
public final class WaterFeatureModel extends WrappedModel {
    /** The face sprites of a disguise (index: direction ordinal), forgotten on every bake. */
    private static final Map<BlockState, TextureAtlasSprite[]> SPRITES = new ConcurrentHashMap<>();
    /** (disguise) -> quads per side (index 6: no side). */
    private final Map<BlockState, List<BakedQuad>[]> cache = new ConcurrentHashMap<>();

    public WaterFeatureModel(BlockStateModel original) {
        super(original);
    }

    public static void clearSprites() {
        SPRITES.clear();
    }

    /** The sprite {@code d} shows on its {@code side} (its culled face there, else any quad facing that way, else its particle). */
    static TextureAtlasSprite sprite(BlockState d, Direction side) {
        return SPRITES.computeIfAbsent(d, WaterFeatureModel::sprites)[side.ordinal()];
    }

    private static TextureAtlasSprite[] sprites(BlockState d) {
        BlockStateModel m = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(d);
        TextureAtlasSprite[] out = new TextureAtlasSprite[6];
        List<BakedQuad> loose = ClientPlatform.get().quads(m, d, null, RandomSource.create(42), null);
        for (Direction side : Direction.values()) {
            TextureAtlasSprite s = null;
            for (BakedQuad q : ClientPlatform.get().quads(m, d, side, RandomSource.create(42), null)) {
                if (!q.materialInfo().sprite().atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS)) continue;
                if (s == null || q.materialInfo().tintIndex() < 0) s = q.materialInfo().sprite(); // prefer an untinted layer (a grass block's dirt side under its overlay)
                if (q.materialInfo().tintIndex() < 0) break;
            }
            if (s == null) for (BakedQuad q : loose) if (q.direction() == side && q.materialInfo().sprite().atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS)) {
                s = q.materialInfo().sprite();
                break;
            }
            out[side.ordinal()] = s != null ? s : m.particleMaterial().sprite();
        }
        return out;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<BakedQuad> quads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelValues data, @Nullable ChunkSectionLayer renderType) {
        BlockState d = data.get(WaterFeatureBlockEntity.DISGUISE);
        if (d == null) return super.quads(state, side, rand, data, renderType);
        List<BakedQuad>[] perSide = cache.computeIfAbsent(d, k -> new List[7]);
        int idx = side == null ? 6 : side.ordinal();
        List<BakedQuad> cached = perSide[idx];
        if (cached != null) return cached;
        List<BakedQuad> orig = ClientPlatform.get().quads(originalModel, state, side, rand, renderType);
        List<BakedQuad> out = new ArrayList<>(orig.size());
        for (BakedQuad q : orig) {
            String name = q.materialInfo().sprite().contents().name().getPath();
            out.add(name.endsWith("_nozzle") ? q : CabinetBakedModel.retexture(q, sprite(d, q.direction())));
        }
        // plain JSON models: their quads do not depend on the render type
        List<BakedQuad> result = List.copyOf(out);
        perSide[idx] = result;
        return result;
    }

    @Override
    public TextureAtlasSprite particle(ModelValues data) {
        BlockState d = data.get(WaterFeatureBlockEntity.DISGUISE);
        return d == null ? super.particle(data) : Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(d).particleMaterial().sprite();
    }
}
