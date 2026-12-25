package gregtech.machine.tank;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Liquid experience that a tap lets run out on the floor turns back into experience, at most 50 points at a time. None
 * of this mod's fluids is experience, but those of other mods are.
 */
final class TapExperience {
    private static final int MOST_AT_ONCE = 50;
    /** Of liquid experience, for one point. */
    private static final int PER_POINT = 20;
    /** Mob essence, of which a point takes two thirds as much. */
    private static final String MOB_ESSENCE = "mobessence";
    private static final int ESSENCE_PER_THREE_POINTS = 200;

    private TapExperience() {}

    static void pour(Level level, BlockPos pos, IFluidHandler tank, FluidStack fluid) {
        int points;
        int used;
        if (fluid.is(Tags.Fluids.EXPERIENCE)) {
            points = Math.min(MOST_AT_ONCE, fluid.getAmount() / PER_POINT);
            used = points * PER_POINT;
        } else if (BuiltInRegistries.FLUID.getKey(fluid.getFluid()).getPath().equals(MOB_ESSENCE)) {
            points = Math.min(MOST_AT_ONCE, fluid.getAmount() * 3 / ESSENCE_PER_THREE_POINTS);
            used = points * ESSENCE_PER_THREE_POINTS / 3;
        } else {
            return;
        }
        if (points <= 0 || tank.drain(fluid.copyWithAmount(used), FluidAction.SIMULATE).getAmount() < used) return;
        tank.drain(fluid.copyWithAmount(used), FluidAction.EXECUTE);
        level.addFreshEntity(new ExperienceOrb(level, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, points));
    }
}
