package gregtech.machine.sensor;

import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyType;
import gregtech.machine.processing.PacketLimits;
import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Tells everything about a block, for some energy. */
public final class ScannerItem extends Item implements EnergyItem {
    /** How many pictures of its battery there are, from empty to full. */
    public static final int CHARGES = 8;

    /** The higher it is, the more it tells. */
    private static final int LEVEL = 2;
    private static final long VOLTAGE = 512;
    private static final long PACKETS_AT_ONCE = 64;
    private static final int STEPS_BETWEEN = CHARGES - 2;

    private static final long CAPACITY = VOLTAGE * 8_000;
    private static final PacketLimits LIMITS = PacketLimits.around(VOLTAGE);

    public ScannerItem() {
        super(new Properties().stacksTo(1));
    }

    /** Goes before the block's own reaction, which would use up the click. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack scanner, UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide || player == null) return InteractionResult.PASS;
        BlockReport report = BlockReport.of(context.getLevel(), context.getClickedPos(), context.getClickedFace(), LEVEL);
        if (pay(scanner, report.energy(), player)) report.lines().forEach(line -> player.displayClientMessage(line, false));
        return InteractionResult.SUCCESS;
    }

    /** What is not enough is lost all the same. */
    private static boolean pay(ItemStack scanner, long energy, Player player) {
        if (player.hasInfiniteMaterials()) return true;
        long stored = scanner.getOrDefault(GTDataComponents.STORED_ENERGY, 0L);
        store(scanner, Math.max(0, stored - energy));
        return stored >= energy;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.gregtech.scanner.tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.gregtech.electric.battery", String.format("%,d", stored(stack)), String.format("%,d", capacity()),
                EnergyType.ELECTRICITY.unit(), VOLTAGE).withStyle(ChatFormatting.WHITE));
    }

    /** Which picture it has, from 1 to {@link #CHARGES}. Only an empty one looks empty, and only a full one full. */
    public int charge(ItemStack stack) {
        long stored = stored(stack);
        if (stored <= 0) return 1;
        return stored >= CAPACITY ? CHARGES : CHARGES - 1 - (int) Math.min(STEPS_BETWEEN - 1, (CAPACITY - stored) * STEPS_BETWEEN / CAPACITY);
    }

    public ItemStack full() {
        ItemStack stack = new ItemStack(this);
        store(stack, CAPACITY);
        return stack;
    }

    private static void store(ItemStack stack, long energy) {
        if (energy > 0) stack.set(GTDataComponents.STORED_ENERGY, energy);
        else stack.remove(GTDataComponents.STORED_ENERGY);
    }

    // Charging

    @Override
    public boolean holds(EnergyType type) {
        return type == EnergyType.ELECTRICITY;
    }

    @Override
    public boolean fits(ItemStack stack, EnergyType type, long size) {
        return holds(type) && stack.getCount() == 1 && Math.abs(size) >= LIMITS.minimum() && Math.abs(size) <= LIMITS.maximum();
    }

    @Override
    public long stored(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.STORED_ENERGY, 0L);
    }

    @Override
    public long capacity() {
        return CAPACITY;
    }

    @Override
    public long insert(ItemStack stack, EnergyType type, long size, long packets, boolean simulate) {
        long stored = stored(stack);
        if (packets < 1 || stored >= CAPACITY || !fits(stack, type, size)) return 0;
        long used = Math.max(1, Math.min(Math.min(PACKETS_AT_ONCE, packets), (CAPACITY - stored) / Math.abs(size)));
        if (!simulate) store(stack, stored + used * Math.abs(size));
        return used;
    }

    /** What is in there stays there. */
    @Override
    public long extract(ItemStack stack, EnergyType type, long size, long packets, boolean simulate) {
        return 0;
    }
}
