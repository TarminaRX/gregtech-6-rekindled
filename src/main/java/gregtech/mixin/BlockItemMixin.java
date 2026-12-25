package gregtech.mixin;

import gregtech.paint.Painting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells from which item a block was placed. The event for that does not know the item, and only players cause it. */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "updateBlockEntityComponents", at = @At("TAIL"))
    private static void gregtech$keepPaint(Level level, BlockPos pos, ItemStack stack, CallbackInfo callback) {
        Painting.onPlaced(level, pos, stack);
    }
}
