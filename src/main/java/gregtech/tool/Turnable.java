package gregtech.tool;

import net.minecraft.world.level.block.state.BlockState;

/** A block with a horizontal front that a wrench can turn. */
public interface Turnable {
    /** Whether it can be turned at the moment. Running machines cannot. */
    default boolean canTurn(BlockState state) {
        return true;
    }
}
