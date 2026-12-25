package gregtech.worldgen.ground;

import com.mojang.serialization.Codec;
import gregtech.config.WorldgenSettings;
import gregtech.registry.GTPlacedRocks;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.fluid.PylonGenerator;
import gregtech.worldgen.fluid.SpringGenerator;
import gregtech.worldgen.fluid.WaterGenerator;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Everything of the original that changes the ground and the water of a new chunk. It has to run exactly once per chunk, after the layers
 * of rock and before trees.
 */
public final class GroundFeature extends Feature<GroundFeature.Configuration> {
    public enum Dimension implements StringRepresentable {
        OVERWORLD("overworld", NewChunk.OVERWORLD, "GEN_GT"),
        NETHER("nether", NewChunk.NETHER, "GEN_NETHER");

        private final String name;
        private final int number;
        private final String list;
        private volatile List<GroundGenerator> generators;

        Dimension(String name, int number, String list) {
            this.name = name;
            this.number = number;
            this.list = list;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** Also finds mistakes in the data at startup instead of in the first new chunk. Needs all blocks to be registered. */
        List<GroundGenerator> generators() {
            // Without layers of rock the original runs another list in the overworld, which only lacks the layers.
            if (generators == null) generators = create(this == OVERWORLD && !WorldgenSettings.get().stoneLayers() ? "GEN_OVERWORLD" : list);
            return generators;
        }
    }

    public record Configuration(Dimension dimension) implements FeatureConfiguration {
        static final Codec<Configuration> CODEC = StringRepresentable.fromEnum(Dimension::values)
                .fieldOf("dimension").xmap(Configuration::new, Configuration::dimension).codec();
    }

    public GroundFeature() {
        super(Configuration.CODEC);
    }

    public static void loadGenerators() {
        for (Dimension dimension : Dimension.values()) dimension.generators();
    }

    private static List<GroundGenerator> create(String list) {
        List<OriginalGenerator> originals = OriginalGenerator.of(list);
        return Stream.concat(originals.stream().map(GroundFeature::create).filter(Objects::nonNull), Stream.of(new SpringGenerator(originals))).toList();
    }

    /** Null for what others take care of, such as ores and trees. */
    private static GroundGenerator create(OriginalGenerator original) {
        return switch (original.className()) {
            case WaterGenerator.SEA_CLASS -> WaterGenerator.sea(original.name());
            case WaterGenerator.RIVER_CLASS -> WaterGenerator.river(original.name());
            case WaterGenerator.SWAMP_CLASS -> WaterGenerator.swamp(original.name());
            case PylonGenerator.ORIGINAL_CLASS -> new PylonGenerator(original.name());
            case BlackSandGenerator.ORIGINAL_CLASS -> new BlackSandGenerator(original);
            case TurfGenerator.ORIGINAL_CLASS -> new TurfGenerator(original);
            case PitGenerator.ORIGINAL_CLASS -> new PitGenerator(original);
            case NetherClayGenerator.ORIGINAL_CLASS -> new NetherClayGenerator();
            case NetherCrystalGenerator.ORIGINAL_CLASS -> new NetherCrystalGenerator(original);
            case ColtanGenerator.ORIGINAL_CLASS -> new ColtanGenerator(original);
            case NetherRockGenerator.ORIGINAL_CLASS -> new NetherRockGenerator(original.name(), GTPlacedRocks::generateRock);
            default -> null;
        };
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        Dimension dimension = context.config().dimension();
        NewChunk chunk = new NewChunk(context.level(), context.level().getChunk(context.origin()), dimension.number);
        for (GroundGenerator generator : dimension.generators()) generator.generate(chunk);
        return true;
    }
}
