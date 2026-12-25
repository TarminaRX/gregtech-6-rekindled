package gregtech.projectile;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * Whoever hits a creature with an arrow or bullet in the hand uses it up. The hit itself goes on as usual, with the enchantments of the
 * stack, so it only shrinks afterwards.
 */
final class Stabbing {
    private Stabbing() {}

    static void useUp(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        MinecraftServer server = player.getServer();
        if (server == null || player.level().isClientSide || !(event.getTarget() instanceof LivingEntity) || ProjectileForm.formOf(held).isEmpty()) return;
        if (!player.hasInfiniteMaterials()) server.tell(new TickTask(server.getTickCount(), () -> held.shrink(1)));
    }
}
