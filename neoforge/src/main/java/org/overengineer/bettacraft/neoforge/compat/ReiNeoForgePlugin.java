package org.overengineer.bettacraft.neoforge.compat;

/**
 * M84.2: our REI plugin on NeoForge. REI finds client plugins there by this annotation (on Fabric by the entry point
 * {@code rei_client}); the plugin itself is shared ({@link org.overengineer.bettacraft.compat.rei.BettaCraftReiPlugin}).
 */
@me.shedaniel.rei.forge.REIPluginClient
public final class ReiNeoForgePlugin extends org.overengineer.bettacraft.compat.rei.BettaCraftReiPlugin {
}
