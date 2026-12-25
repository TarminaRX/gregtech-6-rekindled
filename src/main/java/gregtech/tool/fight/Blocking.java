package gregtech.tool.fight;

import gregtech.GregTech;
import gregtech.tool.MaterialToolItem;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * A player who blocks with a tool takes a little more than half the damage, before armour, as with a sword in 1.7.10. It is
 * no shield: nothing is turned away completely.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class Blocking {
    private Blocking() {}

    @SubscribeEvent
    static void halve(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !isBlocking(player) || event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) return;
        if (event.getAmount() > 0) event.setAmount((1 + event.getAmount()) / 2);
    }

    public static boolean isBlocking(Player player) {
        ItemStack used = player.getUseItem();
        return player.isUsingItem() && used.getItem() instanceof MaterialToolItem tool && tool.canBlock();
    }
}
