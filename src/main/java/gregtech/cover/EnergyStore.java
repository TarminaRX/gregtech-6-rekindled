package gregtech.cover;

import net.minecraft.core.Direction;

/** A block entity that shows covers how much energy it holds. {@link Machines} knows most of the others. */
public interface EnergyStore {
    Gauge storedEnergy(Direction side);
}
