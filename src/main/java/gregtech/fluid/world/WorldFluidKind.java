package gregtech.fluid.world;

import gregtech.registry.GTFluids;
import gregtech.registry.GTWorldFluids;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.Optional;

/** The few fluids of the original that can lie in the world. */
public enum WorldFluidKind {
    SEA("seawater", Nature.WATER),
    RIVER("riverwater", Nature.WATER),
    SWAMP("waterdirty", Nature.WATER),
    HOT_SPRING("watergeothermal", Nature.WATER),
    EXTRA_HEAVY_OIL("liquid_extra_heavy_oil", Nature.OIL),
    HEAVY_OIL("liquid_heavy_oil", Nature.OIL),
    MEDIUM_OIL("liquid_medium_oil", Nature.OIL),
    LIGHT_OIL("liquid_light_oil", Nature.OIL),
    NATURAL_GAS("gas_natural_gas", Nature.GAS);

    /** What everyone who stands in it feels. One can swim in water only, and falls through everything else. */
    private enum Nature {WATER, OIL, GAS}

    private final String fluidName;
    private final Nature nature;

    WorldFluidKind(String fluidName, Nature nature) {
        this.fluidName = fluidName;
        this.nature = nature;
    }

    /** The one with a name of the original, if that fluid can lie in the world at all. */
    public static Optional<WorldFluidKind> find(String fluidName) {
        for (WorldFluidKind kind : values()) if (kind.fluidName.equals(fluidName)) return Optional.of(kind);
        return Optional.empty();
    }

    public String fluidName() {
        return fluidName;
    }

    public boolean isWater() {
        return nature == Nature.WATER;
    }

    public boolean isGas() {
        return nature == Nature.GAS;
    }

    public boolean burns() {
        return nature != Nature.WATER;
    }

    /** Whether it replaces the water of vanilla and mixes with it, unlike water that comes out of a spring. */
    public boolean isWaterlike() {
        return this == SEA || this == RIVER || this == SWAMP;
    }

    /** The one that is in tanks as well. */
    public WorldFluid source() {
        return (WorldFluid) GTFluids.get(fluidName);
    }

    public WorldFluid flowing() {
        return GTFluids.flowing(this);
    }

    public LiquidBlock block() {
        return GTWorldFluids.block(this).get();
    }

    /** Whether two fluids are one body, so that no surface is visible between them. */
    boolean joins(Fluid fluid) {
        if (fluid instanceof WorldFluid other) return other.kind() == this || isWaterlike() && other.kind().isWaterlike();
        return isWaterlike() && (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER);
    }
}
