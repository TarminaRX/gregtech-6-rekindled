package gregtech.machine;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;

/** What lights a machine: flint and steel, fire charges and lighters of other mods. */
public final class Lighters {
    private static final int FLINT_AND_STEEL_CHANCE = 30;

    private Lighters() {}

    public static boolean isLighter(ItemStack held) {
        return held.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT);
    }

    /** Flint and steel only works sometimes in GregTech, but always wears. Decided on the server alone, so the client never guesses. */
    public static boolean failsToSpark(ItemStack held, Level level, Player player, InteractionHand hand) {
        if (!held.is(Items.FLINT_AND_STEEL) || level.isClientSide || player.hasInfiniteMaterials()
                || level.random.nextInt(100) < FLINT_AND_STEEL_CHANCE) return false;
        held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        return true;
    }
}
