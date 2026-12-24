package gregtech.block.tree;

import gregtech.GregTech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Optional;

/** Grows in two steps, by itself or with bone meal, with the same chances as saplings of vanilla. */
public final class TreeSaplingBlock extends SaplingBlock {
    private static final VoxelShape SHAPE = Block.box(1.6, 0, 1.6, 14.4, 12.8, 14.4);

    public TreeSaplingBlock(TreeType type) {
        super(new TreeGrower(GregTech.id(type.name()).toString(), Optional.empty(), Optional.of(featureOf(type)), Optional.empty()),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.PLANT)
                        .noCollission()
                        .randomTicks()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY));
    }

    /** The grown tree. It is a file, so that data packs can change it. */
    public static ResourceKey<ConfiguredFeature<?, ?>> featureOf(TreeType type) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, GregTech.id("tree/" + type.name()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
