package gregtech.item;

import gregtech.fluid.FluidDefinition;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTFluids;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/**
 * Stands in for a fluid wherever only items can be shown, such as in lists of recipes.
 *
 * <p>It is a picture and not a container: nothing can be drained from it.
 */
public final class FluidDisplayItem extends Item {
    private static final int ZERO_CELSIUS_IN_KELVIN = 273;

    public FluidDisplayItem() {
        super(new Properties());
    }

    public static ItemStack of(FluidStack fluid) {
        if (fluid.isEmpty()) return ItemStack.EMPTY;
        ItemStack stack = GTFluids.FLUID_DISPLAY.toStack();
        stack.set(GTDataComponents.DISPLAYED_FLUID, SimpleFluidContent.copyOf(fluid));
        return stack;
    }

    /** The displayed fluid, or an empty stack if there is none. */
    public static FluidStack fluidIn(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.DISPLAYED_FLUID, SimpleFluidContent.EMPTY).copy();
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack fluid = fluidIn(stack);
        return fluid.isEmpty() ? super.getName(stack) : fluid.getHoverName();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FluidStack fluid = fluidIn(stack);
        if (fluid.isEmpty()) return;
        FluidType type = fluid.getFluidType();
        int temperature = type.getTemperature(fluid);

        tooltip.add(line("amount", String.format("%,d", fluid.getAmount())).withStyle(ChatFormatting.BLUE));
        tooltip.add(line("temperature", temperature, temperature - ZERO_CELSIUS_IN_KELVIN).withStyle(ChatFormatting.RED));
        boolean isGas = GTFluids.definitionOf(fluid.getFluid()).map(FluidDefinition::gaseous).orElseGet(type::isLighterThanAir);
        Component state = isGas
                ? line("state.gas").withStyle(ChatFormatting.AQUA)
                : line("state.liquid").withStyle(ChatFormatting.BLUE);
        tooltip.add(line("state", state).withStyle(ChatFormatting.GREEN));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.fluid." + key, values);
    }
}
