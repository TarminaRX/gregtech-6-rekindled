package gregtech.worldgen;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The names that biomes had in Minecraft 1.7.10. Many ores of the original only exist in certain biomes, which it knows
 * by name.
 *
 * <p>Newer biomes count as the old ones they are most like.
 */
public final class OldBiomes {
    private static final Map<ResourceKey<Biome>, Set<String>> NAMES = new HashMap<>();

    static {
        add(Biomes.SNOWY_PLAINS, "ice plains");
        add(Biomes.ICE_SPIKES, "ice plains spikes");
        add(Biomes.SWAMP, "swampland");
        add(Biomes.MANGROVE_SWAMP, "swampland");
        add(Biomes.DARK_FOREST, "roofed forest");
        add(Biomes.OLD_GROWTH_BIRCH_FOREST, "birch forest");
        add(Biomes.OLD_GROWTH_PINE_TAIGA, "mega taiga");
        add(Biomes.OLD_GROWTH_SPRUCE_TAIGA, "mega taiga");
        add(Biomes.SNOWY_TAIGA, "cold taiga");
        add(Biomes.WINDSWEPT_HILLS, "extreme hills");
        add(Biomes.WINDSWEPT_GRAVELLY_HILLS, "extreme hills");
        add(Biomes.WINDSWEPT_FOREST, "extreme hills+");
        add(Biomes.WINDSWEPT_SAVANNA, "savanna");
        add(Biomes.SPARSE_JUNGLE, "jungleedge");
        add(Biomes.BAMBOO_JUNGLE, "jungle");
        add(Biomes.BADLANDS, "mesa");
        add(Biomes.ERODED_BADLANDS, "mesa (bryce)");
        add(Biomes.WOODED_BADLANDS, "mesa plateau f");
        add(Biomes.FROZEN_RIVER, "frozenriver");
        add(Biomes.SNOWY_BEACH, "cold beach");
        add(Biomes.STONY_SHORE, "stone beach");
        add(Biomes.WARM_OCEAN, "ocean");
        add(Biomes.LUKEWARM_OCEAN, "ocean");
        add(Biomes.DEEP_LUKEWARM_OCEAN, "deep ocean");
        add(Biomes.COLD_OCEAN, "ocean");
        add(Biomes.DEEP_COLD_OCEAN, "deep ocean");
        add(Biomes.FROZEN_OCEAN, "frozenocean");
        add(Biomes.DEEP_FROZEN_OCEAN, "frozenocean");
        add(Biomes.MUSHROOM_FIELDS, "mushroomisland");
        add(Biomes.CHERRY_GROVE, "extreme hills");
        add(Biomes.GROVE, "extreme hills", "cold taiga");
        add(Biomes.SNOWY_SLOPES, "extreme hills", "ice mountains");
        add(Biomes.FROZEN_PEAKS, "extreme hills", "ice mountains");
        add(Biomes.JAGGED_PEAKS, "extreme hills", "ice mountains");
        add(Biomes.STONY_PEAKS, "extreme hills");
    }

    private OldBiomes() {}

    /** Biomes without an entry kept their name. That includes many from mods, which the original also knows by name. */
    public static Set<String> namesOf(ResourceKey<Biome> biome) {
        Set<String> names = NAMES.get(biome);
        return names != null ? names : Set.of(biome.location().getPath().replace('_', ' '));
    }

    private static void add(ResourceKey<Biome> biome, String... oldNames) {
        NAMES.put(biome, Set.of(oldNames));
    }
}
