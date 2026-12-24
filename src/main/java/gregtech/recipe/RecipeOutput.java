package gregtech.recipe;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Items that a recipe gives, and how likely that is.
 *
 * @param item   what comes out if everything works
 * @param chance chance of each single piece, out of {@link #CERTAIN}. Anything above that is as good as certain and
 *               gives nothing extra.
 */
public record RecipeOutput(ItemStack item, int chance) {
    public static final int CERTAIN = 10_000;

    public RecipeOutput {
        if (item.isEmpty()) throw new IllegalArgumentException("A recipe cannot give an empty stack");
        if (chance <= 0) throw new IllegalArgumentException("A chance of " + chance + " would never give " + item);
    }

    public static RecipeOutput certain(ItemStack item) {
        return new RecipeOutput(item, CERTAIN);
    }

    public boolean isCertain() {
        return chance >= CERTAIN;
    }

    /**
     * What really comes out when the recipe runs a number of times at once. Every piece has its own luck, so nine
     * pieces with a chance of 90% give about eight, not all or nothing.
     *
     * @return a new stack, which is empty if luck ran out
     */
    ItemStack roll(RandomSource random, int runs) {
        int pieces = item.getCount() * runs;
        if (isCertain()) return item.copyWithCount(pieces);
        int lucky = 0;
        for (int i = 0; i < pieces; i++) {
            if (random.nextInt(CERTAIN) < chance) lucky++;
        }
        return item.copyWithCount(lucky);
    }
}
