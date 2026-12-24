package gregtech.worldgen;

import com.mojang.serialization.Codec;
import gregtech.block.tree.GrowingSpace;
import gregtech.block.tree.TreeType;
import gregtech.block.tree.TreeTypes;
import gregtech.registry.GTTrees;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** One grown tree, with its lowest log at the given place. Saplings and new chunks both use it. */
public final class TreeFeature extends Feature<TreeFeature.Configuration> {
    public record Configuration(TreeType tree) implements FeatureConfiguration {
        static final Codec<Configuration> CODEC = Codec.STRING.xmap(TreeTypes::byName, TreeType::name)
                .fieldOf("tree").xmap(Configuration::new, Configuration::tree).codec();
    }

    public TreeFeature() {
        super(Configuration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        TreeType tree = context.config().tree();
        return tree.shape().grow(new GrowingSpace(context.level(), context.origin()), GTTrees.get(tree), context.random());
    }
}
