package gregtech.machine.crucible;

import gregtech.material.Material;

/** Something that molten metal can flow into, and that decides itself how much it takes. */
@FunctionalInterface
public interface MetalTaker {
    /**
     * @param available   how much there is
     * @param temperature of the metal, in Kelvin
     * @return how much of it was taken
     */
    long fill(Material material, long available, long temperature);
}
