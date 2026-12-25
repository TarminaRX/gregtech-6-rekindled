package gregtech.tool.gun;

import gregtech.projectile.ProjectileForm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;

/** The bullets loaded into a gun. The original keeps them in the tag "gt.ammo". */
public final class Magazine {
    private static final int ROW = 9;
    private static final int MAIN_SLOTS = 36;

    private Magazine() {}

    /** A copy of what is loaded, or an empty stack. */
    public static ItemStack loaded(ItemStack gun) {
        ChargedProjectiles ammo = gun.get(Guns.AMMO);
        return ammo == null || ammo.isEmpty() ? ItemStack.EMPTY : ammo.getItems().getFirst();
    }

    public static void load(ItemStack gun, ItemStack ammo) {
        if (ammo.isEmpty()) {
            gun.remove(Guns.AMMO);
        } else {
            gun.set(Guns.AMMO, ChargedProjectiles.of(ammo.copy()));
        }
    }

    /**
     * Fills an empty gun with as many bullets as fit. They come from the main hand, or else from the three slots straight below the gun in
     * the inventory, from the nearest down, if the lowest of them holds some. Otherwise from the last slot that does, counted backwards.
     *
     * @param onlyHeld whether to look in the main hand only
     * @return whether it loaded anything
     */
    public static boolean reload(ItemStack gun, GunType type, Player player, boolean onlyHeld) {
        if (!loaded(gun).isEmpty()) return false;
        Inventory inventory = player.getInventory();
        if (fits(inventory.getSelected(), type)) return takeFrom(gun, type, player, inventory.selected);
        if (onlyHeld) return false;
        for (int slot = 0; slot < MAIN_SLOTS; slot++) {
            if (inventory.items.get(slot) != gun) continue;
            if (slot < 3 * ROW && fits(inventory.items.get(slot + 3 * ROW), type)) {
                if (slot < 2 * ROW && fits(inventory.items.get(slot + 2 * ROW), type)) {
                    if (slot < ROW && fits(inventory.items.get(slot + ROW), type)) return takeFrom(gun, type, player, slot + ROW);
                    return takeFrom(gun, type, player, slot + 2 * ROW);
                }
                return takeFrom(gun, type, player, slot + 3 * ROW);
            }
            break;
        }
        for (int slot = MAIN_SLOTS - 1; slot >= 0; slot--) {
            if (fits(inventory.items.get(slot), type)) return takeFrom(gun, type, player, slot);
        }
        return false;
    }

    private static boolean fits(ItemStack stack, GunType type) {
        return ProjectileForm.isProjectile(stack, type.ammo());
    }

    private static boolean takeFrom(ItemStack gun, GunType type, Player player, int slot) {
        ItemStack bullets = player.getInventory().items.get(slot);
        int taken = Math.min(type.magazine(), bullets.getCount());
        GunItem.click(player);
        load(gun, bullets.copyWithCount(taken));
        player.getInventory().removeItem(slot, taken);
        return true;
    }
}
