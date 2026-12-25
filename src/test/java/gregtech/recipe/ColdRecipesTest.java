package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.RecipeComparison.Facts;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares freezers and cryo mixers with the export, in both directions, and crafts them. */
@ExtendWith(EphemeralTestServerProvider.class)
class ColdRecipesTest {
    private static final int PLENTY = 1_000_000;
    private static final int TIERS = 5;

    private static String groupOf(JsonObject stack) {
        return RecipeComparison.shortName(stack).equals("meta.ingotHot") ? "hot ingots" : HeatMachineRecipesTest.groupOf(stack);
    }

    /** Machines of the original cannot use hot ingots either, see {@link MaterialSwapRecipes}. */
    @Test
    void freezer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(FreezerRecipes.FREEZER, ColdRecipesTest::groupOf);
        int same = comparison.assertSame();
        // It has a single slot, so nothing can lie next to a tag.
        comparison.assertNothingElse();
        // Every kind of log becomes a frozen one, which does not exist yet.
        assertEquals(Map.of("wood", 296, "storage blocks", 14, "hot ingots", 7), comparison.missing());
        assertEquals(42 + 598, same);
        assertTrue(FreezerRecipes.FREEZER.find(null, List.of(stack("ingotHot", "Iron", 1))).isEmpty());
        assertTrue(FreezerRecipes.FREEZER.find(null, List.of(stack("plate", "Steel", 1))).isEmpty());
        assertTrue(FreezerRecipes.FREEZER.find(null, List.of(stack("plate", "FrozenIron", 1))).isEmpty());
    }

    @Test
    void cryoMixer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(CryoMixerRecipes.CRYO_MIXER, ColdRecipesTest::groupOf);
        int same = comparison.assertSame();
        // Ice cream.
        assertEquals(Map.of("food", 8), comparison.missing());
        assertEquals(49, same);

        // With everything in it that it accepts, there is enough for every recipe it knows. None may be unknown.
        MachineInputs everything = new MachineInputs(
                BuiltInRegistries.ITEM.stream().map(item -> new ItemStack(item, 64))
                        .filter(stack -> !stack.isEmpty() && CryoMixerRecipes.CRYO_MIXER.accepts(null, stack)).toList(),
                BuiltInRegistries.FLUID.stream().filter(fluid -> GTFluids.definitionOf(fluid).isPresent() && fluid.defaultFluidState().isSource())
                        .map(fluid -> new FluidStack(fluid, PLENTY)).filter(fluid -> CryoMixerRecipes.CRYO_MIXER.accepts(null, fluid)).toList());
        comparison.assertKnown(everything);
        Set<Facts> found = CryoMixerRecipes.CRYO_MIXER.findAll(null, everything).stream().map(Facts::of).collect(Collectors.toCollection(HashSet::new));
        assertEquals(same, found.size());
    }

    /** Two kinds of saltpeter fit. The mixer takes the one it began with until that is used up. */
    @Test
    void theCryoMixerFinishesWhatItBegan(MinecraftServer server) {
        ItemStack redstone = stack("dust", "Redstone", 64);
        ItemStack blizz = stack("dustTiny", "Blizz", 64);
        ItemStack niter = stack("dust", "Niter", 1);
        ItemStack sodium = stack("dust", "SodiumNitrate", 1);
        List<FluidStack> water = List.of(new FluidStack(GTFluids.get("water"), PLENTY));
        RecipeMemory memory = new RecipeMemory();
        assertEquals(niter.getItem(), saltpeterOf(new MachineInputs(List.of(redstone, blizz, niter), water), memory));
        assertEquals(niter.getItem(), saltpeterOf(new MachineInputs(List.of(sodium, redstone, blizz, niter), water), memory));
        assertEquals(sodium.getItem(), saltpeterOf(new MachineInputs(List.of(sodium, redstone, blizz, ItemStack.EMPTY), water), memory));
        // The first slot decides in a machine that has done nothing yet.
        assertEquals(sodium.getItem(), saltpeterOf(new MachineInputs(List.of(sodium, redstone, blizz, niter), water), new RecipeMemory()));
    }

    private static Item saltpeterOf(MachineInputs inputs, RecipeMemory memory) {
        return CryoMixerRecipes.CRYO_MIXER.find(null, inputs, memory).orElseThrow().inputs().getLast().item().getItem();
    }

    @Test
    void allTenAreCraftedAsInTheOriginal(MinecraftServer server) {
        Map<Integer, Item> machines = Stream.of("freezer", "cryo_mixer").flatMap(path -> GTMachines.basicMachines(path).stream())
                .collect(Collectors.toMap(block -> block.get().definition().id(), block -> block.asItem()));
        assertEquals(2 * TIERS, machines.size());
        List<JsonObject> recipes = ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output")
                && recipe.getAsJsonObject("output").get("item").getAsString().equals("gregtech:gt.multitileentity")
                && machines.containsKey(recipe.getAsJsonObject("output").get("meta").getAsInt()));
        assertEquals(machines.size(), recipes.size());
        for (JsonObject recipe : recipes) {
            Item machine = machines.get(recipe.getAsJsonObject("output").get("meta").getAsInt());
            ItemStack[] grid = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(ColdRecipesTest::ingredient).toArray(ItemStack[]::new);
            assertTrue(ItemStack.matches(new ItemStack(machine), Crafting.craft(server, 3, 3, grid)), machine.toString());
            // Every place matters.
            for (int place = 0; place < grid.length; place++) {
                ItemStack removed = grid[place];
                grid[place] = ItemStack.EMPTY;
                assertTrue(!Crafting.craft(server, 3, 3, grid).is(machine), machine + " without " + removed);
                grid[place] = removed;
            }
        }
        // And there is no other way.
        assertEquals(recipes.size(), server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> machines.containsValue(recipe.value().getResultItem(server.registryAccess()).getItem())).count());
    }

    private static ItemStack ingredient(JsonElement input) {
        String name = input.getAsJsonObject().get("ore").getAsString();
        if (name.equals("craftingToolHardHammer")) return GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Steel", "Wood"));
        if (name.equals("craftingToolWrench")) return GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
        String form = MaterialCatalog.get().forms().stream().map(MaterialForm::name).filter(name::startsWith)
                .max(Comparator.comparing(String::length)).orElseThrow();
        return stack(form, name.substring(form.length()), 1);
    }

    private static ItemStack stack(String form, String material, int count) {
        return new ReferenceRecipes.Entry(form, material, count).toStack();
    }
}
