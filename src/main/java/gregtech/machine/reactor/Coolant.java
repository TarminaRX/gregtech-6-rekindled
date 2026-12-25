package gregtech.machine.reactor;

import org.jetbrains.annotations.Nullable;

/** What can cool a reactor. Fluids have the names of the original, see {@link gregtech.registry.GTFluids#get}. */
public enum Coolant {
    // In the order of the original's tooltip.
    DISTILLED_WATER("ic2distilledwater", "steam", 80, 160, 1, true),
    SEMIHEAVY_WATER("semiheavywater", "hotsemiheavywater", 40, 1, 1, true),
    HEAVY_WATER("heavywater", "hotheavywater", 50, 1, 1, true),
    TRITIATED_WATER("tritiatedwater", "hottritiatedwater", 60, 1, 1, true),
    TIN("molten.tin", "hotmoltentin", 40, 1, 3, false),
    SODIUM("molten.sodium", "hotmoltensodium", 30, 1, 6, false),
    INDUSTRIAL_COOLANT("ic2coolant", "ic2hotcoolant", 20, 1, 1, false),
    LITHIUM_CHLORIDE("molten.lithiumchloride", "hotmoltenlicl", 15, 1, 1, false),
    THORIUM_SALT("thoriumsalt", "molten.lithiumchloride", 2_560_000, 1, 1, false),
    CARBON_DIOXIDE("carbondioxide", "hotcarbondioxide", 20, 1, 1, false),
    HELIUM("helium", "hothelium", 30, 1, 1, false);

    private final String fluid;
    private final String hotFluid;
    private final int heatPerLitre;
    private final int expansion;
    private final int heatDivider;
    private final boolean moderates;

    Coolant(String fluid, String hotFluid, int heatPerLitre, int expansion, int heatDivider, boolean moderates) {
        this.fluid = fluid;
        this.hotFluid = hotFluid;
        this.heatPerLitre = heatPerLitre;
        this.expansion = expansion;
        this.heatDivider = heatDivider;
        this.moderates = moderates;
    }

    /** Null if a fluid is none. */
    public static @Nullable Coolant of(String fluid) {
        for (Coolant coolant : values()) if (coolant.fluid.equals(fluid)) return coolant;
        return null;
    }

    public String fluid() {
        return fluid;
    }

    /** What it turns into. */
    public String hotFluid() {
        return hotFluid;
    }

    /** How much heat a litre takes away. */
    public int heatPerLitre() {
        return heatPerLitre;
    }

    /** How much of the hot fluid a litre becomes. */
    public int expansion() {
        return expansion;
    }

    /** Neutrons give only this part of their heat. */
    public int heatDivider() {
        return heatDivider;
    }

    /** Whether it slows neutrons down, so that all fuel in it is moderated. */
    public boolean moderates() {
        return moderates;
    }
}
