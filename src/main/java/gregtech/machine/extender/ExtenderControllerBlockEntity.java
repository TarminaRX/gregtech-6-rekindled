package gregtech.machine.extender;

import gregtech.cover.Adjustable;
import gregtech.cover.MachineStatus;
import gregtech.cover.Switchable;
import gregtech.registry.GTExtenders;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A universal extender or bridge. Covers on it control the machine at its front.
 *
 * <p>As in the original, a bridge has no front, so covers on one do nothing.
 */
public final class ExtenderControllerBlockEntity extends ExtenderBlockEntity implements Switchable, MachineStatus, Adjustable {
    public ExtenderControllerBlockEntity(BlockPos pos, BlockState state) {
        super(GTExtenders.CONTROLLER_ENTITY.get(), pos, state);
    }

    private @Nullable BlockEntity machine() {
        return blockBehind(null);
    }

    @Override
    public boolean isSwitchedOn() {
        return machine() instanceof Switchable machine && machine.isSwitchedOn();
    }

    @Override
    public void switchOn(boolean on) {
        if (machine() instanceof Switchable machine) machine.switchOn(on);
    }

    @Override
    public boolean couldWork() {
        return machine() instanceof MachineStatus machine && machine.couldWork();
    }

    @Override
    public boolean isWorking() {
        return machine() instanceof MachineStatus machine && machine.isWorking();
    }

    @Override
    public boolean hasSucceeded() {
        return machine() instanceof MachineStatus machine && machine.hasSucceeded();
    }

    @Override
    public void adjust(int setting) {
        if (machine() instanceof Adjustable machine) machine.adjust(setting);
    }
}
