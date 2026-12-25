package gregtech.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gregtech.fluid.world.WorldFluidType;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets creatures swim, drown and be put out in all kinds of water, and fall through oil and gas. The game only does the former for one
 * single type of fluid, and lets one swim in any other.
 */
@Mixin(Entity.class)
abstract class EntityFluidMixin {
    @ModifyExpressionValue(method = {"updateFluidHeightAndDoFluidPushing()V", "updateFluidOnEyes"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private FluidType gregtech$feel(FluidType type) {
        return type instanceof WorldFluidType found ? found.feltAs() : type;
    }
}
