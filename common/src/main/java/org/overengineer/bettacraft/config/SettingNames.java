package org.overengineer.bettacraft.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * M84 (F6): the names of the options as the config screen shows them, by their key ({@code tank.maxEntities},
 * {@code features.bigTanks.bigAnimals}, a section {@code aeration} or {@code aeration.*}). The handbook writes an option by this name
 * ({@code <Setting key="..."/>}); its key appears only on the settings page and, with the client option
 * {@code handbook.technicalDetails}, behind the name.
 */
public final class SettingNames {
    /** Which of the three config files an option lives in. */
    public enum File { SERVER, COMMON, CLIENT }

    /** One option: its file, the translation key of its name, its default (null for a section). */
    public record Setting(File file, String path, String translationKey, @Nullable Object defaultValue) {
        public boolean section() {
            return defaultValue == null;
        }
    }

    private SettingNames() {}

    public static ModConfigSpec spec(File f) {
        return switch (f) {
            case SERVER -> ServerConfig.SPEC;
            case COMMON -> CommonConfig.SPEC;
            case CLIENT -> ClientConfig.SPEC;
        };
    }

    /** The option or section of this key (a trailing {@code .*} names the section), or null when no config has it. */
    @Nullable
    public static Setting find(String key) {
        String path = key.endsWith(".*") ? key.substring(0, key.length() - 2) : key;
        if (path.isEmpty()) return null;
        List<String> parts = Arrays.asList(path.split("\\."));
        for (File f : File.values()) {
            ModConfigSpec spec = spec(f);
            Object o;
            try {
                o = spec.getSpec().get(parts);
            } catch (RuntimeException e) {
                continue;
            }
            if (o == null) continue;
            String leaf = parts.get(parts.size() - 1);
            if (o instanceof UnmodifiableConfig) {
                String t = spec.getLevelTranslationKey(parts);
                return new Setting(f, path, t != null ? t : "bettacraft.configuration." + leaf, null);
            }
            if (o instanceof ModConfigSpec.ValueSpec v) {
                String t = v.getTranslationKey();
                return new Setting(f, path, t != null ? t : "bettacraft.configuration." + leaf, v.getDefault());
            }
        }
        return null;
    }
}
