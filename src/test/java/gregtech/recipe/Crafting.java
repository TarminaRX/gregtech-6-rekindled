package gregtech.recipe;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.Arrays;

/** Uses the crafting recipes of a test server. */
public final class Crafting {
    private Crafting() {}

    /** The result of a crafting grid, or an empty stack if nothing matches. */
    public static ItemStack craft(MinecraftServer server, int width, int height, ItemStack... grid) {
        CraftingInput input = CraftingInput.ofPositioned(width, height, Arrays.asList(grid)).input();
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, server.overworld())
                .map(recipe -> recipe.value().assemble(input, server.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }
}
