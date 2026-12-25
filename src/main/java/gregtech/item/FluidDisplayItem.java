package gregtech.item;

import gregtech.fluid.FluidDefinition;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTFluids;
import gregtech.tooltip.FluidTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;
import java.util.Optional;

/**
 * Stands in for a fluid wherever only items can be shown, such as in lists of recipes.
 *
 * <p>It is a picture and not a container: nothing can be drained from it.
 */
public final class FluidDisplayItem extends Item {
    public static final int BUCKET = 1000;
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

    /**
     * In creative mode, fills whatever tank the block has with as much of the fluid as fits, from any side, as the
     * original's {@code onItemUseFirst}.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        FluidStack fluid = fluidIn(context.getItemInHand());
        if (player == null || !player.hasInfiniteMaterials() || fluid.isEmpty()) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        return fill(context.getLevel(), context.getClickedPos(), fluid) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /** @return whether any side took some */
    static boolean fill(Level level, BlockPos pos, FluidStack fluid) {
        for (Direction side : Direction.values()) {
            IFluidHandler tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
            if (tanks != null && tanks.fill(fluid.copyWithAmount(Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE) > 0) return true;
        }
        return false;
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
        Optional<FluidDefinition> definition = GTFluids.definitionOf(fluid.getFluid());
        if (definition.isPresent()) {
            tooltip.addAll(FluidTooltip.lines(fluid.getFluid(), definition.get(), fluid.getAmount(), flag.isAdvanced()));
            return;
        }
        // Fluids of other mods.
        FluidType type = fluid.getFluidType();
        int temperature = type.getTemperature(fluid);

        tooltip.add(line("amount", String.format("%,d", fluid.getAmount())).withStyle(ChatFormatting.BLUE));
        tooltip.add(line("temperature", temperature, temperature - ZERO_CELSIUS_IN_KELVIN).withStyle(ChatFormatting.RED));
        Component state = GTFluids.isGas(fluid)
                ? line("state.gas").withStyle(ChatFormatting.AQUA)
                : line("state.liquid").withStyle(ChatFormatting.BLUE);
        tooltip.add(line("state", state).withStyle(ChatFormatting.GREEN));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.fluid." + key, values);
    }
}
