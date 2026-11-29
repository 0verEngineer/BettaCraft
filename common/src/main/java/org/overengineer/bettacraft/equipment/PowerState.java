package org.overengineer.bettacraft.equipment;

/**
 * M69.5 point 13: a device that knows whether it stands still for lack of power (server side; its look follows it through
 * its block state or synced data, see {@link org.overengineer.bettacraft.tank.PowerLook}). Shown as "No power" in the overlays.
 */
public interface PowerState {
    /** The device wants to work but does not, because it has no FE (only while {@code power.costs} is EASY or HARD). */
    boolean lacksPower();
}
