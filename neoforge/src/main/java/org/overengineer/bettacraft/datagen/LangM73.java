package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M73 English texts: the update check (client option and chat message). The German ones are in de_de.json; edit both. */
final class LangM73 {
    private LangM73() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("bettacraft.configuration.checkForUpdates", "Check for updates");
        a.accept("bettacraft.configuration.checkForUpdates.tooltip", "Once per game start, ask GitHub (api.github.com, the release list of Bettacraft) whether a newer version for this loader and Minecraft version is out, and say so in the chat with links to CurseForge, Modrinth, the jar and the release page. Nothing about you or your computer is sent. Off: no request and no message");
        a.accept("bettacraft.update.available", "Bettacraft %s is available (installed: %s):");
        a.accept("bettacraft.update.curseforge", "CurseForge");
        a.accept("bettacraft.update.modrinth", "Modrinth");
        a.accept("bettacraft.update.direct", "Direct");
        a.accept("bettacraft.update.github", "GitHub");
        a.accept("bettacraft.update.link.tooltip", "Open %s");
    }
}
