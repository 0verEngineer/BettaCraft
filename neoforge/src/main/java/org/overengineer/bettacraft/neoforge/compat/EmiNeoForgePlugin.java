package org.overengineer.bettacraft.neoforge.compat;

/**
 * M84.2: our EMI plugin on NeoForge. EMI finds plugins there by this annotation (on Fabric by the entry point {@code emi});
 * the plugin itself is shared ({@link org.overengineer.bettacraft.compat.emi.BettaCraftEmiPlugin}).
 */
@dev.emi.emi.api.EmiEntrypoint
public final class EmiNeoForgePlugin extends org.overengineer.bettacraft.compat.emi.BettaCraftEmiPlugin {
}
