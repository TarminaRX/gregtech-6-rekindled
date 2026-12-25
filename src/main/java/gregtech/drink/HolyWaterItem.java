package gregtech.drink;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Heals zombie villagers like a golden apple does, but in a tenth of the time. */
public final class HolyWaterItem extends BottleItem {
    private static final int RANDOM_TICKS = 1000;
    private static final int SHORTEST_CURE = 500;

    public HolyWaterItem(int stackSize) {
        super(stackSize, true, false);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof ZombieVillager villager) || !villager.hasEffect(MobEffects.WEAKNESS)) return InteractionResult.PASS;
        stack.consume(1, player);
        if (!villager.level().isClientSide) {
            // Only loading one from its data starts this with a time of choice. The original does the same.
            CompoundTag data = new CompoundTag();
            villager.addAdditionalSaveData(data);
            data.putInt("ConversionTime", villager.getRandom().nextInt(RANDOM_TICKS) + SHORTEST_CURE);
            data.putUUID("ConversionPlayer", player.getUUID());
            villager.readAdditionalSaveData(data);
        }
        return InteractionResult.sidedSuccess(villager.level().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.gregtech.drink.cures_zombies").withStyle(ChatFormatting.GRAY));
    }
}
