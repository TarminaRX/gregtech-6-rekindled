package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.RockToolRecipe;
import gregtech.tool.ToolAssemblyRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Finds out what a player can make with everything the port has so far.
 *
 * <p>Two things are assumed: that all raw ores can be found, and that anvils have all recipes of the original.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class SurvivalRouteTest {
    private static final Set<String> MACHINES_WITHOUT_ALLOYS =
            Set.of("burning_box/solid/brick", "burning_box/solid/lead", "burning_box/solid/bismuth");

    private final Set<Item> owned = new HashSet<>();

    /** The missing machines wait for ways to make alloys and metals such as titanium, mostly the smelting crucible. */
    @Test
    void oresAreEnoughForAllToolsAndTheFirstBurningBoxes(MinecraftServer server) {
        startWithOres();
        craftEverything(server);
        GTTools.all().forEach(tool -> assertTrue(owned.contains(tool.get()), tool.getId().toString()));
        assertEquals(new TreeSet<>(MACHINES_WITHOUT_ALLOYS), craftedMachines());
    }

    /** Dense plates only come from machines that do not exist yet. */
    @Test
    void ingotsAreEnoughForEverythingButDenseBurningBoxes(MinecraftServer server) {
        startWithOres();
        addAll("ingot");
        craftEverything(server);
        assertEquals(1 + 13 + 4, craftedMachines().size());
        assertTrue(craftedMachines().stream().noneMatch(machine -> machine.startsWith("burning_box/solid_dense/")));

        addAll("plateDense");
        craftEverything(server);
        assertEquals(1 + 2 * 13 + 4, craftedMachines().size());
    }

    private void startWithOres() {
        BuiltInRegistries.ITEM.stream()
                .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"))
                .forEach(owned::add);
        addAll("oreRaw");
        addAll("rockGt");
        // Rocks make the first tools without a head, and those hammers crush what is mined.
        Stream.of(GTTools.HARD_HAMMER, GTTools.PICKAXE, GTTools.KNIFE).forEach(tool -> owned.add(tool.get()));
        GTMaterialItems.ofForm(MaterialCatalog.get().form("oreRaw")).forEach(raw -> HammerRecipes.HAMMER
                .find(null, List.of(raw.toStack())).ifPresent(recipe -> recipe.outputs().forEach(output -> add(output.item()))));
    }

    private void craftEverything(MinecraftServer server) {
        List<ReferenceRecipes.Recipe> anvilRecipes = Stream.of("anvil", "anvil.bend.small", "anvil.bend.big")
                .flatMap(map -> ReferenceRecipes.onDemand(map).stream()).toList();
        int before;
        do {
            before = owned.size();
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) craft(recipe.value(), server);
            anvilRecipes.stream()
                    .filter(recipe -> recipe.inputs().stream().allMatch(input -> owned.contains(input.toStack().getItem())))
                    .forEach(recipe -> recipe.outputs().forEach(output -> add(output.toStack())));
        } while (owned.size() > before);
    }

    private void craft(Recipe<?> recipe, MinecraftServer server) {
        // Their ingredients depend on each other, so they are handled elsewhere.
        if (recipe instanceof ToolAssemblyRecipe || recipe instanceof RockToolRecipe) return;
        List<Ingredient> ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
        if (!ingredients.isEmpty() && ingredients.stream().allMatch(this::ownsOneOf)) {
            add(recipe.getResultItem(server.registryAccess()));
        }
    }

    private boolean ownsOneOf(Ingredient ingredient) {
        return Stream.of(ingredient.getItems()).anyMatch(stack -> owned.contains(stack.getItem()));
    }

    private void addAll(String form) {
        GTMaterialItems.ofForm(MaterialCatalog.get().form(form)).forEach(item -> add(item.toStack()));
    }

    /** A tool head is as good as the tool, because there are sticks. */
    private void add(ItemStack stack) {
        if (stack.isEmpty() || !owned.add(stack.getItem())) return;
        MaterialItemLookup.contentOf(stack).ifPresent(content -> GTTools.all().stream()
                .filter(tool -> tool.get().properties().headForm().filter(content.form()::equals).isPresent())
                .filter(tool -> canBeAssembled(tool.get().properties().allowsHead().test(content.material()), content.material()))
                .forEach(tool -> owned.add(tool.get())));
    }

    private static boolean canBeAssembled(boolean allowed, Material head) {
        return allowed && head.handleMaterial().equals("AnyWoodOrPlastic");
    }

    private Set<String> craftedMachines() {
        return GTMachines.all().filter(machine -> owned.contains(machine.asItem()))
                .map(machine -> machine.getId().getPath())
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
