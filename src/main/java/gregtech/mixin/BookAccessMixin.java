package gregtech.mixin;

import gregtech.book.BookText;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Books of the original carry the name of their text, which the book screen and lecterns look up here. */
@Mixin(BookViewScreen.BookAccess.class)
abstract class BookAccessMixin {
    @Inject(method = "fromItem", at = @At("HEAD"), cancellable = true)
    private static void gregtech$readTextOfTheOriginal(ItemStack stack, CallbackInfoReturnable<BookViewScreen.BookAccess> result) {
        BookText.shownPages(stack).ifPresent(pages -> result.setReturnValue(new BookViewScreen.BookAccess(pages)));
    }
}
