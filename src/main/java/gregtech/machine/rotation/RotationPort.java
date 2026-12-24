package gregtech.machine.rotation;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that knows where an axle can be attached to it, whether it drives the axle or is driven by it.
 *
 * <p>Machines that only take rotation do not need this. Axles find out by asking their
 * {@link gregtech.energy.EnergyReceiver}.
 */
public interface RotationPort {
    boolean hasShaft(BlockState state, Direction side);
}
