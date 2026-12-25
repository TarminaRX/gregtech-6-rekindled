package gregtech.food;

import gregtech.item.MaterialItem;
import gregtech.material.MaterialCatalog;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * An ingot that one can eat. Machines treat it like any other ingot.
 *
 * <p>Ingots get their properties from {@link MaterialItem}, so this one says that it is food without the component for it.
 */
public final class FoodBarItem extends MaterialItem {
    private final Portion portion;

    public FoodBarItem(FoodType type) {
        this(new Portion(type), type.barOf().orElseThrow());
    }

    private FoodBarItem(Portion portion, String material) {
        super(MaterialCatalog.get().form("ingot"), MaterialCatalog.get().material(material));
        this.portion = portion;
    }

    @Override
    public FoodProperties getFoodProperties(ItemStack stack, @Nullable LivingEntity eater) {
        return portion.foodProperties();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.canEat(portion.foodProperties().canAlwaysEat())) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity eater) {
        return portion.foodProperties().eatDurationTicks();
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        return portion.finish(stack, eater);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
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
