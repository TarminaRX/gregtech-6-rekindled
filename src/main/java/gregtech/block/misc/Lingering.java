package gregtech.block.misc;

import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;

/** Coins and certificates do not vanish. */
@EventBusSubscriber(modid = "gregtech")
final class Lingering {
    private Lingering() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onExpire(ItemExpireEvent event) {
        ItemEntity entity = event.getEntity();
        if (entity.level().isClientSide || entity.isRemoved()) return;
        if (entity.getItem().getItem() instanceof CertificateItem) event.addExtraLife(CertificateItem.LIFESPAN);
        if (entity.getItem().getItem() instanceof CoinItem && CoinItem.gather(entity)) event.addExtraLife(CoinItem.LIFESPAN);
    }
}
