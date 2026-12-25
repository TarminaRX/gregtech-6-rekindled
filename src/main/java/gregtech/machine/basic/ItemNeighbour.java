package gregtech.machine.basic;

import net.minecraft.core.Direction;

/** Something that wants to know when a machine next to it has new items or new room for them. */
public interface ItemNeighbour {
    /** @param side the side of this block where the machine is */
    void onNeighbourItemsChanged(Direction side);
}
