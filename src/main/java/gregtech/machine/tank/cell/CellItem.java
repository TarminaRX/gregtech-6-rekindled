package gregtech.machine.tank.cell;

import gregtech.item.MaterialBlockItem;
import gregtech.machine.tank.LargeTank;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

import java.util.List;

/** A capsule cell. Unlike all other containers of the original, full ones stack like empty ones, but only a single one can be filled. */
public final class CellItem extends MaterialBlockItem {
    public static final String FORM = "capcellcon";
    private static final List<String> DANGERS = List.of("gas", "acid", "plasma", "magic");

    private final CellBlock block;

    public CellItem(CellBlock block) {
        super(block, MaterialCatalog.get().form(FORM), block.material(), block.definition().stackSize());
        this.block = block;
    }

    public CellBlock cell() {
        return block;
    }

    public static FluidStack fluidIn(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.STORED_FLUID, SimpleFluidContent.EMPTY).copy();
    }

    public static IFluidHandlerItem fluidAccess(ItemStack stack) {
        CellBlock block = ((CellItem) stack.getItem()).block;
        return new FluidHandlerItemStack(GTDataComponents.STORED_FLUID, stack, block.capacity()) {
            @Override
            public boolean canFillFluidType(FluidStack fluid) {
                return block.allows(fluid);
            }

            /** So that it stacks with new ones. */
            @Override
            protected void setContainerToEmpty() {
                container.remove(componentType);
            }
        };
    }

    /** Only those who sneak put it down. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getPlayer() != null && !context.getPlayer().isSecondaryUseActive()) return InteractionResult.PASS;
        return super.place(context);
    }

    /** It is small enough to stand where somebody else does. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FluidStack fluid = fluidIn(stack);
        lines.add(LargeTank.describe(fluid, fluid.getAmount(), block.capacity()).copy().withStyle(ChatFormatting.AQUA));
        lines.add(line("heat_proof", block.maximumTemperature()));
        lines.add(line("liquid_proof"));
        for (String danger : DANGERS) if (block.isProofAgainst(danger)) lines.add(line(danger + "_proof"));
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.tank." + key, values).withStyle(ChatFormatting.GOLD);
    }
}
