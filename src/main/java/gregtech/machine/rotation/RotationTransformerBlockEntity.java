package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The inside of a {@link RotationTransformerBlock}. */
public final class RotationTransformerBlockEntity extends RotationConverterBlockEntity {
    public RotationTransformerBlockEntity(BlockPos pos, BlockState state) {
        super(GTRotation.TRANSFORMER_ENTITY.get(), pos, state);
    }

    private Direction inputSide() {
        return process().isReversed() ? facing().getOpposite() : facing();
    }

    @Override
    protected boolean isInput(Direction side) {
        return side == inputSide();
    }

    @Override
    protected boolean isOutput(Direction side) {
        return side == inputSide().getOpposite();
    }

    @Override
    protected EnergyType output() {
        return EnergyType.ROTATION;
    }

    /** Unlike the others, it only looks active if it never stops. */
    @Override
    protected boolean looksActive(RecentActivity activity) {
        return activity.isAlwaysActive();
    }

    @Override
    protected BlockState currentLook() {
        return super.currentLook().setValue(RotationTransformerBlock.COUNTERCLOCKWISE, process().isNegative());
    }

    @Override
    public long emit(long size, long packets) {
        return neighbours().insert(inputSide().getOpposite(), EnergyType.ROTATION, process().isNegative() ? -size : size, packets);
    }

    void reverse() {
        process().reverse();
        setChanged();
        // Axles have to use the other side now.
        level.invalidateCapabilities(worldPosition);
    }
}
