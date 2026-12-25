package gregtech.fluid.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/** Fresh water that never runs dry. In a bucket it is ordinary water. */
public final class RiverBlock extends WaterlikeBlock {
    public RiverBlock(WorldFluidKind kind) {
        super(kind, properties(kind));
    }

    @Override
    Fluid contained() {
        return Fluids.WATER;
    }

    @Override
    int delay() {
        return 20;
    }

    /** The only one that vanilla's own bucket works on. The hole closes by itself. */
    @Override
    public ItemStack pickupBlock(@Nullable Player player, LevelAccessor level, BlockPos pos, BlockState state) {
        if (!isSource(state)) return ItemStack.EMPTY;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL_IMMEDIATE);
        return new ItemStack(Items.WATER_BUCKET);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        if (level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)) level.setBlock(pos.below(), Blocks.COARSE_DIRT.defaultBlockState(), UPDATE_CLIENTS);
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
    }

    @Override
    boolean settle(ServerLevel level, BlockPos pos) {
        if (isSource(level.getBlockState(pos))) return true;
        int full = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) if (isSourceOfThis(level.getBlockState(pos.relative(side)))) full++;
        if (full >= 2) put(level, pos);
        return true;
    }
}
