package gregtech.worldgen;

import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** Everything that generates in one dimension, in the original order. */
final class DimensionGenerator {
    private final int dimension;
    private final List<OreGenerator> generators;
    private final VeinGrid veins;
    private final SeededGenerators seeded;
    /** Null where there are no layers. */
    private final @Nullable LayerHints hints;

    /**
     * @param dimension number of the dimension in the original, which its random numbers depend on
     * @param list      name of the original's list for everything but veins
     * @param veinList  name of the original's list of veins, or null if there are none
     * @param skipped   names of generators to leave out
     */
    DimensionGenerator(WorldgenData data, OreHosts hosts, int dimension, String list, String veinList, Set<String> skipped) {
        this.dimension = dimension;
        generators = data.generators().stream()
                .filter(generator -> generator.enabled() && generator.lists().contains(list))
                .filter(generator -> !skipped.contains(generator.name()))
                .map(generator -> create(generator, data, hosts))
                .filter(Objects::nonNull)
                .toList();
        veins = new VeinGrid(veinList == null ? List.of() : data.generators(veinList, WorldgenData.VEIN_CLASS).stream()
                .map(vein -> new Vein(vein, hosts)).toList());
        seeded = new SeededGenerators(hosts, dimension, list, skipped);
        hints = generators.stream().anyMatch(StoneLayerGenerator.class::isInstance) ? new LayerHints(hosts) : null;
        if (generators.isEmpty()) throw new IllegalStateException("No world generators in the list " + list);
    }

    /** Null for what this mod does not have yet, such as trees and oil. */
    private static OreGenerator create(WorldgenData.Generator generator, WorldgenData data, OreHosts hosts) {
        return switch (generator.className()) {
            case StoneLayerGenerator.ORIGINAL_CLASS -> new StoneLayerGenerator(data, hosts);
            case NetherQuartzGenerator.ORIGINAL_CLASS -> new NetherQuartzGenerator();
            case WorldgenData.SMALL_ORE_CLASS -> new SmallOreGenerator(generator, hosts);
            default -> null;
        };
    }

    /** Everything, including what lies on the ground and in the bedrock. */
    void generate(WorldGenLevel level, ChunkAccess chunk, ChunkBlocks.SurfaceBiomes biomes, long seed) {
        List<LayerHints.Hint> found = new ArrayList<>();
        generate(chunk, biomes, seed, found);
        LayerHints.place(level, found);
        seeded.generate(level, chunk.getPos(), seed, biomes);
        veins.generateRocks(level, chunk.getPos(), seed, dimension, seeded.random(VeinRocks.NAME, seed, chunk.getPos()));
    }

    /** Only rocks and ores, which the samples of the original cover. */
    void generate(ChunkAccess chunk, ChunkBlocks.SurfaceBiomes biomes, long seed) {
        generate(chunk, biomes, seed, new ArrayList<>());
    }

    SeededGenerators seeded() {
        return seeded;
    }

    private void generate(ChunkAccess chunk, ChunkBlocks.SurfaceBiomes biomes, long seed, List<LayerHints.Hint> found) {
        Random random = ChunkRandom.create(seed, dimension, chunk.getPos().x, chunk.getPos().z);
        LayerNoise noise = new LayerNoise(seed, dimension);
        try (ChunkBlocks blocks = new ChunkBlocks(chunk, biomes)) {
            for (OreGenerator generator : generators) {
                generator.generate(blocks, noise, random);
                // Before anything else joins the layers.
                if (generator instanceof StoneLayerGenerator) found.addAll(hints.find(blocks, seeded.random(LayerHints.NAME, seed, chunk.getPos())));
            }
            veins.generate(blocks, seed, dimension, random);
        }
    }
}
