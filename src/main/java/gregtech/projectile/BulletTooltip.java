package gregtech.projectile;

import gregtech.item.MaterialItem;
import gregtech.material.Material;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Bullets say how hard they hit, right below their name, as in the original. */
final class BulletTooltip {
    private static final float WEIGHT_PER_HEART = 50;

    private BulletTooltip() {}

    static void add(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        ProjectileForm.formOf(stack).filter(ProjectileForm::isBullet).ifPresent(form -> {
            Component line = Component.translatable("tooltip.gregtech.bullet_damage", damage(form, ((MaterialItem) stack.getItem()).material()))
                    .withStyle(ChatFormatting.WHITE);
            event.getToolTip().add(Math.min(1, event.getToolTip().size()), line);
        });
    }

    /** In hearts. The original rounds down the weight and adds half a heart, which hitting does not. */
    static String damage(ProjectileForm form, Material material) {
        int halfHearts = (int) (material.weightOf(form.form().amount()) / WEIGHT_PER_HEART * 2.0F) + 1;
        return Float.toString(halfHearts / 2.0F);
    }
}
