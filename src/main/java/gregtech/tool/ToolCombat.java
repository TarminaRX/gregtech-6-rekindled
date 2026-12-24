package gregtech.tool;

import gregtech.tool.ToolProperties.Effect;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Lets some tools hurt through armour. */
public final class ToolCombat {
    private ToolCombat() {}

    public static void ignoreArmor(LivingIncomingDamageEvent event) {
        ItemStack weapon = event.getSource().getWeaponItem();
        if (weapon != null && event.getSource().isDirect() && weapon.getItem() instanceof MaterialToolItem tool
                && tool.properties().has(Effect.IGNORES_ARMOR)) {
            event.addReductionModifier(Reduction.ARMOR, (container, reduction) -> 0);
        }
    }
}
