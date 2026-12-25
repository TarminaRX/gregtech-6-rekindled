package gregtech.mixin;

import gregtech.fluid.world.WorldFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes the water of vanilla one body with that of the sea, rivers and swamps. Kelp would have a hole around it otherwise. */
@Mixin(WaterFluid.class)
abstract class WaterFluidMixin {
    @Inject(method = "isSame", at = @At("RETURN"), cancellable = true)
    private void gregtech$joinOtherWaters(Fluid fluid, CallbackInfoReturnable<Boolean> isSame) {
        if (fluid instanceof WorldFluid other && other.kind().isWaterlike()) isSame.setReturnValue(true);
    }
}
