package gregtech.recipe.viewer;

import java.lang.ref.SoftReference;

/**
 * A recipe of the index that has not been read yet. A viewer that wants every recipe of a page at once, as JEI does, holds
 * a few bytes for each of them instead of the whole recipe, and reads only those that it draws.
 */
public final class IndexedRecipe {
    private final RecipeIndex index;
    private final int number;
    /** Only made once it is drawn. */
    private SoftReference<ShownRecipe> read;

    IndexedRecipe(RecipeIndex index, int number) {
        this.index = index;
        this.number = number;
    }

    /** Reads it, or remembers it from the last time while there is memory to spare. */
    public synchronized ShownRecipe shown() {
        ShownRecipe shown = read == null ? null : read.get();
        if (shown == null) {
            shown = index.read(number);
            read = new SoftReference<>(shown);
        }
        return shown;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof IndexedRecipe recipe && recipe.index == index && recipe.number == number;
    }

    @Override
    public int hashCode() {
        return number;
    }

    @Override
    public String toString() {
        return "recipe " + number + " of the recipe viewer";
    }
}
