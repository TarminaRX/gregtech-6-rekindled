package gregtech.logistics;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * A block entity that prefers certain items, such as a filter or a mass storage with something in it.
 *
 * <p>A generic logistics cover next to one gives it the priority {@link LogisticsStorage.Priority#SEMI_FILTERED} by itself, and
 * leaves fluids alone. What it prefers is never dumped.
 */
public interface SemiFiltered {
    /**
     * @param side the side the network uses, or null if it does not matter
     * @return what it prefers, or null if that is nothing in particular
     */
    @Nullable Predicate<ItemStack> logisticsFilter(@Nullable Direction side);
}
