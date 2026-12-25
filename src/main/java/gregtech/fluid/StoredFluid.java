package gregtech.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.function.Supplier;

/**
 * A fluid of the original. Most only exist in tanks and pipes and cannot be poured into the world, so there is no flowing
 * version. The few that can are {@link gregtech.fluid.world.WorldFluid}s.
 */
public class StoredFluid extends FlowingFluid {
    private final FluidDefinition definition;
    private final Supplier<? extends FluidType> type;

    public StoredFluid(FluidDefinition definition, Supplier<? extends FluidType> type) {
        this.definition = definition;
        this.type = type;
    }

    public FluidDefinition definition() {
        return definition;
    }

    @Override
    public FluidType getFluidType() {
        return type.get();
    }

    @Override
    public Item getBucket() {
        return Items.AIR;
    }

    // Everything below is about fluids in the world.

    @Override
    public Fluid getFlowing() {
        return this;
    }

    @Override
    public Fluid getSource() {
        return this;
    }

    /** Those that lie in the world flow by the rules of their blocks. */
    @Override
    public void tick(Level level, BlockPos pos, FluidState state) {}

    @Override
    @SuppressWarnings("deprecation") // Vanilla asks nothing else.
    protected boolean canConvertToSource(Level level) {
        return false;
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {}

    @Override
    protected int getSlopeFindDistance(LevelReader level) {
        return 0;
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return 1;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
        return true;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return 0;
    }

    @Override
    protected float getExplosionResistance() {
        return 0;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    public boolean isSource(FluidState state) {
        return true;
    }

    @Override
    public int getAmount(FluidState state) {
        return FluidState.AMOUNT_FULL;
    }
}
