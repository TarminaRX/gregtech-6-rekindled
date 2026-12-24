package gregtech.tool;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** How much potion effects such as mining fatigue change the effort of working by hand. */
public final class EffectStrength {
    private EffectStrength() {}

    /** 1 without the effect, 2 for its first level and so on. */
    public static int of(LivingEntity worker, Holder<MobEffect> effect) {
        MobEffectInstance active = worker.getEffect(effect);
        return active == null ? 1 : active.getAmplifier() + 2;
    }
}
