package org.overengineer.bettacraft.critters;

import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import java.util.Locale;
import javax.annotation.Nullable;

/**
 * The small tank animals of M14 that are data, not entities: dwarf shrimp, dwarf crayfish and snails. Every species
 * has a body plan for the renderer, a size, a walking speed, how it breeds, how long the young need to grow up, the
 * temperatures and the water it tolerates, how much it eats and how many algae it grazes, and its colour loci.
 * <p>
 * Sizes follow the bettas (an adult betta, 6 cm, is half a block long, so one block is about 12 cm).
 */
public enum CritterSpecies {
    // id, group, model, length, speed, glass, breeding, rate/day, egg days, brood, juvenile days, temp, bad water, food, algae, loci
    NEOCARIDINA("neocaridina", Group.SHRIMP, Model.SHRIMP, 0.2, 0.08, true, Breeding.PAIR_BERRIED, 0.35, 2.0, 3, 8, 3.0, 18, 28, 0.45, 0.03, 0.08,
            new String[]{"red", "blue", "yellow", "orange", "green", "black"}, 0x7A6A50),
    DWARF_CRAYFISH("dwarf_crayfish", Group.CRAYFISH, Model.CRAYFISH, 0.34, 0.06, false, Breeding.PAIR_BERRIED, 0.2, 3.0, 3, 6, 4.0, 15, 26, 0.4, 0.07, 0.03,
            new String[]{"orange"}, 0x6E6252),
    ZEBRA_NERITE("zebra_nerite", Group.SNAIL, Model.NERITE, 0.17, 0.025, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 20, 28, 0.35, 0.02, 2.0,
            new String[0], 0xE2C23A),
    HORNED_NERITE("horned_nerite", Group.SNAIL, Model.NERITE, 0.13, 0.022, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 20, 28, 0.35, 0.015, 1.6,
            new String[0], 0xD8B248),
    OLIVE_NERITE("olive_nerite", Group.SNAIL, Model.NERITE, 0.18, 0.024, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 20, 28, 0.35, 0.02, 2.0,
            new String[0], 0x5E6A2E),
    RED_NERITE("red_nerite", Group.SNAIL, Model.NERITE, 0.16, 0.024, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 20, 28, 0.35, 0.02, 2.0,
            new String[0], 0xC4421E),
    // M21.5: the yellow form of the racer nerite in the trade, its own entry (no breeding in fresh water, every one its own shade)
    YELLOW_NERITE("yellow_nerite", Group.SNAIL, Model.NERITE, 0.16, 0.024, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 20, 28, 0.35, 0.02, 2.0,
            new String[0], 0xE4BE2C),
    APPLE_SNAIL("apple_snail", Group.SNAIL, Model.APPLE, 0.4, 0.03, true, Breeding.PAIR_CLUTCH, 0.15, 3.0, 5, 10, 4.0, 20, 30, 0.3, 0.08, 1.5,
            new String[]{"gold", "blue", "purple", "ivory"}, 0x6B5030),
    RAMSHORN("ramshorn", Group.SNAIL, Model.RAMSHORN, 0.12, 0.018, true, Breeding.SELF, 0.1, 0, 1, 2, 3.0, 15, 30, 0.3, 0.015, 0.6,
            new String[]{"pink", "blue", "red"}, 0x8A3A22), // M21.5: red (Red Ramshorn), stronger than the wild red-brown
    BLADDER_SNAIL("bladder_snail", Group.SNAIL, Model.BLADDER, 0.07, 0.02, true, Breeding.SELF, 0.1, 0, 1, 2, 2.0, 10, 30, 0.25, 0.008, 0.3,
            new String[0], 0xA08058),
    TRUMPET_SNAIL("trumpet_snail", Group.SNAIL, Model.TRUMPET, 0.17, 0.012, false, Breeding.SELF, 0.06, 0, 1, 2, 3.0, 18, 32, 0.3, 0.01, 0.1,
            new String[0], 0x6E5A40),
    ASSASSIN_SNAIL("assassin_snail", Group.SNAIL, Model.ASSASSIN, 0.17, 0.02, false, Breeding.PAIR, 0.05, 0, 1, 1, 6.0, 20, 30, 0.3, 0.01, 0.0,
            new String[0], 0xD0A030),
    // M20 reef animals (salt water; they do not breed in a tank): the cleaner shrimp picks parasites off the fish,
    // blue-leg hermit crabs and turbo snails are the clean-up crew of a reef tank (algae, leftovers)
    CLEANER_SHRIMP("cleaner_shrimp", Group.SHRIMP, Model.SHRIMP, 0.45, 0.07, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 23, 28, 0.55, 0.05, 0.05,
            new String[0], 0xD8302A),
    HERMIT_CRAB("hermit_crab", Group.SNAIL, Model.HERMIT, 0.2, 0.045, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 22, 28, 0.35, 0.03, 0.8,
            new String[0], 0x3A6AD0),
    TURBO_SNAIL("turbo_snail", Group.SNAIL, Model.TURBO, 0.3, 0.025, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 22, 28, 0.4, 0.03, 2.5,
            new String[0], 0x6A6A3E),
    // M25 part c: Caridina bee shrimp (soft water; one species with the colour lines of the trade: Crystal Red, Crystal
    // Black, the Taiwan bee factor - alone Blue Bolt, with red Wine Red - and the Tiger line, Orange Eye Blue Tiger),
    // their banding grade (A, S, SS, SSS) is the grade; fewer young than the Neocaridina, cooler water. Not crossable with them.
    CARIDINA("caridina", Group.SHRIMP, Model.SHRIMP, 0.2, 0.08, true, Breeding.PAIR_BERRIED, 0.25, 2.5, 2, 6, 4.0, 18, 26, 0.5, 0.03, 0.06,
            new String[]{"red", "black", "taiwan", "tiger"}, 0x5C524A),
    // M25 part c: the Sulawesi animals of the ancient lakes (hard, warm, alkaline water): the cardinal shrimp (Caridina
    // dennerli, red with white dots, few young) and the Tylomelania (rabbit snails: big cone shells, orange body, one
    // live young at a time)
    SULAWESI_SHRIMP("sulawesi_shrimp", Group.SHRIMP, Model.SHRIMP, 0.17, 0.07, true, Breeding.PAIR_BERRIED, 0.12, 3.0, 1, 4, 5.0, 25, 31, 0.55, 0.025, 0.1,
            new String[0], 0xC8261E),
    TYLOMELANIA("tylomelania", Group.SNAIL, Model.TYLOMELANIA, 0.42, 0.02, true, Breeding.PAIR, 0.05, 0, 1, 1, 8.0, 24, 30, 0.35, 0.03, 0.8,
            new String[0], 0x3A2C22),
    // M29 part d: the big crayfish (about 10 cm, more than twice the dwarf crayfish): the Florida crayfish (Procambarus
    // alleni; wild brown with a blue sheen, the blue and the orange form of the trade as recessive colours) and the
    // marbled crayfish (Procambarus virginalis: only females, every adult carries eggs without a male, the young are her
    // clones). They eat plants, dig up young plants, catch slow fish and small animals (BigCrayfish).
    FLORIDA_CRAYFISH("florida_crayfish", Group.CRAYFISH, Model.CRAYFISH, 0.8, 0.07, false, Breeding.PAIR_BERRIED, 0.12, 4.0, 3, 6, 6.0, 15, 28, 0.35, 0.25, 0.0,
            new String[]{"blue", "orange"}, 0x6A4634),
    MARBLED_CRAYFISH("marbled_crayfish", Group.CRAYFISH, Model.CRAYFISH, 0.72, 0.065, false, Breeding.PARTHENO, 0.2, 3.0, 3, 6, 5.0, 12, 30, 0.3, 0.2, 0.0,
            new String[0], 0x6A6248),
    // M48 part b: the fire shrimp (blood red cleaner shrimp, Lysmata debelius): deep red with white dots and white legs, shy, hides
    // in the rock by day; it also cleans the fish (less eagerly than the cleaner shrimp); does not breed in a tank
    FIRE_SHRIMP("fire_shrimp", Group.SHRIMP, Model.SHRIMP, 0.42, 0.06, true, Breeding.NONE, 0, 0, 0, 0, 3.0, 24, 28, 0.55, 0.05, 0.03,
            new String[0], 0xB01418),
    // M49 part b: the Amano shrimp (Caridina multidentata) of the coastal rivers of Japan and Taiwan: about 5 cm, grey and
    // translucent with a dotted line along the side, the strongest algae eater of the small shrimp. It mates in fresh water,
    // but its larvae drift down to the sea: in a tank they only grow up in brackish water ({@link AmanoLarvae})
    AMANO_SHRIMP("amano_shrimp", Group.SHRIMP, Model.SHRIMP, 0.42, 0.08, true, Breeding.PAIR_BERRIED, 0.18, 3.0, 8, 18, 6.0, 18, 28, 0.45, 0.05, 0.5,
            new String[0], 0x8A8C7A),
    // M81 part a: three more Tylomelania of the Malili lakes of Sulawesi, each its own species (they do not cross; the first
    // one, "tylomelania", is the orange one of the trade): the Himalaya (T. marwotoae: a black body with golden dots and a pale,
    // ribbed shell; the young are black and get their colour as they grow; a little smaller and cooler), the gold (T. sp.
    // "Gold": a golden yellow body under a dark shell) and the chocolate (T. sp. "Chocolate": the biggest, a dark brown body,
    // an almost black shell)
    TYLOMELANIA_HIMALAYA("tylomelania_himalaya", Group.SNAIL, Model.TYLOMELANIA, 0.38, 0.02, true, Breeding.PAIR, 0.05, 0, 1, 1, 8.0, 23, 28, 0.35, 0.03, 0.6,
            new String[0], 0xD8C8A4),
    TYLOMELANIA_GOLD("tylomelania_gold", Group.SNAIL, Model.TYLOMELANIA, 0.44, 0.02, true, Breeding.PAIR, 0.05, 0, 1, 1, 8.0, 24, 30, 0.35, 0.03, 0.8,
            new String[0], 0x3E2C1E),
    TYLOMELANIA_CHOCOLATE("tylomelania_chocolate", Group.SNAIL, Model.TYLOMELANIA, 0.48, 0.018, true, Breeding.PAIR, 0.04, 0, 1, 1, 9.0, 24, 30, 0.35, 0.035, 0.9,
            new String[0], 0x241A14);

    /** Stocking group: how many of them count as one fish ({@code stocking.*PerFish}). */
    public enum Group { SHRIMP, CRAYFISH, SNAIL }

    /** Body plan of the renderer (and of tools/assetgen/critters.py). */
    public enum Model { SHRIMP, CRAYFISH, NERITE, APPLE, RAMSHORN, BLADDER, TRUMPET, ASSASSIN, HERMIT, TURBO, TYLOMELANIA }

    public enum Breeding {
        /** No eggs, no young in fresh water (nerites). */
        NONE,
        /** Male and female; the female carries the eggs under her tail, the young hatch fully formed (shrimp, crayfish). */
        PAIR_BERRIED,
        /** Male and female; the female lays a pink clutch on the glass above the water line (apple snails). */
        PAIR_CLUTCH,
        /** Hermaphrodites: one adult is enough, few eggs at a time (ramshorn, bladder and trumpet snails). */
        SELF,
        /** Male and female, rarely one young at a time (assassin snail). */
        PAIR,
        /** M29 part d: females only; every adult carries eggs without a male, the young are clones (marbled crayfish). */
        PARTHENO
    }

    private final String id;
    private final Group group;
    private final Model model;
    private final double length, speed;
    private final boolean climbsGlass;
    private final Breeding breeding;
    private final double breedRate, eggDays;
    private final int broodMin, broodMax;
    private final double juvenileDays;
    private final float minTemp, maxTemp;
    private final float badWater;
    private final double foodPerDay, algaePerDay;
    private final String[] loci;
    private final int wildColor;

    CritterSpecies(String id, Group group, Model model, double length, double speed, boolean climbsGlass, Breeding breeding, double breedRate,
                   double eggDays, int broodMin, int broodMax, double juvenileDays, float minTemp, float maxTemp, double badWater, double foodPerDay,
                   double algaePerDay, String[] loci, int wildColor) {
        this.id = id;
        this.group = group;
        this.model = model;
        this.length = length;
        this.speed = speed;
        this.climbsGlass = climbsGlass;
        this.breeding = breeding;
        this.breedRate = breedRate;
        this.eggDays = eggDays;
        this.broodMin = broodMin;
        this.broodMax = broodMax;
        this.juvenileDays = juvenileDays;
        this.minTemp = minTemp;
        this.maxTemp = maxTemp;
        this.badWater = (float) badWater;
        this.foodPerDay = foodPerDay;
        this.algaePerDay = algaePerDay;
        this.loci = loci;
        this.wildColor = wildColor;
    }

    public String id() { return id; }
    public Group group() { return group; }
    public Model model() { return model; }
    /** Body length of an adult in blocks. */
    public double length() { return length; }
    /** Walking (crawling) speed in blocks per second. */
    public double speed() { return speed; }
    public boolean climbsGlass() { return climbsGlass; }
    public Breeding breeding() { return breeding; }
    /** Chance per day that a ready adult (female) starts a brood. */
    public double breedRate() { return breedRate; }
    /** Days the female carries her eggs, or a clutch needs to hatch. */
    public double eggDays() { return eggDays; }
    public int broodMin() { return broodMin; }
    public int broodMax() { return broodMax; }
    public double juvenileDays() { return juvenileDays; }
    public float minTemp() { return minTemp; }
    public float maxTemp() { return maxTemp; }
    /** Below this water quality the animal suffers and may die. */
    public float badWater() { return badWater; }
    /** Food portions an adult needs per day (biofilm, algae, leftovers). */
    public double foodPerDay() { return foodPerDay; }
    /** Glass faces of algae an adult grazes clean per day (1 = one fully grown face). */
    public double algaePerDay() { return algaePerDay; }
    /** Colour loci (recessive colour alleles against the wild colour), empty for species with one colour. */
    public String[] loci() { return loci; }
    public int wildColor() { return wildColor; }

    public boolean isShrimp() { return group == Group.SHRIMP; }
    public boolean isCrayfish() { return group == Group.CRAYFISH; }
    public boolean isSnail() { return group == Group.SNAIL; }
    public boolean nerite() { return model == Model.NERITE; }
    public boolean hermaphrodite() { return breeding == Breeding.SELF; }
    public boolean hasSexes() { return breeding != Breeding.SELF; }
    public boolean breeds() { return breeding != Breeding.NONE; }
    /** M29 part d: only females (parthenogenesis). */
    public boolean allFemale() { return breeding == Breeding.PARTHENO; }
    /** M29 part d: one of the big crayfish (Florida, marbled): eats plants, digs them up, catches slow fish and small animals. */
    public boolean big() { return group == Group.CRAYFISH && length >= 0.6; }
    /** M29 part d: how many of the group's stocking share one animal counts (a big crayfish 9 dwarf crayfish, 0.75 fish). */
    public double stockScale() { return big() ? 9.0 : 1.0; }
    /** M81 part a: one of the Tylomelania (rabbit snails; four species of their own, one body plan). */
    public boolean tylomelania() { return model == Model.TYLOMELANIA; }
    /** M81 part a: one young at a time and rare in the wild: the apple, assassin, red and yellow racer nerites and the Tylomelania. */
    public boolean fewAtOnce() {
        return this == APPLE_SNAIL || this == ASSASSIN_SNAIL || this == RED_NERITE || this == YELLOW_NERITE || tylomelania();
    }
    /** Trumpet snails dig into the substrate by day. */
    public boolean burrows() { return this == TRUMPET_SNAIL; }
    /** Animals with a colour line also have a grade (colour density) that is bred up over generations. */
    public boolean hasGrade() { return loci.length > 0; }
    /** M20: a reef animal (salt water). */
    public boolean marine() { return org.overengineer.bettacraft.reef.SaltTolerance.critter(this).marine(); }

    /** M25 part c: the sub-switch this species belongs to (null = only the group, {@link Feature#INVERTEBRATES}). */
    @Nullable
    public Feature feature() {
        return switch (this) {
            case CARIDINA -> Feature.CARIDINA;
            case SULAWESI_SHRIMP, TYLOMELANIA, TYLOMELANIA_HIMALAYA, TYLOMELANIA_GOLD, TYLOMELANIA_CHOCOLATE -> Feature.SULAWESI; // M81: the new Tylomelania
            case YELLOW_NERITE -> Feature.SNAIL_COLORS;
            case FLORIDA_CRAYFISH, MARBLED_CRAYFISH -> Feature.BIG_CRAYFISH;
            case FIRE_SHRIMP -> Feature.REEF_ANIMALS; // M48 part b
            case AMANO_SHRIMP -> Feature.AMANO_SHRIMP; // M49 part b
            default -> null;
        };
    }

    /**
     * M25 part c: whether new animals of this species come from the net, the wild and the trader (M33: the small animals,
     * salt water for the reef animals, and its own switch).
     */
    public boolean available() {
        if (!Features.enabled(Feature.INVERTEBRATES) || marine() && !Features.enabled(Feature.SALTWATER)) return false;
        Feature f = feature();
        return f == null || Features.enabled(f);
    }

    public String translationKey() {
        return "critter.bettacraft." + id;
    }

    public static CritterSpecies byId(String id) {
        CritterSpecies s = byIdOrNull(id);
        return s == null ? NEOCARIDINA : s;
    }

    @Nullable
    public static CritterSpecies byIdOrNull(String id) {
        String k = id.toLowerCase(Locale.ROOT);
        for (CritterSpecies s : values()) if (s.id.equals(k)) return s;
        return null;
    }
}
