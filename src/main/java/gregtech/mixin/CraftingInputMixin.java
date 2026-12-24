package gregtech.mixin;

import gregtech.recipe.pieces.GridPosition;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Remembers where the ingredients were before the grid is cut down to them. Everything in the game goes through this. */
@Mixin(CraftingInput.class)
abstract class CraftingInputMixin implements GridPosition {
    @Unique
    private int gregtech$slotsBefore;

    @Inject(method = "ofPositioned", at = @At("RETURN"))
    private static void gregtech$rememberPosition(int width, int height, List<ItemStack> items,
                                                  CallbackInfoReturnable<CraftingInput.Positioned> callback) {
        CraftingInput.Positioned cut = callback.getReturnValue();
        // The empty one is shared by everybody.
        if (!cut.input().isEmpty()) ((GridPosition) cut.input()).gregtech$setSlotsBefore(cut.top() * width + cut.left());
    }

    @Override
    public int gregtech$slotsBefore() {
        return gregtech$slotsBefore;
    }

    @Override
    public void gregtech$setSlotsBefore(int slots) {
        gregtech$slotsBefore = slots;
    }
}
