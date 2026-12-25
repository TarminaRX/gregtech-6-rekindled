package gregtech.mixin;

import gregtech.tool.MaterialToolItem;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shapeless recipes only count items, so {@link IngredientMixin} is not enough for them. */
@Mixin(StackedContents.class)
abstract class StackedContentsMixin {
    @Inject(method = "accountStack(Lnet/minecraft/world/item/ItemStack;I)V", at = @At("HEAD"), cancellable = true)
    private void gregtech$ignoreEmptyTools(ItemStack stack, int count, CallbackInfo callback) {
        if (stack.getItem() instanceof MaterialToolItem tool && !tool.isUsable(stack)) callback.cancel();
    }
}
