package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.rotation.ConverterProcess;
import gregtech.machine.rotation.RecentActivity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What large turbines and dynamos have in common: energy leaves through the part in the middle of the wall opposite of the
 * main block, and they can be switched off.
 */
public abstract class LargeConverterBlockEntity extends MultiblockMainBlockEntity implements ConverterProcess.Surroundings {
    /** From the main block to the part that energy comes out of. */
    private static final int LENGTH = 3;

    private final EnergyType output;
    private final Reach<EnergyReceiver> consumers = new Reach<>(this, GTCapabilities.ENERGY_RECEIVER);
    private final RecentActivity activity = new RecentActivity();

    protected LargeConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, EnergyType output) {
        super(type, pos, state);
        this.output = output;
    }

    protected final Direction facing() {
        return getBlockState().getValue(LargeConverterBlock.FACING);
    }

    /** One tick of the process. Only called while the machine is complete. */
    protected abstract void convert();

    protected abstract boolean isActive();

    /** Whether there is anything inside that has to be saved. */
    protected abstract boolean hasContents();

    /** In the original only covers can switch these off. A machine that is off uses up what it has and takes nothing more. */
    public abstract boolean isStopped();

    public abstract void setStopped(boolean stopped);

    @Override
    protected final void work(long ticksSinceLoading) {
        if (hasContents()) setChanged();
        boolean formed = formation().isFormed();
        if (formed) convert();
        activity.remember(isActive());
        BlockState state = lookOf(getBlockState().setValue(LargeConverterBlock.ACTIVE, activity.isSometimesActive() && !isStopped()), formed);
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    protected BlockState lookOf(BlockState state, boolean formed) {
        return state;
    }

    @Override
    public final long emit(long size, long packets) {
        EnergyReceiver consumer = consumers.at(worldPosition.relative(facing(), -LENGTH - 1), facing());
        return consumer == null ? 0 : consumer.insert(output, size, packets, false);
    }

    @Override
    public final void overcharge() {
        level.playSound(null, worldPosition, OverchargeSounds.of(EnergyType.ROTATION), SoundSource.BLOCKS, 1, 1);
    }

    @Override
    public final boolean givesEnergy(EnergyType type, BlockPos part, Direction side) {
        return type == output && side == facing().getOpposite() && part.equals(worldPosition.relative(facing(), -LENGTH));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        consumers.forget();
    }
}
