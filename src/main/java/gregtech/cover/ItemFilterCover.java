package gregtech.cover;

import gregtech.registry.GTCovers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Lets one kind of item pass. */
public final class ItemFilterCover extends FilterCover<Item> {
    public ItemFilterCover() {
        super("filteritem", GTCovers.FILTERED_ITEM);
    }

    @Override
    @Nullable Item in(ItemStack held) {
        return held.isEmpty() ? null : held.getItem();
    }

    @Override
    Component nameOf(Item item) {
        return item.getDescription();
    }

    @Override
    protected boolean blocksItemIn(CoverSide side, ItemStack stack) {
        return blocks(side, stack.getItem());
    }

    @Override
    protected boolean blocksItemOut(CoverSide side, ItemStack stack) {
        return blocks(side, stack.getItem());
    }
}
