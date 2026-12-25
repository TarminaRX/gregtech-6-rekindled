package gregtech.energy;

import net.minecraft.world.item.ItemStack;

/** An item that holds energy, such as a battery. Like blocks, it takes and gives it in packets. */
public interface EnergyItem {
    boolean holds(EnergyType type);

    /** Whether packets of this size can go in and out at all. A stack of several takes nothing. */
    boolean fits(ItemStack stack, EnergyType type, long size);

    /** Whether packets of this size can go in. Nothing can charge a power cell. */
    default boolean canCharge(ItemStack stack, EnergyType type, long size) {
        return fits(stack, type, size);
    }

    /** What this has become after energy was taken out of it. An empty power cell is another item than a filled one. */
    default ItemStack whatIsLeft(ItemStack stack) {
        return stack;
    }

    long stored(ItemStack stack);

    long capacity();

    /** For items that do not all hold the same, such as electric tools. */
    default long capacity(ItemStack stack) {
        return capacity();
    }

    /** @return how many packets went in, from 0 to {@code packets} */
    long insert(ItemStack stack, EnergyType type, long size, long packets, boolean simulate);

    /** @return how many packets came out, from 0 to {@code packets} */
    long extract(ItemStack stack, EnergyType type, long size, long packets, boolean simulate);
}
