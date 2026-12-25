package gregtech.machine.tank;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * What a tap or funnel reaches in a machine, if that is something else than what pipes reach.
 *
 * <p>The original lets both ignore which sides and which parts are for what.
 */
public interface FittingAccess {
    /** @param side where it hangs. Null if there is nothing for it */
    @Nullable IFluidHandler fittingFluids(Direction side);
}
