package gregtech.suit;

import gregtech.machine.HeatDamage;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;

/** Burns players who carry something hot, such as an ingot fresh from the blast furnace. */
@EventBusSubscriber(modid = "gregtech")
public final class HotItems {
    private static final int TICKS_BETWEEN_BURNS = 120;
    /** By form. */
    private static final Map<String, Float> DAMAGE = Map.of("ingotHot", 3F);

    private HotItems() {}

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.tickCount % TICKS_BETWEEN_BURNS == 0) burn(player);
    }

    static void burn(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            float damage = damageOf(player.getInventory().getItem(slot));
            if (damage > 0) HeatDamage.apply(player, damage);
        }
    }

    static float damageOf(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).map(content -> DAMAGE.getOrDefault(content.form().name(), 0F)).orElse(0F);
    }
}
