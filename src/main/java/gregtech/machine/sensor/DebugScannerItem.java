package gregtech.machine.sensor;

import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Tells everything about blocks and creatures. It takes and gives any energy, as much as anybody wants. Only for creative mode. */
public final class DebugScannerItem extends Item implements EnergyItem {
    private static final long STORED = 4_000_000_000_000_000_000L;

    public DebugScannerItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack scanner, UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide || player == null) return InteractionResult.PASS;
        BlockReport.of(context.getLevel(), context.getClickedPos(), context.getClickedFace(), Integer.MAX_VALUE).lines()
                .forEach(line -> player.displayClientMessage(line, false));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack scanner, Player player, LivingEntity target, InteractionHand hand) {
        tellClassOf(target, player);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** It does not hurt anybody. */
    @Override
    public boolean onLeftClickEntity(ItemStack scanner, Player player, Entity target) {
        tellClassOf(target, player);
        return true;
    }

    private static void tellClassOf(Entity target, Player player) {
        if (!player.level().isClientSide) player.displayClientMessage(Component.literal(target.getClass().getName()), false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.gregtech.scanner.tooltip").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean holds(EnergyType type) {
        return true;
    }

    @Override
    public boolean fits(ItemStack stack, EnergyType type, long size) {
        return true;
    }

    @Override
    public long stored(ItemStack stack) {
        return STORED;
    }

    @Override
    public long capacity() {
        return 2 * STORED;
    }

    @Override
    public long insert(ItemStack stack, EnergyType type, long size, long packets, boolean simulate) {
        return packets;
    }

    @Override
    public long extract(ItemStack stack, EnergyType type, long size, long packets, boolean simulate) {
        return packets;
    }
}
