package gregtech.recipe.viewer;

import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.pieces.PieceRecipe;
import gregtech.recipe.pieces.PieceRules;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolAssemblyRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafting recipes that the game only knows as rules reach the viewer as examples, and those examples really craft. */
@ExtendWith(EphemeralTestServerProvider.class)
class SpecialCraftingTest {
    private static final int GRID = 9;
    private static final int EVERY_NTH_PIECE = 97;
    private static final int MATERIALS_PER_TOOL = 4;

    /**
     * A viewer shows an ordinary recipe by itself, and the special ones of vanilla it knows. A rule of this mod needs
     * examples, and only these two have them.
     */
    @Test
    void everyCraftingRecipeCanBeShown(MinecraftServer server) {
        List<String> hidden = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe recipe = holder.value();
            if (recipe instanceof PieceRecipe || recipe instanceof ToolAssemblyRecipe || holder.id().getNamespace().equals("minecraft")) continue;
            boolean isShown = !recipe.isSpecial() && !recipe.getResultItem(server.registryAccess()).isEmpty()
                    && recipe.getIngredients().stream().anyMatch(ingredient -> !ingredient.isEmpty());
            if (!isShown) hidden.add(holder.id() + " " + recipe.getClass().getSimpleName());
        }
        assertEquals(List.of(), hidden);
    }

    @Test
    void piecesAreFoundAndCraft(MinecraftServer server) {
        List<PieceRules.Example> examples = PieceRules.examples().toList();
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < examples.size(); i += EVERY_NTH_PIECE) {
            PieceRules.Example example = examples.get(i);
            if (PieceCrafting.using(example.input()).stream().noneMatch(found -> same(found, example))) wrong.add("using " + example);
            if (PieceCrafting.producing(example.output()).stream().noneMatch(found -> same(found, example))) wrong.add("making " + example);
            ItemStack[] grid = new ItemStack[GRID];
            Arrays.fill(grid, ItemStack.EMPTY);
            for (int piece = 0; piece < example.input().getCount(); piece++) grid[example.slotsBefore() + piece] = example.input().copyWithCount(1);
            if (!ItemStack.matches(example.output(), byTheGame(server, grid))) wrong.add("crafting " + example + " gives " + byTheGame(server, grid));
        }
        GregTech.LOGGER.info("Compared {} of {} piece recipes", examples.size() / EVERY_NTH_PIECE, examples.size());
        assertEquals(List.of(), wrong);
    }

    @Test
    void toolHeadsOnRodsAreFoundAndCraft(MinecraftServer server) {
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof MaterialToolItem tool) || tool.properties().headForm().isEmpty()) continue;
            int found = 0;
            for (Material material : MaterialCatalog.get().materials()) {
                ItemStack head = MaterialItemLookup.stack(tool.properties().headForm().get().name(), material, 1);
                if (head.isEmpty() || !tool.properties().allowsHead().test(material)) continue;
                Optional<ToolAssemblyExamples.Example> example = ToolAssemblyExamples.using(head).stream()
                        .filter(candidate -> candidate.tool().is(tool)).findFirst();
                if (example.isEmpty()) {
                    wrong.add("no example for " + head + " on " + tool);
                    continue;
                }
                ItemStack rod = BuiltInRegistries.ITEM.getTag(example.get().rods()).orElseThrow().stream().findFirst()
                        .map(holder -> new ItemStack(holder.value())).orElseThrow();
                ItemStack crafted = byTheGame(server, head, rod, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                        ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
                if (!ItemStack.matches(example.get().tool(), crafted)) wrong.add(head + " and " + rod + " give " + crafted + ", not " + example.get().tool());
                if (ToolAssemblyExamples.producing(example.get().tool()).isEmpty()) wrong.add("nothing makes " + example.get().tool());
                checked++;
                if (++found == MATERIALS_PER_TOOL) break;
            }
        }
        GregTech.LOGGER.info("Compared {} tools from heads", checked);
        assertTrue(checked > 0);
        assertEquals(List.of(), wrong);
    }

    private static boolean same(PieceRules.Example one, PieceRules.Example other) {
        return ItemStack.matches(one.input(), other.input()) && ItemStack.matches(one.output(), other.output()) && one.slotsBefore() == other.slotsBefore();
    }

    private static ItemStack byTheGame(MinecraftServer server, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, TestLevels.overworld(server))
                .map(recipe -> recipe.value().assemble(input, server.registryAccess())).orElse(ItemStack.EMPTY);
    }
}
