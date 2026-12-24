package gregtech.energy;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that knows where a wire can be attached to it, whether it gives electricity or takes it. The answer does not
 * depend on whether it is switched on.
 *
 * <p>Machines that only take electricity do not need this. Wires find out by asking their {@link EnergyReceiver}.
 */
public interface ElectricPort {
    boolean hasTerminal(BlockState state, Direction side);
}
