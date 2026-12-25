package gregtech.mixin;

import gregtech.book.BookText;
import gregtech.registry.GTBooks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lecterns hold the books of the original as well. They turn as many pages as the screen shows, and their comparators
 * count them. Without this, a lectern would close its screen at once, because it only knows the books of Minecraft.
 */
@Mixin(LecternBlockEntity.class)
abstract class LecternPagesMixin {
    @Shadow
    private ItemStack book;

    @Inject(method = "getPageCount", at = @At("HEAD"), cancellable = true)
    private static void gregtech$countPagesOfTheOriginal(ItemStack stack, CallbackInfoReturnable<Integer> result) {
        BookText.shownPageCount(stack).ifPresent(result::setReturnValue);
    }

    @Inject(method = "hasBook", at = @At("HEAD"), cancellable = true)
    private void gregtech$holdBookOfTheOriginal(CallbackInfoReturnable<Boolean> result) {
        if (GTBooks.isBook(book)) result.setReturnValue(true);
    }
}
