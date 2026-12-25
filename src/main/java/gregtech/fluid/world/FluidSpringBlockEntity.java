package gregtech.fluid.world;

import gregtech.registry.GTWorldFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sleeps under its lake until somebody empties the block above it, and gives more from time to time from then on. */
public final class FluidSpringBlockEntity extends BlockEntity {
    private static final String INTERVAL = "interval";
    private static final String ACTIVE = "active";
    private static final int DEFAULT_INTERVAL = 600;
    private static final int CHECK_INTERVAL = 20;

    /** How many ticks it takes on average. */
    private int interval = DEFAULT_INTERVAL;
    private boolean isActive;

    public FluidSpringBlockEntity(BlockPos pos, BlockState state) {
        super(GTWorldFluids.SPRING_ENTITY.get(), pos, state);
    }

    public int interval() {
        return interval;
    }

    public void setInterval(int interval) {
        this.interval = Math.max(1, interval);
        setChanged();
    }

    public boolean isActive() {
        return isActive;
    }

    void tick(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        if (isActive) {
            if (level.random.nextInt(interval) == 0) give((ServerLevel) level, above);
        } else if (level.getGameTime() % CHECK_INTERVAL == 1 && !(level.getBlockState(above).getBlock() instanceof LiquidBlock)) {
            isActive = true;
            setChanged();
            give((ServerLevel) level, above);
        }
    }

    /** Gives a block of fluid, if there is room. */
    public void give(ServerLevel level, BlockPos above) {
        BlockState present = level.getBlockState(above);
        Block fluid = fluidBlock();
        if (fluid instanceof FiniteFluidBlock finite) {
            if (present.is(fluid)) {
                level.setBlockAndUpdate(above, finite.withAmount(FiniteFluidBlock.eighthsIn(present) + FiniteFluidBlock.FULL));
            } else if (present.isAir() || present.getBlock() instanceof LiquidBlock) {
                level.setBlockAndUpdate(above, finite.withAmount(FiniteFluidBlock.FULL));
            } else {
                return;
            }
            // Before its planned tick, so that it goes up at once.
            level.getBlockState(above).tick(level, above, level.random);
        } else if (present.is(fluid) && present.getFluidState().isSource()) {
            giveBeside(level, above, fluid);
        } else if (present.isAir() || present.getBlock() instanceof LiquidBlock) {
            level.setBlockAndUpdate(above, fluid.defaultBlockState());
        }
    }

    private static void giveBeside(ServerLevel level, BlockPos center, Block fluid) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = center.relative(side);
            BlockState state = level.getBlockState(beside);
            if (state.isAir() || state.is(fluid) && !state.getFluidState().isSource()) {
                level.setBlockAndUpdate(beside, fluid.defaultBlockState());
                return;
            }
        }
    }

    private Block fluidBlock() {
        String fluid = ((FluidSpringBlock) getBlockState().getBlock()).fluidName();
        return WorldFluidKind.find(fluid).<Block>map(WorldFluidKind::block).orElse(Blocks.LAVA);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(INTERVAL, interval);
        tag.putBoolean(ACTIVE, isActive);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(INTERVAL)) interval = Math.max(1, tag.getInt(INTERVAL));
        isActive = tag.getBoolean(ACTIVE);
    }
}
