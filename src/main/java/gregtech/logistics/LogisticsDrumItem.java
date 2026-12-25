package gregtech.logistics;

import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTLogistics;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.List;

/** A logistics drum in the inventory. It keeps its contents and can be filled there as well. */
public final class LogisticsDrumItem extends BlockItem {
    private final LogisticsDrumBlock drum;

    public LogisticsDrumItem(LogisticsDrumBlock drum) {
        super(drum, new Properties().stacksTo(drum.definition().stackSize()));
        this.drum = drum;
    }

    private static DrumContents contentsOf(ItemStack stack) {
        return stack.getOrDefault(GTLogistics.DRUM_CONTENTS, DrumContents.EMPTY);
    }

    public static IFluidHandlerItem fluidAccess(ItemStack stack) {
        return new Tank(stack, ((LogisticsDrumItem) stack.getItem()).drum);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return contentsOf(stack).hasFluid() ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        DrumContents contents = contentsOf(stack);
        lines.add(LargeTank.describe(contents.kind().copy(), contents.amount(), drum.capacity()).copy().withStyle(ChatFormatting.AQUA));
        for (String text : List.of("funnel_and_tap", "no_power_conductors", "gas_proof", "acid_proof", "plasma_proof", "magic_proof")) {
            lines.add(line(text, ChatFormatting.GOLD));
        }
        lines.add(line("melts_down", ChatFormatting.DARK_RED, drum.meltingPoint()));
        for (String tool : List.of("monkey_wrench", "soft_hammer", "magnifying_glass")) lines.add(line(tool, ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.tank." + key, values).withStyle(color);
    }

    /** Several drums in one stack would all get the fluid that only one of them was given. */
    private static final class Tank extends DrumTank implements IFluidHandlerItem {
        private final ItemStack stack;

        Tank(ItemStack stack, LogisticsDrumBlock drum) {
            super(drum.capacity(), drum::holds);
            this.stack = stack;
        }

        @Override
        public ItemStack getContainer() {
            return stack;
        }

        @Override
        DrumContents contents() {
            return contentsOf(stack);
        }

        @Override
        void setContents(DrumContents contents) {
            stack.set(GTLogistics.DRUM_CONTENTS, contents);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return stack.getCount() == 1 ? super.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(int maximum, FluidAction action) {
            return stack.getCount() == 1 ? super.drain(maximum, action) : FluidStack.EMPTY;
        }
    }
}
