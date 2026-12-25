package gregtech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.List;

/** Something from a tree. It may burn, and may have a line below its name. */
public final class WoodenItem extends Item {
    private final int burnTime;
    private final boolean hasTooltip;
    private final ResourceLocation planks;

    /**
     * @param burnTime   in ticks, or 0 if it is no fuel
     * @param hasTooltip whether there is a text under its name with {@code .tooltip} added
     */
    public WoodenItem(int burnTime, boolean hasTooltip) {
        super(new Properties());
        this.burnTime = burnTime;
        this.hasTooltip = hasTooltip;
        planks = null;
    }

    /** A panel. It is called the same whatever it is made of, so the tooltip has to say that. */
    public WoodenItem(ResourceLocation planks, Properties properties) {
        super(properties);
        this.planks = planks;
        burnTime = 0;
        hasTooltip = false;
    }

    @Override
    public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
        return burnTime;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (planks != null) lines.add(BuiltInRegistries.ITEM.get(planks).getDescription().copy().withStyle(ChatFormatting.AQUA));
        if (hasTooltip) lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}
