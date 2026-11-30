package org.overengineer.bettacraft.platform.event;

/**
 * M72: the game event of NeoForge's name and getters, fired by each loader (see {@link GameEvents}) on the server thread
 * when the server stops, before it saves the worlds and drops the chunk tickets (NeoForge: after the last tick; Fabric:
 * at the start of {@code MinecraftServer#stopServer}).
 */
public class ServerStoppingEvent extends GameEvent {
    private final net.minecraft.server.MinecraftServer server;

    public ServerStoppingEvent(net.minecraft.server.MinecraftServer server) {
        this.server = server;
    }

    public net.minecraft.server.MinecraftServer getServer() {
        return server;
    }
}
