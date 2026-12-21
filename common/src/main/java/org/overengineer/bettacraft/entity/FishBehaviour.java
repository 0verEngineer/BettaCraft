package org.overengineer.bettacraft.entity;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M81: the behaviour of the fish ({@code features.visuals.animalBehaviour}):
 * <ul>
 *     <li><b>night rest</b>: at night in a dark tank (no lamp on) the day fish rest: tetras, rasboras and the other midwater fish
 *     stand still low in the water, bottom fish lie on the ground, bettas rest just under the surface, on a leaf if the tank has
 *     one (the betta hammock or any leaves of the interior); they <b>turn pale</b> in the dark (night colours, a white overlay
 *     of the renderer worked out on the client from the time and the light: no synced data);</li>
 *     <li><b>begging</b>: a player who stands within {@link #BEG_RANGE} blocks in front of a tank and looks at it draws the
 *     hungry cichlids, goldfish, koi, puffers and bettas to the glass in front of him (looked for once a second per tank);</li>
 *     <li><b>puffers blow up</b> when hurt (client, from the hurt time);</li>
 *     <li><b>stingrays dig in</b>: a resting stingray on a floor that is mostly substrate lies dug in up to its eyes
 *     ({@link TankmateEntity#FLAG_BURIED}).</li>
 * </ul>
 */
public final class FishBehaviour {
    /** Blocks in front of the glass within which a player draws the fish to beg. */
    public static final double BEG_RANGE = 3.0;
    /** Days since the last meal from which a fish begs (bettas are fed about once a day). */
    public static final double BEG_HUNGRY = 0.25;
    /** Light at the fish (0..15) below which the night counts as dark. */
    public static final int DARK = 9;

    private FishBehaviour() {}

    public static boolean on() {
        return Features.enabled(Feature.ANIMAL_BEHAVIOUR);
    }

    /**
     * Night (by the time of day, as the clients know it too: their sky darkness is not kept up to date) and no lamp lighting the
     * fish (block light; the tank lights, torches); the same on the client and the server.
     */
    public static boolean dark(Level level, BlockPos at) {
        if (level.dimensionType().hasFixedTime()) return false;
        long t = Math.floorMod(level.getOverworldClockTime(), 24000L);
        return t >= 13000 && t < 23000 && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at) < DARK;
    }

    /** The day fish that turn pale at night (the night colours of tetras, rasboras, barbs, rainbowfish, cichlids, gouramis ...). */
    public static boolean pales(TankmateSpecies s) {
        if (s.nocturnal() || s.isLarge() || s.marine()) return false;
        return switch (s.group()) {
            case TETRA, RASBORA, BARB, RAINBOW, CICHLID, GOURAMI, KILLIFISH, LIVEBEARER -> true;
            default -> false;
        };
    }

    /** The fish that beg at the glass: cichlids, puffers, the pond fish (goldfish, koi ...); the bettas by their own code. */
    public static boolean begs(TankmateSpecies s) {
        return s.cichlid() || s.puffer() || s.pondFish();
    }

    /** M81 night rest of the tankmates: whether a day fish rests now (night and dark at it). */
    public static boolean nightRest(ServerLevel level, TankmateEntity fish) {
        TankmateSpecies s = fish.species();
        return on() && !s.nocturnal() && !s.isLarge() && !s.seahorse() && dark(level, fish.blockPosition());
    }

    // ------------------------------------------------------------------ begging

    /** Once a second per tank (care step): a player in front of the glass draws the hungry beggars there. */
    public static void beg(ServerLevel level, TankBlockEntity c) {
        if (!on()) return;
        TankData t = c.getTank();
        if (t.inhabitants().isEmpty() || t.waterMb() <= 0) return;
        AABB box = TankInhabitants.tankBox(t);
        Player p = watcher(level, box);
        if (p == null) return;
        Vec3 spot = begSpot(t, box, p);
        long until = level.getGameTime() + 60;
        boolean any = false;
        List<Entity> live = TankInhabitants.liveInhabitants(level, t);
        for (Entity e : live) {
            if (e instanceof TankmateEntity m && begs(m.species()) && m.health().daysSinceFed() >= BEG_HUNGRY && m.lifeStage().ordinal() >= org.overengineer.bettacraft.entity.betta.LifeStage.JUVENILE.ordinal()) {
                m.setFoodTarget(jitter(spot, m), until);
                any = true;
            } else if (e instanceof BettaEntity b && b.health().daysSinceFed() >= BEG_HUNGRY) {
                b.setFoodTarget(jitter(spot, b), until);
                any = true;
            }
        }
        if (any) org.overengineer.bettacraft.progression.Progress.award(p, org.overengineer.bettacraft.progression.Progress.ANIMAL_WATCHER);
    }

    /** The nearest player within {@link #BEG_RANGE} of the tank who looks at it (not a spectator), or null. */
    @Nullable
    public static Player watcher(ServerLevel level, AABB box) {
        AABB near = box.inflate(BEG_RANGE);
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : level.players()) {
            if (p.isSpectator() || !near.contains(p.getEyePosition()) || box.contains(p.getEyePosition())) continue;
            Vec3 eye = p.getEyePosition();
            if (box.clip(eye, eye.add(p.getLookAngle().scale(BEG_RANGE + 4))).isEmpty()) continue;
            double d = box.distanceToSqr(eye);
            if (d < bestD) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** The point inside the glass in front of the player, at the height of his eyes (within the water). */
    static Vec3 begSpot(TankData t, AABB box, Player p) {
        Vec3 eye = p.getEyePosition();
        double x = Math.max(box.minX + 0.3, Math.min(box.maxX - 0.3, eye.x));
        double z = Math.max(box.minZ + 0.3, Math.min(box.maxZ - 0.3, eye.z));
        double top = box.minY + Math.max(0.4, t.waterMb() / 1000.0 / Math.max(1, t.sizeX() * t.sizeZ())) - 0.3;
        double y = Math.max(box.minY + 0.5, Math.min(top, eye.y - 0.2));
        return new Vec3(x, y, z);
    }

    private static Vec3 jitter(Vec3 spot, Entity e) {
        double a = (e.getId() * 2.399) % (Math.PI * 2);
        return spot.add(Math.cos(a) * 0.25, ((e.getId() % 5) - 2) * 0.06, Math.sin(a) * 0.25);
    }
}
