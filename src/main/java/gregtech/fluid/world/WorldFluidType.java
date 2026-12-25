package gregtech.fluid.world;

import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * The type of a fluid that lies in the world.
 *
 * <p>Creatures only swim, drown and put out fires in the one type of water that vanilla has. A type of its own is still
 * needed for the name and the picture in tanks, so creatures are told a different one, see {@code EntityFluidMixin}.
 */
public final class WorldFluidType extends FluidType {
    private final WorldFluidKind kind;

    public WorldFluidType(WorldFluidKind kind, Properties properties) {
        super(properties.canExtinguish(kind.isWater()).canHydrate(kind.isWater()).supportsBoating(kind.isWater())
                .canSwim(kind.isWater()).canDrown(kind.isWater()).canPushEntity(kind.isWater()));
        this.kind = kind;
    }

    /** One falls through oil and gas as if they were air, as in the original. */
    public FluidType feltAs() {
        return kind.isWater() ? NeoForgeMod.WATER_TYPE.value() : NeoForgeMod.EMPTY_TYPE.value();
    }
}
