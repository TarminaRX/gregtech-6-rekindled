package gregtech.recipe;

import gregtech.registry.GTFluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** The kinds of water that nearly every recipe with water accepts. */
final class Waters {
    static final List<String> NAMES = List.of("water", "spectral_dew", "ic2distilledwater", "potion.mineralwater");

    private Waters() {}

    static boolean contain(FluidStack fluid) {
        for (String name : NAMES) if (fluid.is(GTFluids.get(name))) return true;
        return false;
    }
}
