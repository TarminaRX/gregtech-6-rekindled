package gregtech.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gregtech.paint.Painting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Picking a painted block gives a painted item. No event tells about it. */
@Mixin(Minecraft.class)
abstract class PickBlockMixin {
    @Shadow
    public @Nullable HitResult hitResult;
    @Shadow
    public @Nullable ClientLevel level;

    @ModifyExpressionValue(method = "pickBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getCloneItemStack(Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack gregtech$keepPaint(ItemStack stack) {
        return level != null && hitResult instanceof BlockHitResult hit ? Painting.copyPaint(level, hit.getBlockPos(), stack) : stack;
    }
}
