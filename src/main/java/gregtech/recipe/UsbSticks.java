package gregtech.recipe;

import gregtech.registry.GTTechnology;
import net.minecraft.world.item.ItemStack;

/** The sticks that visual scanners write on and printers read. Both only need USB 1.0, and take all newer ones. */
final class UsbSticks {
    static final int TIER = 1;
    /** Their numbers in the original come right after this one. */
    private static final int NUMBER_BEFORE_FIRST = 32000;
    private static final int NEWEST = 4;

    private UsbSticks() {}

    static boolean isStick(ItemStack stack) {
        for (int version = TIER; version <= NEWEST; version++) {
            if (stack.is(GTTechnology.get(NUMBER_BEFORE_FIRST + version))) return true;
        }
        return false;
    }
}
