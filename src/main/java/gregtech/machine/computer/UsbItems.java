package gregtech.machine.computer;

import gregtech.registry.GTTechnology;
import net.minecraft.world.item.ItemStack;

/** Tells sticks, cables and hard drives apart. All of them also do what those with a lower number do. */
public enum UsbItems {
    STICK(32000), CABLE(32010), HARD_DRIVE(32020);

    private static final int NEWEST = 4;

    /** The one of USB 1.0 has the next number in the original. */
    private final int numberBeforeFirst;

    UsbItems(int numberBeforeFirst) {
        this.numberBeforeFirst = numberBeforeFirst;
    }

    /** @param tier the lowest USB standard that will do, such as 3 for USB 3.0. Everything has at least 1 */
    public boolean includes(ItemStack stack, int tier) {
        if (stack.isEmpty()) return false;
        for (int version = Math.max(1, tier); version <= NEWEST; version++) if (stack.is(GTTechnology.get(numberBeforeFirst + version))) return true;
        return false;
    }
}
