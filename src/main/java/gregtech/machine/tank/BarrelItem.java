package gregtech.machine.tank;

import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.List;

/** A barrel in the inventory. It keeps its contents and can be filled there as well. */
public final class BarrelItem extends BlockItem {
    private final BarrelBlock block;

    public BarrelItem(BarrelBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    static BarrelContents contentsOf(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.BARREL_CONTENTS, BarrelContents.EMPTY);
    }

    public static IFluidHandlerItem fluidAccess(ItemStack stack) {
        return new BarrelItemTank(stack, ((BarrelItem) stack.getItem()).block);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return contentsOf(stack).hasFluid() ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        BarrelContents contents = contentsOf(stack);
        lines.add(LargeTank.describe(contents.fluid().copy(), contents.amount(), block.capacity()).copy().withStyle(ChatFormatting.AQUA));
        if (contents.hasFluid() && contents.sealed()) lines.add(line("sealed", ChatFormatting.AQUA, contents.sealedTicks()));
        lines.add(line("funnel_and_tap", ChatFormatting.GOLD));
        lines.add(line("no_power_conductors", ChatFormatting.GOLD));
        if (block.holdsOnlySimpleFluids()) lines.add(line("only_simple", ChatFormatting.GOLD));
        addLimits(lines, block.limits());
        lines.add(line("melts_down", ChatFormatting.DARK_RED, block.meltingPoint()));
        lines.add(line("monkey_wrench", ChatFormatting.DARK_GRAY));
        lines.add(line("soft_hammer", ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
    }

    static void addLimits(List<Component> lines, FluidLimits limits) {
        if (limits.gasProof()) lines.add(line("gas_proof", ChatFormatting.GOLD));
        if (limits.acidProof()) lines.add(line("acid_proof", ChatFormatting.GOLD));
        if (limits.plasmaProof()) lines.add(line("plasma_proof", ChatFormatting.GOLD));
        if (limits.magicProof()) lines.add(line("magic_proof", ChatFormatting.GOLD));
    }

    static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.tank." + key, values).withStyle(color);
    }
}
