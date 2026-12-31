package org.overengineer.bettacraft.aquarist;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * M85 (point 8): the hired aquarist is a woman or a man, as the name says (the names of {@link AquaristEntity#NAMES}; a name tag
 * with a name of the lists changes it, another name keeps it). Every text about one aquarist exists twice: the key for him and
 * {@code <key>.she} for her (en: generated from the key's text by {@link #she}; de: in de_de.json by hand). Texts about aquarists in
 * general (the config, the handbook, "an aquarist comes by day") speak of nobody in particular.
 */
public final class AquaristWords {
    /** The first names of the aquarists (chosen by the UUID; the order stays, so an aquarist keeps his name). */
    public static final String[] NAMES = {"Lena", "Finn", "Mika", "Jonas", "Aiko", "Ravi", "Sofia", "Mateo", "Noor", "Emil", "Ida", "Kai", "Yuki",
            "Tomas", "Marta", "Lars", "Ana", "Oskar", "Leni", "Paul", "Mila", "Theo", "Nora", "Jan", "Lea", "Hugo", "Ella", "Ben", "Zoe", "Anouk"};
    /** The names of the list that are women's names; the others are men's names. */
    public static final Set<String> FEMALE_NAMES = Set.of("Lena", "Aiko", "Sofia", "Noor", "Ida", "Yuki", "Marta", "Ana", "Leni", "Mila", "Nora",
            "Lea", "Ella", "Zoe", "Anouk");
    public static final Set<String> MALE_NAMES = Set.of("Finn", "Mika", "Jonas", "Ravi", "Mateo", "Emil", "Kai", "Tomas", "Lars", "Oskar", "Paul",
            "Theo", "Jan", "Hugo", "Ben");

    /** The keys with a {@code .she} form (texts about one particular aquarist). */
    public static final Set<String> GENDERED = Set.of(
            "gui.bettacraft.aquarist.assign.basin.tooltip", "gui.bettacraft.aquarist.assign.bed.tooltip", "gui.bettacraft.aquarist.assign.chest.tooltip",
            "gui.bettacraft.aquarist.assign.plant_chest.tooltip", "gui.bettacraft.aquarist.auto.basin.tooltip", "gui.bettacraft.aquarist.auto.bed.tooltip",
            "gui.bettacraft.aquarist.auto.chest.tooltip", "gui.bettacraft.aquarist.auto.plant_chest.tooltip", "gui.bettacraft.aquarist.chest_food",
            "gui.bettacraft.aquarist.chest_no_food", "gui.bettacraft.aquarist.dismiss.tooltip", "gui.bettacraft.aquarist.find_home.tooltip",
            "gui.bettacraft.aquarist.food_missing.bottles", "gui.bettacraft.aquarist.food_missing.buckets", "gui.bettacraft.aquarist.food_missing.chest_room",
            "gui.bettacraft.aquarist.food_missing.fuel", "gui.bettacraft.aquarist.food_missing.furnace", "gui.bettacraft.aquarist.food_missing.water",
            "gui.bettacraft.aquarist.food_missing_title", "gui.bettacraft.aquarist.food_no_making", "gui.bettacraft.aquarist.food_stock.tooltip",
            "gui.bettacraft.aquarist.friend.free", "gui.bettacraft.aquarist.friend.hire", "gui.bettacraft.aquarist.friend.home_text",
            "gui.bettacraft.aquarist.friend.offer_text", "gui.bettacraft.aquarist.friend.team_after", "gui.bettacraft.aquarist.friend.wage",
            "gui.bettacraft.aquarist.no_bed", "gui.bettacraft.aquarist.no_tanks", "gui.bettacraft.aquarist.no_tanks_no_workplace",
            "gui.bettacraft.aquarist.no_workplace", "gui.bettacraft.aquarist.plant_chest_none", "gui.bettacraft.aquarist.rearing.add_tooltip",
            "gui.bettacraft.aquarist.rearing.no_candidate", "gui.bettacraft.aquarist.rearing.not_his", "gui.bettacraft.aquarist.status.offering",
            "gui.bettacraft.aquarist.tank.foreign", "gui.bettacraft.aquarist.tank.own", "gui.bettacraft.aquarist.tank.released",
            "gui.bettacraft.aquarist.tanks.at", "gui.bettacraft.aquarist.tanks.select", "gui.bettacraft.aquarist.task.feed.tooltip",
            "gui.bettacraft.aquarist.task.food.level3", "gui.bettacraft.aquarist.task.food.tooltip", "gui.bettacraft.aquarist.task.water.tooltip",
            "gui.bettacraft.aquarist.team.recommends", "gui.bettacraft.aquarist.team.you_recommend", "gui.bettacraft.aquarist.unpaid",
            "message.bettacraft.aquarist.assign_basin", "message.bettacraft.aquarist.assign_bed", "message.bettacraft.aquarist.assign_chest",
            "message.bettacraft.aquarist.assign_far", "message.bettacraft.aquarist.assign_no_access", "message.bettacraft.aquarist.assign_plant_chest",
            "message.bettacraft.aquarist.assigned_basin", "message.bettacraft.aquarist.assigned_bed", "message.bettacraft.aquarist.assigned_chest",
            "message.bettacraft.aquarist.assigned_plant_chest", "message.bettacraft.aquarist.coming", "message.bettacraft.aquarist.friend.declined",
            "message.bettacraft.aquarist.friend.hired_wait", "message.bettacraft.aquarist.friend.offer", "message.bettacraft.aquarist.friend.talk_button",
            "message.bettacraft.aquarist.friend.talk_hover", "message.bettacraft.aquarist.not_yours", "message.bettacraft.aquarist.offers_to",
            "message.bettacraft.aquarist.path.nowhere", "message.bettacraft.aquarist.rearing_not_his", "message.bettacraft.aquarist.team.friend_offered",
            "message.bettacraft.aquarist.team.go_to", "message.bettacraft.aquarist.too_far", "message.bettacraft.food_bench.aquarist_level",
            "message.bettacraft.food_bench.aquarist_missing", "message.bettacraft.food_bench.aquarist_off", "message.bettacraft.food_bench.aquarist_ok");

    private static final Pattern WORD = Pattern.compile("\\b(he|his|him|himself)\\b", Pattern.CASE_INSENSITIVE);

    private AquaristWords() {}

    /** True for a woman's name of the list, false for a man's name, null for any other name. */
    @Nullable
    public static Boolean femaleName(@Nullable String name) {
        if (name == null) return null;
        String n = name.trim();
        if (FEMALE_NAMES.contains(n)) return Boolean.TRUE;
        if (MALE_NAMES.contains(n)) return Boolean.FALSE;
        return null;
    }

    /** The key for this aquarist: {@code <key>.she} for a woman when the key has that form. */
    public static String key(String key, boolean female) {
        return female && GENDERED.contains(key) ? key + ".she" : key;
    }

    public static MutableComponent tr(boolean female, String key, Object... args) {
        return Component.translatable(key(key, female), args);
    }

    public static MutableComponent tr(@Nullable AquaristEntity npc, String key, Object... args) {
        return tr(npc != null && npc.female(), key, args);
    }

    /** English: the text about him turned into the text about her (he/his/him/himself; "not his" at the end: "not hers"). */
    public static String she(String text) {
        String s = text.replaceAll("\\bnot his\\b(?!\\s+\\p{L})", "not hers");
        Matcher m = WORD.matcher(s);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String w = m.group(1);
            String r = switch (w.toLowerCase(Locale.ROOT)) {
                case "he" -> "she";
                case "himself" -> "herself";
                default -> "her";
            };
            if (Character.isUpperCase(w.charAt(0))) r = Character.toUpperCase(r.charAt(0)) + r.substring(1);
            m.appendReplacement(b, r);
        }
        m.appendTail(b);
        return b.toString();
    }
}
