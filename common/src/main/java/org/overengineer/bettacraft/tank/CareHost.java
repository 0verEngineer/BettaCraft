package org.overengineer.bettacraft.tank;

import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.equipment.FeederBlockEntity;

/**
 * M71: where an animal with needs lives (a tank or a pond): what the shared care of the bettas ({@code BettaCare}) and the
 * tankmates ({@code TankmateCare}) asks of it after its own conditions are worked out: the log, changes, deaths, growing up.
 * {@link Tank} is the tank (every call does exactly what the care did before M71); the pond pump implements it for its pond.
 */
public interface CareHost {
    /** Water temperature in degrees Celsius. */
    float careWaterTemp();

    /** Salinity in ppt. */
    double careSalinity();

    /** Water quality 0..1. */
    double careQuality();

    /** Whether the water is bad for the bettas (quality, deadly nitrate). */
    boolean careWaterBad();

    /** Whether the water is overcrowded. */
    boolean careCrowded();

    /** Whether the oxygen is too low for a fish ({@code labyrinth}: bettas and other air breathers). */
    boolean careLowOxygen(boolean labyrinth);

    /** Whether the nitrate stresses the fish. */
    boolean careNitrateHigh();

    /** Whether a cleaner (the cleaner shrimp) picks the wounds clean. */
    boolean careCleaners();

    /** The tank's data (pH, TDS, CO2, algae), null for a pond. */
    @Nullable
    TankData careTank();

    /** The feeder for the catch-up feeding, or null. */
    @Nullable
    FeederBlockEntity careFeeder(ServerLevel level);

    void careLog(ServerLevel level, String key, String... args);

    /** The animals or what the clients show changed (the tank: markTankChanged). */
    void careChanged();

    /** Something to save changed (the tank: setChanged). */
    void careDirty();

    /** An animal grew up (advancements). */
    void careGrownUp(ServerLevel level, Entity animal);

    /** An animal died of {@code cause} (the KubeJS event, the list of inhabitants); the caller discards it. */
    void careDied(ServerLevel level, Entity animal, String cause);

    /** The tank as a care host. */
    static CareHost of(TankBlockEntity controller) {
        return new Tank(controller);
    }

    /** A tank: every call as the care did it before M71. */
    record Tank(TankBlockEntity controller) implements CareHost {
        @Override
        public float careWaterTemp() {
            return controller.getTank().waterTemp();
        }

        @Override
        public double careSalinity() {
            return controller.getTank().salinity();
        }

        @Override
        public double careQuality() {
            return controller.getTank().waterQuality();
        }

        @Override
        public boolean careWaterBad() {
            return TankWater.isBad(controller.getTank());
        }

        @Override
        public boolean careCrowded() {
            return controller.isCrowded();
        }

        @Override
        public boolean careLowOxygen(boolean labyrinth) {
            return TankAeration.lowFor(controller.getTank(), labyrinth);
        }

        @Override
        public boolean careNitrateHigh() {
            return TankNitrate.high(controller.getTank());
        }

        @Override
        public boolean careCleaners() {
            return org.overengineer.bettacraft.reef.ReefCare.cleaners(controller.getTank());
        }

        @Override
        public TankData careTank() {
            return controller.getTank();
        }

        @Override
        public FeederBlockEntity careFeeder(ServerLevel level) {
            return TankCare.findFeeder(level, controller.getTank());
        }

        @Override
        public void careLog(ServerLevel level, String key, String... args) {
            TankCare.log(level, controller, key, args);
        }

        @Override
        public void careChanged() {
            controller.markTankChanged();
        }

        @Override
        public void careDirty() {
            controller.setChanged();
        }

        @Override
        public void careGrownUp(ServerLevel level, Entity animal) {
            if (animal instanceof org.overengineer.bettacraft.entity.betta.BettaEntity b) {
                org.overengineer.bettacraft.progression.Progress.onGrownUp(level, controller, b);
            } else if (animal instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m) {
                org.overengineer.bettacraft.progression.Progress.onTankmateGrownUp(level, controller, m);
            }
        }

        @Override
        public void careDied(ServerLevel level, Entity animal, String cause) {
            org.overengineer.bettacraft.api.ApiEvents.died(level, controller, animal, cause, null);
            controller.getTank().inhabitants().remove(animal.getUUID());
        }
    }
}
