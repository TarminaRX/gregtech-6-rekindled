package gregtech.mixin;

import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** The same as {@link BlockColorsAccessor} for items. */
@Mixin(ItemColors.class)
public interface ItemColorsAccessor {
    @Accessor("itemColors")
    Map<Item, ItemColor> gregtech$all();
}
