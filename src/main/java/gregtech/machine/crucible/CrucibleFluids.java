package gregtech.machine.crucible;

import gregtech.fluid.FluidContainers;
import gregtech.fluid.MaterialFluids;
import gregtech.machine.melting.MaterialMix;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.GTFluids;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** Fills buckets, bottles and other containers from a crucible, or empties them into it. */
record CrucibleFluids(CrucibleBlockEntity crucible, Player player) {
    /** Liquids that are not hot can be taken out at any temperature. */
    private static final long HOT = 320;
    /** What is poured in is always properly molten, and never boils. */
    private static final long ABOVE_MELTING_POINT = 25;

    void useContainer(InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) return;
        FluidStack fluid = FluidContainers.contentsOf(held);
        if (fluid.isEmpty()) fill(held, hand);
        else empty(held, fluid, hand);
    }

    /** Only what swims on top gets into the container. */
    private void fill(ItemStack held, InteractionHand hand) {
        MaterialMix contents = crucible.process().contents();
        Material top = contents.lightest();
        if (top == null || !crucible.process().isMolten(top)) return;
        FluidStack fluid = MaterialFluids.stack(top, MatterState.LIQUID, contents.amountOf(top), Rounding.DOWN);
        if (fluid.isEmpty()) return;
        long temperature = fluid.getFluidType().getTemperature(fluid);
        if (temperature >= HOT && crucible.process().temperature() < temperature) return;
        FluidContainers.fill(held, fluid).ifPresent(filled -> {
            contents.remove(top, MaterialFluids.materialIn(top, MatterState.LIQUID, filled.amount(), Rounding.UP));
            crucible.setChanged();
            FluidContainers.replaceHeld(player, hand, filled.container());
        });
    }

    private void empty(ItemStack held, FluidStack fluid, InteractionHand hand) {
        if (GTFluids.isGas(fluid) || GTFluids.is(fluid.getFluid(), "ACID")) return;
        MaterialAmount added = MaterialFluids.contentsOf(fluid.getFluid(), fluid.getAmount()).orElse(null);
        if (added == null) return;
        Material material = MaterialCatalog.get().material(added.material());
        long temperature = Math.min(material.boilingPoint() - 1,
                Math.max(material.meltingPoint() + ABOVE_MELTING_POINT, fluid.getFluidType().getTemperature(fluid)));
        FluidContainers.drain(held, fluid.getAmount()).ifPresent(rest -> {
            if (!crucible.process().add(List.of(added), temperature)) return;
            crucible.setChanged();
            FluidContainers.replaceHeld(player, hand, rest);
        });
    }
}
