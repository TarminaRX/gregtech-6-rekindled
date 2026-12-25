package gregtech.mixin;

import gregtech.tool.fight.DeathMessages;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tools have death messages of their own. Melee hits have no damage source of the weapon's choice, and no event changes the message. */
@Mixin(DamageSource.class)
abstract class DeathMessageMixin {
    @Inject(method = "getLocalizedDeathMessage", at = @At("HEAD"), cancellable = true)
    private void gregtech$toolMessage(LivingEntity victim, CallbackInfoReturnable<Component> result) {
        Component message = DeathMessages.of((DamageSource) (Object) this, victim);
        if (message != null) result.setReturnValue(message);
    }
}
