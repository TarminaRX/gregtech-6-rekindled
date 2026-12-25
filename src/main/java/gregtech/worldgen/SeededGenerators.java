package gregtech.worldgen;

import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.block.OreKind;
import gregtech.material.ReferenceDataLoader;
import gregtech.worldgen.bedrock.BedrockOreGenerator;
import gregtech.worldgen.surface.BushGenerator;
import gregtech.worldgen.surface.GlowtusGenerator;
import gregtech.worldgen.surface.HiveGenerator;
import gregtech.worldgen.surface.RocksGenerator;
import gregtech.worldgen.surface.SticksGenerator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** The {@link SeededGenerator}s of one dimension, in the original's order. */
final class SeededGenerators {
    /** What the export says about them. {@link WorldgenData} has the rest. */
    record Numbers(List<Entry> generators) {
        record Entry(String name, @SerializedName("class") String className, boolean enabled, List<String> lists,
                     int amount, int probability, @Nullable String material, boolean indicatorRocks, boolean indicatorFlowers,
                     @Nullable String flower, int flowerMeta) {}

        private static final Numbers LOADED = ReferenceDataLoader.read("worldgen.json", new TypeToken<Numbers>() {});
    }

    private final int dimension;
    private final List<SeededGenerator> generators;

    SeededGenerators(OreHosts hosts, int dimension, String list, Set<String> skipped) {
        this.dimension = dimension;
        generators = Numbers.LOADED.generators().stream()
                .filter(entry -> entry.enabled() && entry.lists().contains(list) && !skipped.contains(entry.name()))
                .map(entry -> create(entry, hosts)).filter(Objects::nonNull).toList();
        Set<String> names = new HashSet<>();
        for (SeededGenerator generator : generators) {
            if (!names.add(generator.name())) throw new IllegalStateException("Two generators named " + generator.name());
        }
    }

    private static @Nullable SeededGenerator create(Numbers.Entry entry, OreHosts hosts) {
        return switch (entry.className()) {
            case BedrockOreGenerator.ORIGINAL_CLASS -> new BedrockOreGenerator(entry.name(), entry.probability(), entry.material(),
                    entry.indicatorRocks(), entry.indicatorFlowers() ? entry.flower() : null, entry.flowerMeta(),
                    hosts.ore(entry.material(), OreKind.NORMAL)::in, hosts.ore(entry.material(), OreKind.SMALL)::in);
            case RocksGenerator.ORIGINAL_CLASS -> new RocksGenerator(entry.name(), entry.amount(), entry.probability());
            case SticksGenerator.ORIGINAL_CLASS -> new SticksGenerator(entry.name(), entry.amount(), entry.probability());
            case BushGenerator.ORIGINAL_CLASS -> new BushGenerator(entry.name(), entry.amount(), entry.probability());
            case GlowtusGenerator.ORIGINAL_CLASS -> new GlowtusGenerator(entry.name(), entry.amount(), entry.probability());
            case HiveGenerator.ORIGINAL_CLASS -> new HiveGenerator(entry.name());
            default -> null;
        };
    }

    void generate(WorldGenLevel level, ChunkPos chunk, long seed, ChunkBlocks.SurfaceBiomes biomes) {
        Set<String> names = new HashSet<>();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) names.addAll(biomes.oldNamesAt(x, z));
        }
        for (SeededGenerator generator : generators) {
            generator.generate(new SeededGenerator.Site(level, chunk, dimension, random(generator.name(), seed, chunk), names));
        }
    }

    List<String> names() {
        return generators.stream().map(SeededGenerator::name).toList();
    }

    /** The ores that the bedrock of a chunk has. It does not have to exist yet. */
    List<BedrockOreGenerator> bedrockOres(long seed, ChunkPos chunk) {
        List<BedrockOreGenerator> found = new ArrayList<>();
        for (SeededGenerator generator : generators) {
            if (generator instanceof BedrockOreGenerator ore && ore.occurs(random(ore.name(), seed, chunk))) found.add(ore);
        }
        return found;
    }

    Random random(String name, long seed, ChunkPos chunk) {
        return ChunkRandom.create(seed ^ name.hashCode(), dimension, chunk.x, chunk.z);
    }
}
