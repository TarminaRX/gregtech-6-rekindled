package gregtech.cover;

import gregtech.fluid.FluidContainers;
import gregtech.registry.GTCovers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** Lets one fluid pass. A container with some of it tells which. */
public final class FluidFilterCover extends FilterCover<Fluid> {
    public FluidFilterCover() {
        super("filterfluid", GTCovers.FILTERED_FLUID);
    }

    @Override
    @Nullable Fluid in(ItemStack held) {
        FluidStack content = FluidContainers.contentsOf(held);
        return content.isEmpty() ? null : content.getFluid();
    }

    @Override
    Component nameOf(Fluid fluid) {
        return fluid.getFluidType().getDescription();
    }

    @Override
    protected boolean blocksFluidIn(CoverSide side, FluidStack fluid) {
        return blocks(side, fluid.getFluid());
    }

    @Override
    protected boolean blocksFluidOut(CoverSide side, FluidStack fluid) {
        return blocks(side, fluid.getFluid());
    }
}
