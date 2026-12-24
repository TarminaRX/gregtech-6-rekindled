package gregtech.registry;

import gregtech.material.Material;
import gregtech.material.MaterialUnits;
import net.minecraft.world.item.ItemStack;

/** Turns an amount of material into the dust items that fit it best. */
public final class DustPiles {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final long QUARTER = UNIT / 4;
    private static final long NINTH = UNIT / 9;
    private static final long SMALLEST = UNIT / 72;

    private DustPiles() {}

    /** The largest dust that wastes the least, as in the original. Empty if the amount is too small for any item. */
    public static ItemStack of(Material material, long amount) {
        if (amount < SMALLEST) return ItemStack.EMPTY;

        ItemStack pile = ItemStack.EMPTY;
        if (amount >= UNIT * 72) pile = stack("blockDust", material, amount, UNIT * 9);
        if (pile.isEmpty() && amount >= UNIT && (amount >= UNIT * 16 || amount % UNIT == 0)) {
            pile = stack("dust", material, amount, UNIT);
        }
        if (pile.isEmpty() && amount >= QUARTER && (amount >= UNIT * 8 || amount % QUARTER <= amount % NINTH)) {
            pile = stack("dustSmall", material, amount, QUARTER);
        }
        if (pile.isEmpty() && amount >= NINTH && (amount >= UNIT || amount % NINTH <= amount % SMALLEST)) {
            pile = stack("dustTiny", material, amount, NINTH);
        }
        return pile.isEmpty() ? stack("dustDiv72", material, amount, SMALLEST) : pile;
    }

    private static ItemStack stack(String form, Material material, long amount, long amountPerItem) {
        return MaterialItemLookup.stack(form, material, Math.clamp(amount / amountPerItem, 1, 64));
    }
}
