package gregtech.projectile;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;

/**
 * Bows shoot arrows of materials before any others, from wherever they are in the inventory. Infinity does not spare them. The
 * original's {@code onArrowNockEvent} and {@code onArrowLooseEvent}.
 */
final class BowShooting {
    private static final float TICKS_FOR_FULL_DRAW = 20;
    private static final float WEAKEST = 0.1F;
    /** What vanilla multiplies the draw of a bow with to get the speed of an arrow. */
    static final float SPEED_PER_DRAW = 3;
    private static final float INACCURACY = 1;

    private BowShooting() {}

    /** Lets a bow be drawn with nothing but arrows of materials, and makes it draw those. */
    static void preferMaterialArrows(LivingGetProjectileEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(event.getProjectileWeaponItemStack().getItem() instanceof BowItem)) return;
        ItemStack arrow = firstArrow(player.getInventory());
        if (!arrow.isEmpty()) event.setProjectileItemStack(arrow);
    }

    static void shoot(ArrowLooseEvent event) {
        Player player = event.getEntity();
        ItemStack bow = event.getBow();
        if (!(bow.getItem() instanceof BowItem)) return;
        ItemStack arrow = firstArrow(player.getInventory());
        if (arrow.isEmpty()) return;
        float draw = power(event.getCharge());
        if (draw < WEAKEST) return;
        Level level = event.getLevel();
        if (!level.isClientSide) {
            ProjectileForm form = ProjectileForm.formOf(arrow).orElseThrow();
            MaterialArrow entity = new MaterialArrow(level, player, arrow, bow);
            entity.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, draw * SPEED_PER_DRAW * form.speed(), INACCURACY);
            if (draw >= 1) entity.setCritArrow(true);
            entity.pickup = MaterialArrow.Pickup.ALLOWED;
            bow.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            level.addFreshEntity(entity);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1,
                    1 / (level.getRandom().nextFloat() * 0.4F + 1.2F) + draw * 0.5F);
            player.awardStat(Stats.ITEM_USED.get(bow.getItem()));
        }
        if (!player.hasInfiniteMaterials()) arrow.shrink(1);
        event.setCanceled(true);
    }

    /** How far the bow was drawn, from 0 to 1. */
    static float power(int charge) {
        float draw = charge / TICKS_FOR_FULL_DRAW;
        draw = (draw * draw + draw * 2) / 3;
        return Math.min(draw, 1);
    }

    /** In the order of the slots, like the original. */
    static ItemStack firstArrow(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (ProjectileForm.isProjectile(stack, ProjectileKind.ARROW)) return stack;
        }
        return ItemStack.EMPTY;
    }
}
