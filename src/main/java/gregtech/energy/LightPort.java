package gregtech.energy;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A block that may give light, so that laser wires know where to attach. It does not matter whether it is switched on. */
public interface LightPort {
    /** Whether light comes out of this side. */
    boolean shines(BlockState state, Direction side);
}
