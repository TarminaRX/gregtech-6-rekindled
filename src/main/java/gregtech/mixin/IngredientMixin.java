package gregtech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gregtech.tool.MaterialToolItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Recipes ask for items, but an electric tool without power is no tool. */
@Mixin(Ingredient.class)
abstract class IngredientMixin {
    @ModifyReturnValue(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private boolean gregtech$refuseEmptyTools(boolean fits, @Nullable ItemStack stack) {
        return fits && !(stack != null && stack.getItem() instanceof MaterialToolItem tool && !tool.isUsable(stack));
    }
}
