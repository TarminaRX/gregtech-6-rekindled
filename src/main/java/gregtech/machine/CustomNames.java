package gregtech.machine;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Names given to machines in an anvil. As in the original, a machine keeps the name of its item, shows it on its screen,
 * and gives it back when it is picked up.
 *
 * <p>The game already keeps every component of an item that a block entity does not know, so the name is there.
 */
public final class CustomNames {
    private CustomNames() {}

    /** The name it was given, or the usual one. */
    public static Component of(BlockEntity block, Component usual) {
        Component name = block.components().get(DataComponents.CUSTOM_NAME);
        return name == null ? usual : name;
    }

    /** Puts the name back on the item that the block drops as itself. */
    public static void keep(ObjectArrayList<ItemStack> drops, @Nullable BlockEntity block) {
        Component name = block == null ? null : block.components().get(DataComponents.CUSTOM_NAME);
        if (name == null) return;
        Item own = block.getBlockState().getBlock().asItem();
        for (ItemStack drop : drops) {
            if (drop.is(own) && !drop.has(DataComponents.CUSTOM_NAME)) {
                drop.set(DataComponents.CUSTOM_NAME, name);
                return;
            }
        }
    }
}
