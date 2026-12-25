package gregtech.fluid.world;

import gregtech.worldgen.OldWaters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Salt water, which slowly takes over all other water that touches the sea, but not whole rivers. */
public final class SeaBlock extends WaterlikeBlock {
    /** With fewer full corners than this, it does not advance into a river. */
    private static final int CORNERS_TO_ENTER_RIVERS = 3;

    public SeaBlock(WorldFluidKind kind) {
        super(kind, properties(kind));
    }

    @Override
    int delay() {
        return 20;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        if (block == Blocks.DIRT && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)) {
            level.setBlock(pos.below(), Blocks.COARSE_DIRT.defaultBlockState(), UPDATE_CLIENTS);
        }
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
    }

    @Override
    boolean settle(ServerLevel level, BlockPos pos) {
        boolean isCoast = OldWaters.isSeaOrBeach(level.getBiome(pos));
        boolean isAlone = true;
        int supply = 0;
        List<BlockPos> others = new ArrayList<>(4);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = pos.relative(side);
            BlockState state = level.getBlockState(beside);
            if (state.is(this)) {
                isAlone = false;
                if (isCoast || isSource(state)) supply++;
            } else if (state.is(Blocks.WATER)) {
                others.add(beside);
                if (isCoast || isSource(state)) supply++;
            } else if (state.getBlock() instanceof WaterlikeBlock water && (isCoast || water.kind() == WorldFluidKind.RIVER)) {
                others.add(beside);
                supply++;
            }
        }

        BlockState below = level.getBlockState(pos.below());
        if (below.is(this)) {
            isAlone = false;
            if (isSource(below)) supply++;
        } else if (isAnyWater(below)) {
            isAlone = false;
            put(level, pos.below());
            supply++;
        }
        BlockState above = level.getBlockState(pos.above());
        if (isAlone && !above.is(this)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS);
            return false;
        }
        if (!isSource(level.getBlockState(pos)) && (supply >= 2 || isSourceOfThis(above))) put(level, pos);

        if (OldWaters.isRiverOrLake(level.getBiome(pos)) && fullCorners(level, pos) < CORNERS_TO_ENTER_RIVERS) return true;
        for (BlockPos other : others) {
            put(level, other);
            wakeAround(level, other);
        }
        return true;
    }
}
