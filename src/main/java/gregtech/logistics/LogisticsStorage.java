package gregtech.logistics;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * A block entity that a logistics network uses as storage without any cover, such as a logistics mass storage.
 *
 * <p>The network moves things through the block's ordinary item and fluid capabilities. This only tells what belongs here.
 */
public interface LogisticsStorage {
    /** Storage further down in this list is filled first. */
    enum Priority { DISABLED, GENERIC, SEMI_FILTERED, FILTERED }

    /** Whether a logistics wire connects to this side, and the network reaches the block through it. */
    boolean connectsToLogistics(Direction side);

    default Priority itemPriority() {
        return Priority.DISABLED;
    }

    default Priority fluidPriority() {
        return Priority.DISABLED;
    }

    /** The only item it takes if its priority is {@link Priority#FILTERED}, otherwise empty. */
    default ItemStack itemFilter() {
        return ItemStack.EMPTY;
    }

    /** The only fluid it takes if its priority is {@link Priority#FILTERED}, otherwise {@link Fluids#EMPTY}. */
    default Fluid fluidFilter() {
        return Fluids.EMPTY;
    }
}
