package gregtech.recipe.viewer;

import gregtech.material.Material;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;

import static gregtech.material.MaterialUnits.UNIT;

/**
 * The stack that the original shows for an amount of a material, from {@code OM.dust}, {@code OM.ingot} and their
 * combinations: a block from 72 units on, whole pieces for whole numbers or more than 16, and smaller pieces below.
 */
public final class OriginalStacks {
    private static final long QUARTER = UNIT / 4;
    private static final long NINTH = UNIT / 9;
    private static final long SEVENTY_SECOND = UNIT / 72;
    private static final int LARGEST_STACK = 64;

    private OriginalStacks() {}

    public static ItemStack dustOrIngot(Material material, long amount) {
        ItemStack dust = dust(material, amount);
        return dust.isEmpty() ? ingot(material, amount) : dust;
    }

    public static ItemStack ingotOrDust(Material material, long amount) {
        ItemStack ingot = ingot(material, amount);
        return ingot.isEmpty() ? dust(material, amount) : ingot;
    }

    public static ItemStack dust(Material material, long amount) {
        if (amount < SEVENTY_SECOND) return ItemStack.EMPTY;
        ItemStack stack = biggest(material, amount, "blockDust", "dust");
        if (!stack.isEmpty()) return stack;
        if (amount >= QUARTER && (amount >= UNIT * 8 || amount % QUARTER <= amount % NINTH)) {
            stack = of("dustSmall", material, amount * 4 / UNIT);
            if (!stack.isEmpty()) return stack;
        }
        if (amount >= NINTH && (amount >= UNIT || amount % NINTH <= amount % SEVENTY_SECOND)) {
            stack = of("dustTiny", material, amount * 9 / UNIT);
            if (!stack.isEmpty()) return stack;
        }
        return of("dustDiv72", material, amount * 72 / UNIT);
    }

    public static ItemStack ingot(Material material, long amount) {
        if (amount < NINTH) return ItemStack.EMPTY;
        ItemStack stack = biggest(material, amount, "blockIngot", "ingot");
        if (!stack.isEmpty()) return stack;
        if (amount >= QUARTER && (amount >= UNIT * 8 || amount % QUARTER <= amount % NINTH)) {
            stack = of("chunkGt", material, amount * 4 / UNIT);
            if (!stack.isEmpty()) return stack;
        }
        return of("nugget", material, amount * 9 / UNIT);
    }

    /** A block for 72 units and more, or whole pieces. */
    private static ItemStack biggest(Material material, long amount, String block, String piece) {
        if (amount >= UNIT * 72) {
            ItemStack stack = of(block, material, amount / (UNIT * 9));
            if (!stack.isEmpty()) return stack;
        }
        if (amount >= UNIT && (amount >= UNIT * 16 || amount % UNIT == 0)) return of(piece, material, amount / UNIT);
        return ItemStack.EMPTY;
    }

    private static ItemStack of(String form, Material material, long count) {
        return MaterialItemLookup.stack(form, material, (int) Math.max(1, Math.min(LARGEST_STACK, count)));
    }
}
