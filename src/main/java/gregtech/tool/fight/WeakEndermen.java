package gregtech.tool.fight;

import gregtech.GregTech;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.EnderMan;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/** Weak endermen cannot teleport away. That is what makes Disjunction worth having. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class WeakEndermen {
    private WeakEndermen() {}

    @SubscribeEvent
    static void stayPut(EntityTeleportEvent.EnderEntity event) {
        if (event.getEntityLiving() instanceof EnderMan enderman && enderman.hasEffect(MobEffects.WEAKNESS)) event.setCanceled(true);
    }
}
