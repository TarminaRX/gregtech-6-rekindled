package gregtech.recipe;

import org.jetbrains.annotations.Nullable;

/** The recipe that a machine found last. Like in the original, it is forgotten when the world is saved and loaded. */
public final class RecipeMemory {
    private @Nullable MachineRecipe last;

    @Nullable MachineRecipe last() {
        return last;
    }

    public void remember(MachineRecipe recipe) {
        last = recipe;
    }
}
