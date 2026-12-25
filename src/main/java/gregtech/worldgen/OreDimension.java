package gregtech.worldgen;

import gregtech.config.WorldgenSettings;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** The dimensions with ores, and what the original generates in them by default. */
public enum OreDimension implements StringRepresentable {
    /** With layers of rock, which is the default, the original has no large veins here. Without, it has them instead. */
    OVERWORLD("overworld", 0, "GEN_GT", null, Set.of()) {
        @Override
        String list() {
            return WorldgenSettings.get().stoneLayers() ? super.list() : "GEN_OVERWORLD";
        }

        @Override
        String veinList() {
            return WorldgenSettings.get().stoneLayers() ? super.veinList() : "ORE_OVERWORLD";
        }
    },
    /** The original leaves out its own ancient debris if there is a real one. */
    NETHER("nether", -1, "GEN_NETHER", "ORE_NETHER", Set.of("ore.small.ancientdebris")),
    END("end", 1, "GEN_END", "ORE_END", Set.of());

    private final String name;
    private final int number;
    private final String list;
    private final String veinList;
    private final Set<String> skipped;

    OreDimension(String name, int number, String list, String veinList, Set<String> skipped) {
        this.name = name;
        this.number = number;
        this.list = list;
        this.veinList = veinList;
        this.skipped = skipped;
    }

    String list() {
        return list;
    }

    String veinList() {
        return veinList;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    DimensionGenerator generator() {
        return Loaded.GENERATORS.get(this);
    }

    /**
     * Whether the bedrock of a chunk has an ore, which leaves no room for a spring. Follows from the seed alone, so it does not matter
     * whether that chunk is finished.
     */
    public boolean hasOreInBedrock(long seed, ChunkPos chunk) {
        return !generator().seeded().bedrockOres(seed, chunk).isEmpty();
    }

    /** Finds mistakes in the data at startup instead of in the first new chunk. Needs all blocks to be registered. */
    public static void loadGenerators() {
        for (OreDimension dimension : values()) dimension.generator();
    }

    private static final class Loaded {
        static final Map<OreDimension, DimensionGenerator> GENERATORS = new EnumMap<>(OreDimension.class);

        static {
            WorldgenData data = WorldgenData.load();
            OreHosts hosts = new OreHosts();
            for (OreDimension dimension : values()) {
                GENERATORS.put(dimension, new DimensionGenerator(
                        data, hosts, dimension.number, dimension.list(), dimension.veinList(), dimension.skipped));
            }
        }
    }
}
