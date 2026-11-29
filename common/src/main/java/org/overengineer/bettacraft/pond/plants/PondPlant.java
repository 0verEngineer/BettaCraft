package org.overengineer.bettacraft.pond.plants;

import java.util.Locale;
import javax.annotation.Nullable;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M71 part C: the plants of garden ponds and their banks, one block (and its item) per entry; the water lily has four flower
 * colours, so the four entries share the species {@code water_lily}. Pure data (unit tests, datagen and the handbook read it):
 * growth form, the water depth it is planted in, the water temperature it grows in, how much salt it bears, how fast it grows
 * and the light it wants. They grow and spread only in a working pond ({@link PondPlantLife}).
 */
public enum PondPlant {
    WATER_LILY_WHITE("water_lily_white", "water_lily", "Nymphaea alba", Form.FLOATING, 1, 4, 10, 30, 2, 1.5, PlantSpecies.Light.HIGH, false),
    WATER_LILY_PINK("water_lily_pink", "water_lily", "Nymphaea", Form.FLOATING, 1, 4, 10, 30, 2, 1.5, PlantSpecies.Light.HIGH, false),
    WATER_LILY_RED("water_lily_red", "water_lily", "Nymphaea", Form.FLOATING, 1, 4, 10, 30, 2, 1.5, PlantSpecies.Light.HIGH, false),
    WATER_LILY_YELLOW("water_lily_yellow", "water_lily", "Nymphaea", Form.FLOATING, 1, 4, 10, 30, 2, 1.5, PlantSpecies.Light.HIGH, false),
    /** Nelumbo nucifera: its round leaves and pink flowers stand high above the water; warm water only. */
    SACRED_LOTUS("sacred_lotus", "sacred_lotus", "Nelumbo nucifera", Form.TALL, 1, 1, 18, 35, 2, 2, PlantSpecies.Light.HIGH, false),
    /** Nuphar lutea: oval floating leaves and small yellow globes on stalks, also in deeper and cooler water. */
    YELLOW_POND_LILY("yellow_pond_lily", "yellow_pond_lily", "Nuphar lutea", Form.FLOATING, 1, 5, 6, 28, 3, 1.5, PlantSpecies.Light.MID, false),
    /** Butomus umbellatus: narrow three-edged leaves and an umbel of pink flowers. */
    FLOWERING_RUSH("flowering_rush", "flowering_rush", "Butomus umbellatus", Form.TALL, 0, 1, 8, 28, 3, 1.5, PlantSpecies.Light.HIGH, true),
    /** Typha latifolia: broad blade leaves and the brown cobs. */
    CATTAIL("cattail", "cattail", "Typha latifolia", Form.TALL, 0, 1, 5, 32, 8, 1, PlantSpecies.Light.HIGH, true),
    /** Phragmites australis: tall stalks with feathery panicles; bears brackish water. */
    COMMON_REED("common_reed", "common_reed", "Phragmites australis", Form.TALL, 0, 1, 4, 32, 15, 1, PlantSpecies.Light.HIGH, true),
    /** Caltha palustris: round glossy leaves and golden cups in spring, on the wet bank and in the shallowest water. */
    MARSH_MARIGOLD("marsh_marigold", "marsh_marigold", "Caltha palustris", Form.LOW, 0, 1, 2, 24, 2, 1.5, PlantSpecies.Light.MID, true),
    /** Pontederia cordata: heart-shaped leaves and blue flower spikes. */
    PICKERELWEED("pickerelweed", "pickerelweed", "Pontederia cordata", Form.TALL, 0, 1, 12, 32, 3, 1.5, PlantSpecies.Light.HIGH, true),
    /** Iris pseudacorus: a fan of sword leaves and yellow flowers. */
    YELLOW_FLAG_IRIS("yellow_flag_iris", "yellow_flag_iris", "Iris pseudacorus", Form.TALL, 0, 1, 5, 28, 8, 1.5, PlantSpecies.Light.MID, true),
    /** Hippuris vulgaris: upright stems with whorls of narrow leaves, the foot always in the water. */
    MARES_TAIL("mares_tail", "mares_tail", "Hippuris vulgaris", Form.TALL, 1, 1, 4, 26, 5, 1, PlantSpecies.Light.MID, false),
    /** Stratiotes aloides: a rosette of stiff, serrated leaves under the water. */
    WATER_SOLDIER("water_soldier", "water_soldier", "Stratiotes aloides", Form.SUBMERGED, 1, 4, 6, 26, 2, 1.5, PlantSpecies.Light.MID, false),
    /** Hottonia palustris: feathery leaves under the water and a stalk of pale lilac flowers. */
    WATER_VIOLET("water_violet", "water_violet", "Hottonia palustris", Form.SUBMERGED, 1, 3, 5, 24, 2, 2, PlantSpecies.Light.MID, false),
    /** Sagittaria sagittifolia: arrow-shaped leaves above the water and white flowers. */
    ARROWHEAD("arrowhead", "arrowhead", "Sagittaria sagittifolia", Form.TALL, 0, 1, 8, 28, 3, 1.5, PlantSpecies.Light.HIGH, true);

    /** How the plant grows in the pond. */
    public enum Form {
        /** Leaves floating on the surface (a block on the water like the lily pad). */
        FLOATING,
        /** Two blocks high: the foot in shallow water (the lower half waterlogged) or on the wet bank. */
        TALL,
        /** One block: in the shallowest water or on the wet bank. */
        LOW,
        /** Under water on the bottom (waterlogged). */
        SUBMERGED
    }

    private final String id, species, latin;
    private final Form form;
    private final int minDepth, maxDepth;
    private final double tempMin, tempMax, saltMax, daysPerStage;
    private final PlantSpecies.Light light;
    private final boolean bank;

    PondPlant(String id, String species, String latin, Form form, int minDepth, int maxDepth, double tempMin, double tempMax, double saltMax,
              double daysPerStage, PlantSpecies.Light light, boolean bank) {
        this.id = id;
        this.species = species;
        this.latin = latin;
        this.form = form;
        this.minDepth = minDepth;
        this.maxDepth = maxDepth;
        this.tempMin = tempMin;
        this.tempMax = tempMax;
        this.saltMax = saltMax;
        this.daysPerStage = daysPerStage;
        this.light = light;
        this.bank = bank;
    }

    /** Block and item id path. */
    public String id() { return id; }

    /** The species (the handbook page): the four water lilies share {@code water_lily}. */
    public String species() { return species; }

    public String latin() { return latin; }

    public Form form() { return form; }

    /** Water depth (water blocks from the floor to the surface) it is planted in; 0 = also on the bank. */
    public int minDepth() { return bank ? 0 : minDepth; }

    public int maxDepth() { return maxDepth; }

    /** Water temperature it grows in (degrees C); a few degrees outside half as fast, further out it rests. */
    public double tempMin() { return tempMin; }

    public double tempMax() { return tempMax; }

    /** Salinity (ppt) it bears; in saltier water it does not grow and cannot be planted. */
    public double saltMax() { return saltMax; }

    /** In-game days per growth stage at full conditions (young, grown, flowering), then it spreads at that pace. */
    public double daysPerStage() { return daysPerStage; }

    public PlantSpecies.Light light() { return light; }

    /** Also grows on the wet bank next to the water (not only with its foot in the water). */
    public boolean bank() { return bank; }

    /** Whether it flowers (shows its flowers when grown). */
    public boolean flowers() { return this != MARES_TAIL; }

    @Nullable
    public static PondPlant byId(String id) {
        for (PondPlant p : values()) if (p.id.equals(id)) return p;
        return null;
    }

    /** The species ids (one handbook page each), in order. */
    public static java.util.List<String> speciesIds() {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (PondPlant p : values()) out.add(p.species);
        return java.util.List.copyOf(out);
    }

    public String formId() {
        return form.name().toLowerCase(Locale.ROOT);
    }
}
