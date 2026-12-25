package gregtech.tool.fight;

import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolIds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;

/**
 * Every tool of the original has a death message of its own for whoever it kills in melee, with the killer in green and the
 * victim in red. Their texts come from the export, see {@code gregtech.resource.FightAssets}.
 */
public final class DeathMessages {
    private static final String PREFIX = "death.attack.gregtech.tool.";

    private DeathMessages() {}

    public static String key(int originalId) {
        return PREFIX + originalId;
    }

    /** @return the message, or null where the game's own applies */
    public static @Nullable Component of(DamageSource source, LivingEntity victim) {
        if (!source.isDirect() || !(source.getEntity() instanceof LivingEntity killer)) return null;
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK) && !source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)) return null;
        ItemStack weapon = source.getWeaponItem() != null ? source.getWeaponItem() : killer.getMainHandItem();
        if (!(weapon.getItem() instanceof MaterialToolItem)) return null;
        OptionalInt id = ToolIds.of(weapon.getItem());
        if (id.isEmpty()) return null;
        return Component.translatable(key(id.getAsInt()), victim.getDisplayName().copy().withStyle(ChatFormatting.RED),
                killer.getDisplayName().copy().withStyle(ChatFormatting.GREEN)).withStyle(ChatFormatting.WHITE);
    }
}
