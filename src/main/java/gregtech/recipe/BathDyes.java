package gregtech.recipe;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.registry.GTFluids;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A fluid that dyes things.
 *
 * @param name   of the fluid in the original
 * @param amount how much of it stands for one piece of dye
 */
record BathDyes(DyeColor color, String name, int amount) {
    private static final int ONE_DYE = 144;
    private static final int JUICE = 250;

    static final List<BathDyes> ALL = createAll();

    private static List<BathDyes> createAll() {
        List<BathDyes> dyes = new ArrayList<>(List.of(
                new BathDyes(DyeColor.BLACK, "squidink", ONE_DYE), new BathDyes(DyeColor.BLUE, "indigo", ONE_DYE),
                new BathDyes(DyeColor.BLUE, "blueberryjuice", JUICE), new BathDyes(DyeColor.RED, "binnie.juicecranberry", JUICE)));
        for (DyeColor color : DyeColor.values()) {
            for (String kind : List.of("watermixed", "flower", "chemical")) {
                dyes.add(new BathDyes(color, "dye." + kind + "." + color.getName().replace("_", ""), ONE_DYE));
            }
        }
        return List.copyOf(dyes);
    }

    static Optional<BathDyes> of(FluidStack fluid) {
        return ALL.stream().filter(dye -> fluid.is(GTFluids.get(dye.name))).findFirst();
    }

    /** A part of the amount for one piece of dye, rounded up. */
    FluidStack part(int numerator, int denominator) {
        return new FluidStack(GTFluids.get(name), Math.toIntExact(MaterialUnits.convert(amount, denominator, numerator, Rounding.UP)));
    }
}
