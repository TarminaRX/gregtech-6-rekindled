package gregtech.tool;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** A block with a front that a wrench can turn. */
public interface Turnable {
    /** Whether it can be turned at the moment. Running machines cannot. */
    default boolean canTurn(BlockState state) {
        return true;
    }

    /** Holds the front, and says which sides it can be on. */
    default DirectionProperty facingProperty() {
        return BlockStateProperties.HORIZONTAL_FACING;
    }
}
