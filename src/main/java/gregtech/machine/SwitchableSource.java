package gregtech.machine;

import gregtech.energy.EnergyType;
import gregtech.machine.extender.Neighbour;
import net.minecraft.core.Direction;

/**
 * Something that makes energy, and that the machine next to it switches off and on together with itself.
 *
 * <p>The original calls it {@code ITileEntityAdjacentOnOff}. A machine does this when somebody switches it, and again
 * after every change next to it. It does not do so just because it has nothing to do: that takes a cover that switches
 * the machine off by itself.
 */
public interface SwitchableSource {
    /** Whether this kind of energy comes out of a side, also if there is none at the moment. */
    boolean gives(EnergyType type, Direction side);

    void followMachine(boolean on);

    /** Passes on the state of a machine that takes this kind of energy, also through an extender. */
    static void tell(Neighbour neighbour, EnergyType type, boolean on) {
        if (neighbour.block() instanceof SwitchableSource source && source.gives(type, neighbour.side())) source.followMachine(on);
    }
}
