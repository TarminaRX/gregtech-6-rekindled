package gregtech.machine.handwork;

import gregtech.recipe.BathRecipes;
import gregtech.recipe.MixerRecipes;
import gregtech.recipe.RecipeMap;
import gregtech.registry.GTFluids;
import net.neoforged.neoforge.fluids.FluidStack;

/** The bowls and pots of the original. Each of them exists with a table as well, which changes nothing but its height. */
public enum VesselKind {
    BOWL("MultiTileEntityMixingBowl", "mixing_bowl", "mixing_bowl") {
        @Override
        public RecipeMap recipes() {
            return MixerRecipes.MIXER;
        }

        @Override
        boolean accepts(FluidStack fluid, long meltingPoint) {
            return endures(fluid, meltingPoint) && HandTanks.isHeavierThanAir(fluid);
        }

        @Override
        boolean endures(FluidStack fluid, long meltingPoint) {
            return isCool(fluid, meltingPoint) && !HandTanks.isLighterThanAir(fluid) && HandTanks.isIn(fluid, "SIMPLE");
        }
    },
    POT("MultiTileEntityBathingPot", "bathing_pot", "bathing_pot") {
        @Override
        boolean accepts(FluidStack fluid, long meltingPoint) {
            return isCool(fluid, meltingPoint) && HandTanks.isHeavierThanAir(fluid);
        }
    },
    /** Wood is no good for anything dangerous. */
    WOODEN_POT("MultiTileEntityBathingPotWood", "bathing_pot", "bathing_pot_wood") {
        @Override
        public String originalClass(boolean isTable) {
            return isTable ? "MultiTileEntityBathingPotTableWood" : super.originalClass(false);
        }

        @Override
        boolean accepts(FluidStack fluid, long meltingPoint) {
            return HandTanks.temperatureOf(fluid) <= meltingPoint && HandTanks.isHeavierThanAir(fluid) && HandTanks.isIn(fluid, "SIMPLE")
                    && !GTFluids.isGas(fluid) && !HandTanks.isIn(fluid, "ACID") && !HandTanks.isIn(fluid, "MAGIC");
        }
    };

    /** A fluid must stay that far below the temperature that melts the vessel. */
    private static final int SAFE_DISTANCE = 100;

    private final String originalClass;
    private final String usage;
    private final String textures;

    VesselKind(String originalClass, String usage, String textures) {
        this.originalClass = originalClass;
        this.usage = usage;
        this.textures = textures;
    }

    public String originalClass(boolean isTable) {
        return isTable ? originalClass + "Table" : originalClass;
    }

    /** The end of the key of the tooltip that explains it. */
    String usage() {
        return usage;
    }

    /** The folder with its pictures. */
    public String textures() {
        return textures;
    }

    public RecipeMap recipes() {
        return BathRecipes.BATH;
    }

    /** Whether a fluid may be poured in. */
    abstract boolean accepts(FluidStack fluid, long meltingPoint);

    /** Whether more of a result may be added to what is there. */
    boolean endures(FluidStack fluid, long meltingPoint) {
        return isCool(fluid, meltingPoint) && !HandTanks.isLighterThanAir(fluid) && !GTFluids.isGas(fluid);
    }

    private static boolean isCool(FluidStack fluid, long meltingPoint) {
        return HandTanks.temperatureOf(fluid) < meltingPoint - SAFE_DISTANCE;
    }
}
