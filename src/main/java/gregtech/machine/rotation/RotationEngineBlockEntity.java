package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The inside of a {@link RotationEngineBlock}. */
public final class RotationEngineBlockEntity extends RotationConverterBlockEntity {
    /** How long it pushes before it pulls. */
    private static final int STROKE_TICKS = 16;

    private long ticks;

    public RotationEngineBlockEntity(BlockPos pos, BlockState state) {
        super(GTRotation.ROTATION_ENGINE_ENTITY.get(), pos, state);
    }

    @Override
    protected boolean isInput(Direction side) {
        return side.getAxis() != facing().getAxis();
    }

    @Override
    protected boolean isOutput(Direction side) {
        return side.getAxis() == facing().getAxis();
    }

    @Override
    protected EnergyType output() {
        return EnergyType.PISTON;
    }

    @Override
    protected boolean looksActive(RecentActivity activity) {
        return activity.isSometimesActive();
    }

    @Override
    void tick() {
        ticks++;
        super.tick();
    }

    @Override
    public long emit(long size, long packets) {
        Direction pushed = ticks / STROKE_TICKS % 2 == 0 ? facing().getOpposite() : facing();
        return neighbours().insert(pushed, EnergyType.PISTON, size, packets)
                + neighbours().insert(pushed.getOpposite(), EnergyType.PISTON, -size, packets);
    }
}
