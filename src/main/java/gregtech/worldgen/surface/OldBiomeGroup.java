package gregtech.worldgen.surface;

import java.util.Collection;
import java.util.Set;

/** The original's groups of biomes, {@code CS.BIOMES_...}, with the names that they had in Minecraft 1.7.10 and other mods. */
public enum OldBiomeGroup {
    JUNGLE("jungle", "junglehills", "jungleedge", "undergound jungle", "jungle island", "extreme jungle", "mini jungle",
            "rainforest hills", "jungle (rwg)"),
    DESERT("desert", "deserthills", "sahara", "red desert", "desert archipelago", "oasis", "sandstone canyon", "sandstone canyon 2",
            "sandstone ranges", "sahel", "lush desert", "desert oil field", "desert island", "mountainous desert", "desert mountains",
            "volcanic desert", "ulterior outback", "hot desert"),
    MESA("mesa", "mesa plateau", "mesa plateau f", "canyon", "mesa (bryce)", "clay hills"),
    SAVANNA("savanna", "savanna plateau", "steppe", "subterranean savannah", "oak savanna", "savannah", "shrubland", "shrublands",
            "roofed shrublands", "xeric savanna", "xeric shrubland", "prairie", "canyon"),
    SWAMP("swampland", "green swamplands", "deepswamp", "land of lakes marsh", "marsh", "lush swamp", "moor", "mire", "bog",
            "twilight swamp", "submerged swamp", "fire swamp"),
    TAIGA("taiga", "taigahills", "cold taiga", "cold taiga hills", "mega taiga", "mega taiga hills", "mountain taiga", "pinelands",
            "tall pine forest", "shield", "cold boreal forest", "cold cypress forest", "cold fir forest", "cold pine forest",
            "boreal archipelago", "boreal forest", "boreal plateau", "twilight highlands", "snowy forest"),
    WOODS("forest", "foresthills", "autumn forest", "elysian forest", "meadow forest", "seasonal forest", "seasonal forest clearing",
            "forested hills", "forested island", "snow forest", "forest island", "forested archipelago", "forested mountains",
            "forested valley", "temperate forest", "redwood forest", "lush redwoods", "redwood", "woodlands", "woodland mountains",
            "woodland field", "woodland hills", "woodland lake", "woodland lake edge", "dark forest", "dark forest center",
            "dense twilight forest", "twilight forest", "firefly forest", "maple woods", "roofed forest", "birch forest",
            "birch forest hills", "pine forest", "rainforest", "rainforest valley", "spruce woods", "autumn woods", "flower forest",
            "birch hills", "temperate rainforest", "pinelands", "tall pine forest", "shield", "mystic grove", "ominous woods",
            "blossom hills", "blossom woods", "aspen forest", "aspen hills", "cypress forest", "silver pine forest",
            "silver pine hills", "fir forest", "flowery archipelago", "oak forest", "pine forest archipelago", "rainforest hills",
            "rainforest mountains", "extreme rainforest mountains"),
    PLAINS("plains", "meadow", "grassland", "flower field", "sunflower plains", "plains (rwg)", "clearing", "twilight clearing",
            "elysian fields", "lowlands", "origin valley", "grassy archipelago", "alfheim", "rainforest plains", "tropics",
            "highlands", "bald hill", "tundra", "low hills", "mining biome"),
    MOUNTAINS("extreme hills", "extreme hills edge", "extreme hills+", "stone beach", "mountainous archipelago", "mountains",
            "mountains edge", "plateau", "highlands", "highlands center", "twilight highlands", "thornlands", "alps", "cliffs",
            "flying mountains", "rock mountains", "snow mountains", "rock island", "valley", "alpine mountains",
            "alpine mountains edge", "alpine tundra", "stone canyon", "stone canyon 2", "rocky desert", "rocky hills",
            "rainforest mountains", "extreme rainforest mountains"),
    RIVER("river", "frozenriver", "lush river", "estuary", "twilight stream", "tropical river", "riparian zone", "sandstone canyon",
            "sandstone canyon 2", "creek bed", "rwg_riverice", "ice river", "rwg_rivercold", "cold river", "rwg_rivertemperate",
            "temperate river", "rwg_riverhot", "hot river", "rwg_riverwet", "wet river", "rwg_riveroasis", "river oasis"),
    WASTELANDS("wasteland", "wastelands", "wasteland mountains", "wasteland forest", "radioactive wasteland");

    private final Set<String> names;

    OldBiomeGroup(String... names) {
        this.names = Set.of(names);
    }

    /** Whether any of these names belongs to the group. The original also knows a mutated variant of each, called M. */
    public boolean hasAny(Collection<String> biomes) {
        return biomes.stream().anyMatch(biome -> names.contains(biome) || biome.endsWith(" m") && names.contains(biome.substring(0, biome.length() - 2)));
    }
}
