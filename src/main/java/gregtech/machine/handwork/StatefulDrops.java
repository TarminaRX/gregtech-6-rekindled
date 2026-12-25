package gregtech.machine.handwork;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Lets a part of a block's state survive in the item, which vanilla puts back into the block when it is placed. */
public final class StatefulDrops {
    private StatefulDrops() {}

    /** Nothing is written for 0, so that those stack with new ones. */
    static ItemStack remember(ItemStack stack, BlockState state, IntegerProperty property) {
        if (stack.is(state.getBlock().asItem()) && state.getValue(property) != 0) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(property, state));
        }
        return stack;
    }

    public static int read(ItemStack stack, IntegerProperty property) {
        Integer value = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(property);
        return value == null ? 0 : value;
    }
}
