package gregtech.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The biomes that decide what kind of water lies in them, by the names that they had in Minecraft 1.7.10 and other mods. */
public final class OldWaters {
    public static final Set<String> SEA = Set.of(
            "ocean", "frozenocean", "deep ocean", "coral reef", "kelp forest", "mangrove", "ocean oil field", "improved oceans", "tropical ocean",
            "rwg_oceanice", "rwg_oceancold", "rwg_oceantemperate", "rwg_oceanhot", "rwg_oceanwet", "rwg_oceanoasis", "ice ocean", "cold ocean",
            "temperate ocean", "hot ocean", "wet ocean", "ocean oasis");
    private static final Set<String> SHORE = Set.of(
            "beach", "cold beach", "stone beach", "mushroomislandshore", "tropical beach");
    public static final Set<String> SEA_AND_BEACH = join(SEA, SHORE);
    public static final Set<String> RIVER = Set.of(
            "river", "frozenriver", "lush river", "estuary", "twilight stream", "tropical river", "riparian zone", "sandstone canyon",
            "sandstone canyon 2", "creek bed", "rwg_riverice", "ice river", "rwg_rivercold", "cold river", "rwg_rivertemperate", "temperate river",
            "rwg_riverhot", "hot river", "rwg_riverwet", "wet river", "rwg_riveroasis", "river oasis");
    private static final Set<String> LAKE = Set.of(
            "tropical lake", "twilight lake", "lake", "oasis", "woodland lake", "woodland lake edge");
    private static final Set<String> RIVER_AND_LAKE = join(RIVER, LAKE);
    /** Where water comes back by itself. */
    private static final Set<String> INFINITE_WATER = join(SEA_AND_BEACH, RIVER_AND_LAKE);
    public static final Set<String> SWAMP = Set.of(
            "swampland", "green swamplands", "deepswamp", "land of lakes marsh", "marsh", "lush swamp", "moor", "mire", "bog", "twilight swamp",
            "submerged swamp", "fire swamp");
    /** Plains and savannas, which have pits of clay. */
    public static final Set<String> OPEN_LAND = Set.of(
            "plains", "meadow", "grassland", "flower field", "sunflower plains", "plains (rwg)", "clearing", "twilight clearing", "elysian fields",
            "lowlands", "origin valley", "grassy archipelago", "alfheim", "rainforest plains", "tropics", "highlands", "bald hill", "tundra",
            "low hills", "mining biome", "savanna", "savanna plateau", "steppe", "subterranean savannah", "oak savanna", "savannah", "shrubland",
            "shrublands", "roofed shrublands", "xeric savanna", "xeric shrubland", "prairie", "canyon");

    private OldWaters() {}

    public static boolean isSeaOrBeach(Holder<Biome> biome) {
        return isIn(biome, SEA_AND_BEACH);
    }

    public static boolean isRiverOrLake(Holder<Biome> biome) {
        return isIn(biome, RIVER_AND_LAKE);
    }

    public static boolean isInfiniteWater(Holder<Biome> biome) {
        return isIn(biome, INFINITE_WATER);
    }

    /** Whether one of a few names is in a group. The original also knows a mutated variant of each biome, called M. */
    public static boolean areIn(Collection<String> names, Set<String> group) {
        for (String name : names) {
            if (group.contains(name) || name.endsWith(" m") && group.contains(name.substring(0, name.length() - 2))) return true;
        }
        return false;
    }

    private static boolean isIn(Holder<Biome> biome, Set<String> group) {
        return biome.unwrapKey().filter(key -> areIn(OldBiomes.namesOf(key), group)).isPresent();
    }

    private static Set<String> join(Set<String> first, Set<String> second) {
        return Stream.concat(first.stream(), second.stream()).collect(Collectors.toUnmodifiableSet());
    }
}
