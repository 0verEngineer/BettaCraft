package org.overengineer.bettacraft.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.render.WaterFeatureLook;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.registry.ModSounds;

/**
 * M74: the particles and sounds of the running water features near the player (client tick, with the filters' effects): splashes
 * and bubbles where a spout's arc and a fountain's arcs hit the water, splashes and foam at the foot of a waterfall, a drop now and
 * then off its lip; each feature's sound now and then, louder with more flow (the device sounds switch, the device volume).
 */
final class WaterFeatureEffects {
    private static final double RANGE = 32;

    private WaterFeatureEffects() {}

    static void tick(Minecraft mc, RandomSource rand, boolean sound) {
        if (WaterFeatureBlockEntity.CLIENT_LOADED.isEmpty() || org.overengineer.bettacraft.client.render.WaterFeatureRenderer.particlesOffForTest) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        float volume = (float) DeviceEffects.volume(org.overengineer.bettacraft.equipment.Regulator.Sound.FILTER);
        for (WaterFeatureBlockEntity be : WaterFeatureBlockEntity.CLIENT_LOADED) {
            if (be.getLevel() != mc.level || be.isRemoved() || !be.running()) continue;
            Vec3 c = be.getBlockPos().getCenter();
            double dist2 = c.distanceToSqr(cam);
            if (dist2 > RANGE * RANGE) continue;
            double s = WaterFeatureLook.strength(be);
            Vec3 at;
            switch (be.kind()) {
                case SPOUT -> {
                    List<Vec3> arc = WaterFeatureLook.spoutArc(be, 6);
                    at = arc.getLast();
                    if (rand.nextFloat() < 0.5F * s) mc.level.addParticle(ParticleTypes.SPLASH, at.x + rand.nextGaussian() * 0.06, at.y + 0.02, at.z + rand.nextGaussian() * 0.06, 0, 0.05, 0);
                    if (rand.nextInt(3) == 0) mc.level.addParticle(ParticleTypes.BUBBLE, at.x + rand.nextGaussian() * 0.08, at.y - 0.15 - rand.nextDouble() * 0.3, at.z + rand.nextGaussian() * 0.08, 0, -0.03, 0);
                }
                case WATERFALL -> {
                    Direction f = WaterFeatureLook.facing(be);
                    Vec3 lip = WaterFeatureLook.lip(be);
                    double[] drop = WaterFeatureLook.dropTo(be, 1);
                    double off = 0.06 + 0.1 * s;
                    Vec3 across = new Vec3(-f.getStepZ(), 0, f.getStepX());
                    at = new Vec3(lip.x + f.getStepX() * off, drop[0], lip.z + f.getStepZ() * off);
                    if (drop[1] == WaterFeatureLook.CHANNEL) {
                        // M74: a cascade: a few small drops where the sheet falls into the channel of the notched stone below
                        if (rand.nextFloat() < 0.3F + 0.3F * s) {
                            Vec3 p = at.add(across.scale((rand.nextDouble() - 0.5) * 1.6 * WaterFeatureLook.SHEET_HALF)).add(f.getStepX() * 0.12, 0, f.getStepZ() * 0.12);
                            mc.level.addParticle(ParticleTypes.SPLASH, p.x, p.y + 0.02, p.z, f.getStepX() * 0.03, 0.04, f.getStepZ() * 0.03);
                        }
                    } else if (drop[1] == WaterFeatureLook.WATER) {
                        for (int i = 0; i < 2; i++) {
                            if (rand.nextFloat() > 0.45F + 0.4F * s) continue;
                            Vec3 p = at.add(across.scale((rand.nextDouble() - 0.5) * 2 * WaterFeatureLook.SHEET_HALF));
                            mc.level.addParticle(ParticleTypes.SPLASH, p.x, p.y + 0.02, p.z, f.getStepX() * 0.05, 0.06, f.getStepZ() * 0.05);
                        }
                        if (rand.nextInt(3) == 0) {
                            Vec3 p = at.add(across.scale((rand.nextDouble() - 0.5) * 2.2 * WaterFeatureLook.SHEET_HALF)).add(f.getStepX() * 0.3 * rand.nextDouble(), 0, f.getStepZ() * 0.3 * rand.nextDouble());
                            mc.level.addParticle(ParticleTypes.BUBBLE_POP, p.x, p.y + 0.05, p.z, 0, 0.01, 0);
                        }
                        if (rand.nextInt(4) == 0) mc.level.addParticle(ParticleTypes.BUBBLE, at.x, at.y - 0.2 - rand.nextDouble() * 0.4, at.z, 0, -0.02, 0);
                    }
                    if (rand.nextInt(12) == 0) {
                        Vec3 p = lip.add(across.scale((rand.nextDouble() - 0.5) * 2 * WaterFeatureLook.SHEET_HALF)).add(f.getStepX() * 0.12, -0.05, f.getStepZ() * 0.12);
                        mc.level.addParticle(ParticleTypes.FALLING_WATER, p.x, p.y, p.z, 0, 0, 0);
                    }
                }
                case FOUNTAIN -> {
                    Direction d = Direction.from2DDataValue(rand.nextInt(4));
                    List<Vec3> arc = WaterFeatureLook.fountainArc(be, d, 4);
                    at = arc.getLast();
                    if (rand.nextFloat() < 0.6F * s) mc.level.addParticle(ParticleTypes.SPLASH, at.x, at.y + 0.02, at.z, d.getStepX() * 0.04, 0.06, d.getStepZ() * 0.04);
                    if (rand.nextInt(5) == 0) {
                        Vec3 top = WaterFeatureLook.fountainFoot(be).add(0, WaterFeatureLook.fountainHeight(be), 0);
                        mc.level.addParticle(ParticleTypes.FALLING_WATER, top.x + rand.nextGaussian() * 0.15, top.y, top.z + rand.nextGaussian() * 0.15, 0, 0, 0);
                    }
                }
                default -> at = c;
            }
            if (!sound || !ModSounds.devices() || volume <= 0.001F || dist2 > 16 * 16 || rand.nextInt(be.kind() == org.overengineer.bettacraft.pond.feature.WaterFeatureKind.WATERFALL ? 40 : 55) != 0) continue;
            SoundEvent ev = switch (be.kind()) {
                case SPOUT -> ModSounds.pick(ModSounds.WATER_SPOUT_SPLASH, ModSounds.WATER_SPOUT_SPLASH_VANILLA);
                case WATERFALL -> ModSounds.pick(ModSounds.WATERFALL_RUSH, ModSounds.WATERFALL_RUSH_VANILLA);
                case FOUNTAIN -> ModSounds.pick(ModSounds.FOUNTAIN_SPLASH, ModSounds.FOUNTAIN_SPLASH_VANILLA);
            };
            mc.level.playLocalSound(at.x, at.y, at.z, ev, SoundSource.BLOCKS, (float) ((0.25 + 0.25 * s) * volume), 0.9F + rand.nextFloat() * 0.2F, false);
        }
    }
}
