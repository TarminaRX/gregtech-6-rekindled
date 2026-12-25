package gregtech.machine.storage;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A block that has no room for covers, or not on every side. */
public interface CoverLimits {
    /** Whether there is any side for them at all. */
    default boolean takesCovers() {
        return true;
    }

    boolean allowsCover(BlockState state, Direction side);
}
