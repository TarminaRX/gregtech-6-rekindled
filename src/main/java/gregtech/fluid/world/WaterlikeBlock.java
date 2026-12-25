package gregtech.fluid.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrogspawnBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** Water of the sea, of rivers and of swamps. It flows like that of vanilla, but each kind has its own way of spreading. */
public abstract class WaterlikeBlock extends WorldFluidBlock {
    static final int FULL = 8;
    /** It only moves where the whole surroundings are loaded, and otherwise tries again later. */
    private static final int LOADED_RANGE = 33;
    private static final int RETRY_DELAY = 600;
    private static final int FIRST_DELAY = 10;
    private static final int RANDOM_DELAY = 90;

    WaterlikeBlock(WorldFluidKind kind, Properties properties) {
        super(kind, properties);
    }

    /** The original calls both the same: its own kinds, and that of vanilla. */
    public static boolean isAnyWater(BlockState state) {
        return state.is(Blocks.WATER) || state.getBlock() instanceof WaterlikeBlock;
    }

    @Override
    public FluidStack contents(BlockState state) {
        return isSource(state) ? new FluidStack(contained(), FluidType.BUCKET_VOLUME) : FluidStack.EMPTY;
    }

    /** What a bucket of it is. */
    Fluid contained() {
        return kind().source();
    }

    @Override
    public boolean isEndless() {
        return true;
    }

    @Override
    BlockState withAmount(int eighths) {
        return defaultBlockState().setValue(LEVEL, FULL - Math.clamp(eighths, 1, FULL));
    }

    static boolean isSource(BlockState state) {
        return state.getValue(LEVEL) == 0;
    }

    boolean isSourceOfThis(BlockState state) {
        return state.is(this) && isSource(state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        level.scheduleTick(pos, this, FIRST_DELAY + level.random.nextInt(RANDOM_DELAY));
    }

    @Override
    @SuppressWarnings("deprecation") // Loading them is exactly what this avoids.
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.hasChunksAt(pos.getX() - LOADED_RANGE, pos.getZ() - LOADED_RANGE, pos.getX() + LOADED_RANGE, pos.getZ() + LOADED_RANGE)) {
            level.scheduleTick(pos, this, RETRY_DELAY);
            return;
        }
        if (pos.getY() > level.getMinBuildHeight()) {
            if (level.getBlockState(pos.below()).is(this)) level.scheduleTick(pos.below(), this, delay());
            if (!settle(level, pos)) return;
        }
        BlockState settled = level.getBlockState(pos);
        if (settled.is(this)) flow(level, pos, settled);
    }

    /** Spreads in the way of this kind of water. Returns false if nothing is left that could flow. */
    abstract boolean settle(ServerLevel level, BlockPos pos);

    /** Replaces water without telling the neighbours, who find out in time. */
    final void put(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, defaultBlockState(), UPDATE_CLIENTS);
    }

    /** Lets the water around a place that was just filled look around again. */
    final void wakeAround(ServerLevel level, BlockPos center) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos pos = center.offset(x, 0, z);
                if (level.isLoaded(pos) && level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, delay());
            }
        }
    }

    /** How many of the four diagonal neighbours are full. Keeps a kind from flooding straight up a river. */
    final int fullCorners(ServerLevel level, BlockPos pos) {
        int count = 0;
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) if (isSourceOfThis(level.getBlockState(pos.offset(x, 0, z)))) count++;
        }
        return count;
    }

    private void flow(ServerLevel level, BlockPos pos, BlockState state) {
        int amount = FULL - state.getValue(LEVEL);
        if (amount < FULL) {
            int expected = isFedFromAbove(level, pos) ? FULL - 1 : highestAround(level, pos) - 1;
            if (expected <= 0) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
                return;
            }
            if (expected != amount) {
                amount = expected;
                level.setBlock(pos, withAmount(expected), UPDATE_ALL);
                level.scheduleTick(pos, this, delay());
            }
        }
        BlockPos below = pos.below();
        if (canDisplace(level.getBlockState(below))) {
            if (displace(level, below)) level.setBlock(below, withAmount(FULL - 1), UPDATE_ALL);
            return;
        }
        int next = level.getBlockState(pos.above()).getBlock() instanceof WaterlikeBlock ? FULL - 1 : amount - 1;
        if (next <= 0) return;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && displace(level, beside)) level.setBlock(beside, withAmount(next), UPDATE_ALL);
        }
    }

    private static boolean isFedFromAbove(ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        if (level.getBlockState(above).getBlock() instanceof WaterlikeBlock) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(above.relative(side)).getBlock() instanceof WaterlikeBlock) return true;
        }
        return false;
    }

    private static int highestAround(ServerLevel level, BlockPos pos) {
        int highest = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState state = level.getBlockState(pos.relative(side));
            if (isAnyWater(state)) highest = Math.max(highest, FULL - state.getValue(LEVEL));
        }
        return highest;
    }

    /** Lily pads ask for the water of vanilla by name. */
    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction side, BlockState plant) {
        boolean floats = plant.getBlock() instanceof WaterlilyBlock || plant.getBlock() instanceof FrogspawnBlock;
        return floats && side == Direction.UP && isSource(state) && level.getFluidState(pos.above()).isEmpty() ? TriState.TRUE : TriState.DEFAULT;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {}
}
