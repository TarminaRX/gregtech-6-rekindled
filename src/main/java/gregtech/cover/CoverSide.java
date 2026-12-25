package gregtech.cover;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** One cover on one side of a block. */
public final class CoverSide {
    private final Covers covers;
    private final Direction side;
    private final Cover cover;
    /** The item, which also has the settings that stay when it is taken off. */
    private final ItemStack stack;
    /** The settings that go away with the block. Those of the design are drawn. */
    private int design;
    private int value;
    /** Set while the block itself is asked for a capability, so that this cover keeps out of it. */
    boolean stepsAside;

    CoverSide(Covers covers, Direction side, Cover cover, ItemStack stack, int design, int value) {
        this.covers = covers;
        this.side = side;
        this.cover = cover;
        this.stack = stack;
        this.design = design;
        this.value = value;
    }

    public Covers covers() {
        return covers;
    }

    public Direction side() {
        return side;
    }

    public Cover cover() {
        return cover;
    }

    public ItemStack stack() {
        return stack;
    }

    public int design() {
        return design;
    }

    public int value() {
        return value;
    }

    void setDesign(int design) {
        if (this.design == design) return;
        this.design = design;
        covers.save();
        covers.sync();
    }

    void setValue(int value) {
        if (this.value == value) return;
        this.value = value;
        covers.save();
    }

    boolean isStopped() {
        return covers.isStopped();
    }

    BlockEntity host() {
        return covers.host();
    }

    Level level() {
        return host().getLevel();
    }

    BlockPos pos() {
        return host().getBlockPos();
    }

    BlockPos front() {
        return pos().relative(side);
    }

    void play(SoundEvent sound) {
        level().playSound(null, pos(), sound, SoundSource.BLOCKS, 1, 1);
    }

    /** Has to be called when the signal here changes. A strong one also reaches what is behind the block in front. */
    void updateNeighbours() {
        level().updateNeighborsAt(pos(), host().getBlockState().getBlock());
        level().updateNeighborsAt(front(), host().getBlockState().getBlock());
    }

    /** What comes in on this side. */
    int signalInFront() {
        return level().getSignal(front(), side);
    }

    @Nullable IFluidHandler tank() {
        return onHost(Capabilities.FluidHandler.BLOCK, side);
    }

    @Nullable IFluidHandler tankInFront() {
        return inFront(Capabilities.FluidHandler.BLOCK, side.getOpposite());
    }

    @Nullable IItemHandler items() {
        return onHost(Capabilities.ItemHandler.BLOCK, side);
    }

    @Nullable IItemHandler itemsInFront() {
        return inFront(Capabilities.ItemHandler.BLOCK, side.getOpposite());
    }

    <T> @Nullable T onHost(BlockCapability<T, @Nullable Direction> capability, @Nullable Direction side) {
        return level().getCapability(capability, pos(), host().getBlockState(), host(), side);
    }

    <T> @Nullable T inFront(BlockCapability<T, @Nullable Direction> capability, @Nullable Direction side) {
        return level().getCapability(capability, front(), side);
    }

    /** Fills the block through this side, or if it takes nothing here, from nowhere. */
    int fillHost(FluidStack fluid, FluidAction action) {
        int filled = fill(tank(), fluid, action);
        return filled > 0 ? filled : fill(onHost(Capabilities.FluidHandler.BLOCK, null), fluid, action);
    }

    /** The same, but only if there is room for everything. */
    boolean fillHostWithAll(FluidStack fluid) {
        IFluidHandler tank = tank();
        if (fill(tank, fluid, FluidAction.SIMULATE) != fluid.getAmount()) tank = onHost(Capabilities.FluidHandler.BLOCK, null);
        return fill(tank, fluid, FluidAction.SIMULATE) == fluid.getAmount() && fill(tank, fluid, FluidAction.EXECUTE) > 0;
    }

    private static int fill(@Nullable IFluidHandler tank, FluidStack fluid, FluidAction action) {
        return tank == null ? 0 : tank.fill(fluid.copy(), action);
    }
}
