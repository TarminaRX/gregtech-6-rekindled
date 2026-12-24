package gregtech.worldgen;

import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.material.ReferenceDataLoader;

import java.util.List;
import java.util.Set;

/**
 * The world generation of the original mod, read from {@code reference/worldgen.json}. The names match the JSON keys.
 *
 * @param layers          the layers of rock, in the order that {@link LayerNoise} chooses from
 * @param borders         extra ores where one layer lies on another
 * @param randomSmallGems materials of the small ores that turn up at any border
 * @param generators      everything else, in the order that it runs
 */
public record WorldgenData(
        List<Layer> layers, List<Border> borders, List<String> randomSmallGems, List<Generator> generators) {
    public static final String VEIN_CLASS = "gregapi.worldgen.WorldgenOresLarge";
    public static final String SMALL_ORE_CLASS = "gregapi.worldgen.WorldgenOresSmall";

    /**
     * A layer of rock.
     *
     * @param material        name of the rock. Several rocks look the same but have different ores at their borders
     * @param notDeep         whether the deep replacement takes its place near the bottom of the world
     * @param deepReplacement whether this is that replacement
     */
    public record Layer(
            String material, String stone, int stoneMeta, String cobble, int cobbleMeta, String mossy, int mossyMeta,
            String ore, String smallOre, boolean notDeep, boolean deepReplacement, List<LayerOre> ores) {}

    public record Border(String top, String bottom, List<LayerOre> ores) {}

    /**
     * An ore inside a layer or at a border.
     *
     * @param chance chance for each block, as part of {@link gregtech.material.MaterialUnits#UNIT}
     * @param block  a block to use instead of an ore block, or null
     * @param biomes old names of the biomes it is limited to, or null for all
     */
    public record LayerOre(
            String material, long chance, int minY, int maxY, String block, int blockMeta, Set<String> biomes) {
        public LayerOre {
            biomes = biomes == null ? Set.of() : Set.copyOf(biomes);
        }
    }

    /**
     * Anything that generates. Only the values that a kind of generator has are set.
     *
     * @param lists    names of the original's lists that it is in, which decide about the dimensions
     * @param amount   small ores: up to this many in a chunk
     * @param material small ores: what they consist of
     * @param weight   veins: how common they are compared with others
     * @param distance veins: how far from the center of the world they start
     */
    public record Generator(
            String name, @SerializedName("class") String className, boolean enabled, List<String> lists,
            int minY, int maxY, int amount, String material,
            int weight, int distance, int density, int size, String top, String bottom, String between, String spread) {}

    public static WorldgenData load() {
        return ReferenceDataLoader.read("worldgen.json", new TypeToken<WorldgenData>() {});
    }

    /** The active generators of one kind in one of the original's lists. */
    public List<Generator> generators(String list, String className) {
        return generators.stream()
                .filter(generator -> generator.enabled() && generator.className().equals(className))
                .filter(generator -> generator.lists().contains(list))
                .toList();
    }
}
