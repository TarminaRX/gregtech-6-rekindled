package gregtech.food;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;

/** Food, cans, pills and what animals leave behind. */
public final class FoodItem extends Item {
    private final Portion portion;

    public FoodItem(FoodType type) {
        this(new Portion(type));
    }

    private FoodItem(Portion portion) {
        super(portion.properties());
        this.portion = portion;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return !portion.container().isEmpty();
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return portion.container();
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        return portion.finish(stack, eater);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return portion.isDrink() ? UseAnim.DRINK : super.getUseAnimation(stack);
    }

    @Override
    public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
        return portion.burnTime();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        portion.describe(stack, lines);
    }
}
