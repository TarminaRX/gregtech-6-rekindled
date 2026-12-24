package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;

import static gregtech.material.MaterialUnits.UNIT;

/**
 * Turns an amount of material into one stack of dust.
 *
 * <p>It picks the largest kind of dust that loses little, and moves on to larger kinds once the stack would get too big.
 * The exact limits decide how much material recipes lose to rounding, so they match the original mod.
 */
public final class DustAmounts {
    private static final int MAXIMUM_COUNT = 64;

    private DustAmounts() {}

    /** The dust that grinding a material gives, which can be a different material. Empty if there is none. */
    public static ItemStack pulverize(Material material, long amount) {
        MaterialAmount result = material.resultOf(ProcessingStep.PULVERIZING);
        return dust(MaterialCatalog.get().material(result.material()),
                MaterialUnits.convert(amount, UNIT, result.amount(), Rounding.DOWN));
    }

    /** Dust of exactly this material, or an empty stack if the amount is too small or there is no such dust. */
    public static ItemStack dust(Material material, long amount) {
        if (amount < UNIT / 72) return ItemStack.EMPTY;

        ItemStack result = ItemStack.EMPTY;
        if (amount >= UNIT * 72) {
            result = stack("blockDust", material, amount / (UNIT * 9));
        }
        if (result.isEmpty() && amount >= UNIT && (amount >= UNIT * 16 || amount % UNIT == 0)) {
            result = stack("dust", material, amount / UNIT);
        }
        if (result.isEmpty() && amount >= UNIT / 4
                && (amount >= UNIT * 8 || amount % (UNIT / 4) <= amount % (UNIT / 9))) {
            result = stack("dustSmall", material, amount * 4 / UNIT);
        }
        if (result.isEmpty() && amount >= UNIT / 9
                && (amount >= UNIT || amount % (UNIT / 9) <= amount % (UNIT / 72))) {
            result = stack("dustTiny", material, amount * 9 / UNIT);
        }
        return result.isEmpty() ? stack("dustDiv72", material, amount * 72 / UNIT) : result;
    }

    private static ItemStack stack(String form, Material material, long count) {
        return MaterialItemLookup.stack(form, material, Math.clamp(count, 1, MAXIMUM_COUNT));
    }
}
