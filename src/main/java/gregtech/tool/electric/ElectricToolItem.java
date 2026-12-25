package gregtech.tool.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyType;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectricTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A tool that spends power where others wear. It still wears, but only now and then.
 *
 * <p>Without power it is only a piece of metal. A tool without {@link ToolPower}, as shown in the creative tab, works like
 * any other tool without materials.
 */
public final class ElectricToolItem extends MaterialToolItem implements EnergyItem {
    static final TagKey<Block> INFESTED = TagKey.create(Registries.BLOCK, GregTech.id("infested"));

    private static final int LEAST_USES_PER_WEAR = 10;
    private static final int USES_PER_WEAR_AND_QUALITY = 20;
    private static final int POWER_COLOR = 0x33BBFF;
    private static final int BAR_WIDTH = 13;
    /** Per volt, for an alkaline battery. */
    private static final long USUAL_CAPACITY = 4000;

    private final ElectricToolType type;

    public ElectricToolItem(ElectricToolType type) {
        super(type.properties());
        this.type = type;
    }

    public ElectricToolType type() {
        return type;
    }

    /** A new tool with some power in it. */
    public ItemStack create(ToolMaterials materials, long capacity, long stored) {
        ItemStack tool = create(materials);
        tool.set(GTElectricTools.POWER, new ToolPower(capacity, type.voltage()));
        store(tool, stored);
        return tool;
    }

    private static void store(ItemStack tool, long energy) {
        if (energy > 0) tool.set(GTDataComponents.STORED_ENERGY, energy);
        else tool.remove(GTDataComponents.STORED_ENERGY);
    }

    @Override
    public ToolProperties usedAs() {
        return type.usedAs();
    }

    @Override
    public boolean isUsable(ItemStack tool) {
        return !tool.has(GTElectricTools.POWER) || stored(tool) > 0;
    }

    /** The last bit of power is enough for anything. The original is that generous as well. */
    @Override
    protected long pay(ItemStack tool, long amount) {
        if (!tool.has(GTElectricTools.POWER)) return amount;
        long stored = stored(tool);
        if (stored <= 0) return 0;
        store(tool, stored - amount);
        int quality = miningLevel(tool) - properties().baseQuality();
        int usesPerWear = Math.max(LEAST_USES_PER_WEAR, quality * USES_PER_WEAR_AND_QUALITY);
        return ThreadLocalRandom.current().nextInt(usesPerWear) == 0 ? amount : 0;
    }

    @Override
    protected long reserve(ItemStack tool) {
        ToolPower power = tool.get(GTElectricTools.POWER);
        return power == null ? super.reserve(tool) : Math.min(stored(tool), power.capacity());
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        return type.conversion().convert(event, tool, properties(), drops);
    }

    @Override
    public float getDestroySpeed(ItemStack tool, BlockState state) {
        boolean isInstant = state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == 0;
        return isInstant || isUsable(tool) ? super.getDestroySpeed(tool, state) : 0;
    }

    /** Nobody gets hurt by an empty one. */
    @Override
    public boolean onLeftClickEntity(ItemStack tool, Player player, Entity target) {
        return !isUsable(tool);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide || player == null || !isUsable(tool)) return InteractionResult.PASS;
        InteractionResult result = type.usedAs() == ToolTypes.WRENCH && WrenchItem.isForTurning(context)
                ? WrenchItem.turn(this, tool, context) : super.onItemUseFirst(tool, context);
        if (result != InteractionResult.PASS || type.otherMode().isEmpty() || !player.isShiftKeyDown() || !letsSwitch(context)) return result;
        player.setItemInHand(context.getHand(), tool.transmuteCopy(GTElectricTools.get(type.otherMode().get()), tool.getCount()));
        return InteractionResult.SUCCESS;
    }

    /** Sneaking may mean something to the machines of other mods. */
    private static boolean letsSwitch(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return level.getBlockEntity(pos) == null
                || BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getNamespace().equals(GregTech.MOD_ID);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide || context.getPlayer() == null || !isUsable(context.getItemInHand())) return InteractionResult.PASS;
        for (ElectricToolType.Placing placing : type.placings()) if (placing.place(context)) return InteractionResult.SUCCESS;
        return InteractionResult.PASS;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack tool) {
        return isUsable(tool) && super.hasCraftingRemainingItem(tool);
    }

    @Override
    public Component getName(ItemStack tool) {
        Component name = super.getName(tool);
        return isUsable(tool) ? name : Component.translatable("item.gregtech.electric_tool.empty", name);
    }

    @Override
    public void appendHoverText(ItemStack tool, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
        if (isUsable(tool)) appendDescription(lines);
        else lines.add(Component.translatable("item.gregtech.electric_tool.empty.tooltip").withStyle(ChatFormatting.GRAY));
        ToolPower power = tool.get(GTElectricTools.POWER);
        if (power != null) {
            lines.add(Component.translatable("tooltip.gregtech.electric.battery", String.format("%,d", reserve(tool)),
                    String.format("%,d", power.capacity()), EnergyType.ELECTRICITY.unit(), power.voltage()).withStyle(ChatFormatting.WHITE));
        }
        if (materials != null) appendMaterialText(tool, materials, lines);
        if (type.path().startsWith("jack_hammer") && isUsable(tool)) lines.add(Component.translatable("item.gregtech.electric_tool.switch"));
    }

    /** The bar shows the power, which runs out long before the tool breaks. */
    @Override
    public boolean isBarVisible(ItemStack tool) {
        ToolPower power = tool.get(GTElectricTools.POWER);
        return power == null ? super.isBarVisible(tool) : stored(tool) < power.capacity();
    }

    @Override
    public int getBarWidth(ItemStack tool) {
        ToolPower power = tool.get(GTElectricTools.POWER);
        return power == null ? super.getBarWidth(tool) : (int) Math.ceil(BAR_WIDTH * (double) reserve(tool) / power.capacity());
    }

    @Override
    public int getBarColor(ItemStack tool) {
        return tool.has(GTElectricTools.POWER) ? POWER_COLOR : super.getBarColor(tool);
    }

    @Override
    public boolean holds(EnergyType energy) {
        return energy == EnergyType.ELECTRICITY;
    }

    @Override
    public boolean fits(ItemStack stack, EnergyType energy, long size) {
        ToolPower power = stack.get(GTElectricTools.POWER);
        return power != null && holds(energy) && stack.getCount() == 1 && power.fits(Math.abs(size));
    }

    @Override
    public long stored(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.STORED_ENERGY, 0L);
    }

    /** That of one with an alkaline battery. Every tool has its own, see {@link #capacity(ItemStack)}. */
    @Override
    public long capacity() {
        return USUAL_CAPACITY * type.voltage();
    }

    public long capacity(ItemStack stack) {
        ToolPower power = stack.get(GTElectricTools.POWER);
        return power == null ? 0 : power.capacity();
    }

    @Override
    public long insert(ItemStack stack, EnergyType energy, long size, long packets, boolean simulate) {
        if (!fits(stack, energy, size)) return 0;
        long used = stack.get(GTElectricTools.POWER).accepted(stored(stack), Math.abs(size), packets);
        if (!simulate && used > 0) store(stack, stored(stack) + used * Math.abs(size));
        return used;
    }

    /** What is in a tool stays in it. */
    @Override
    public long extract(ItemStack stack, EnergyType energy, long size, long packets, boolean simulate) {
        return 0;
    }
}
