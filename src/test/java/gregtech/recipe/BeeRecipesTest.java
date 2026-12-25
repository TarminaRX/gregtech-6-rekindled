package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.bee.BeeStacks;
import gregtech.bee.Breeding;
import gregtech.bee.BumblebeeItem;
import gregtech.bee.Comb;
import gregtech.bee.Genes;
import gregtech.registry.GTBees;
import gregtech.registry.GTFluids;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What machines make of bees and combs, compared with every example in the export. */
@ExtendWith(EphemeralTestServerProvider.class)
class BeeRecipesTest {
    private static ItemStack withGenes(ItemStack bee) {
        bee.set(GTBees.GENES, Genes.ofAnybody(new Random(7)));
        return bee;
    }

    private static List<FluidStack> fluids(JsonObject recipe) {
        return ReferenceRecipes.stream(recipe.getAsJsonArray("fluidInputs")).map(fluid -> fluid.getAsJsonObject())
                .map(fluid -> new FluidStack(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt())).toList();
    }

    private static ItemStack stack(JsonObject recipe, String side, int place) {
        return OriginalItems.stackFor(recipe.getAsJsonArray(side).get(place).getAsJsonObject()).orElseThrow();
    }

    @Test
    void bumblelyzersDoWhatTheExamplesSay(MinecraftServer server) {
        List<JsonObject> examples = ReferenceRecipes.fixed("bumblelyzer");
        assertEquals(1440, examples.size());
        FluidStack honey = new FluidStack(GTFluids.get("honey"), 1000);
        for (JsonObject recipe : examples) {
            ItemStack bee = withGenes(stack(recipe, "inputs", 0));
            boolean isNew = recipe.getAsJsonArray("inputs").size() == 2;
            List<FluidStack> fluids = fluids(recipe);
            MachineInputs inputs = new MachineInputs(isNew ? List.of(bee.copyWithCount(64), stack(recipe, "inputs", 1)) : List.of(bee), isNew ? fluids : List.of(honey));
            MachineRecipe found = BumblelyzerRecipes.BUMBLELYZER.find(null, inputs).orElseThrow(() -> new AssertionError(recipe));
            ItemStack expected = withGenes(stack(recipe, "outputs", 0));
            assertTrue(ItemStack.matches(expected, found.outputs().getFirst().item()), "The genes stay: " + recipe);
            assertEquals(isNew ? 2 : 1, found.inputs().size());
            assertTrue(ItemStack.matches(bee, found.inputs().getFirst().item()));
            assertEquals(fluids.size(), found.fluidInputs().size());
            if (isNew) assertTrue(FluidStack.matches(fluids.getFirst(), found.fluidInputs().getFirst()));
            assertEquals(recipe.get("eut").getAsLong(), found.energyPerTick());
            assertEquals(recipe.get("duration").getAsLong(), found.duration());
        }
    }

    /** Queens are not in the examples, but the original scans them all the same. */
    @Test
    void bumblelyzersNeedHoneyAndPaper(MinecraftServer server) {
        FluidStack honey = new FluidStack(GTFluids.get("for.honey"), 1000);
        ItemStack paper = stack(ReferenceRecipes.fixed("bumblelyzer").getFirst(), "inputs", 1);
        GTBees.bees().map(bee -> withGenes(new ItemStack(bee.get()))).forEach(bee -> {
            BumblebeeItem item = BeeStacks.itemOf(bee);
            assertTrue(BumblelyzerRecipes.BUMBLELYZER.accepts(null, bee));
            assertTrue(BumblelyzerRecipes.BUMBLELYZER.find(null, new MachineInputs(List.of(paper, bee), List.of(honey))).isPresent());
            assertTrue(BumblelyzerRecipes.BUMBLELYZER.find(null, new MachineInputs(List.of(paper, bee), List.of())).isEmpty());
            assertEquals(item.stage().isScanned(), BumblelyzerRecipes.BUMBLELYZER.find(null, new MachineInputs(List.of(bee), List.of(honey))).isPresent());
        });
    }

    @Test
    void mortarsLeaveThePaper(MinecraftServer server) {
        Set<Item> known = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.fixed("mortar")) {
            JsonObject input = recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
            Optional<Item> item = OriginalItems.itemsFor(input).stream().findFirst();
            if (item.isEmpty() || !(item.get() instanceof BumblebeeItem) && item.get() != GTBees.comb(Comb.HONEY)) continue;
            ItemStack stack = item.get() instanceof BumblebeeItem ? withGenes(new ItemStack(item.get(), 5)) : new ItemStack(item.get(), 5);
            MachineRecipe found = MortarRecipes.MORTAR.find(null, List.of(stack)).orElseThrow(() -> new AssertionError(recipe));
            assertTrue(found.inputs().getFirst().isIn(stack), "The machine takes it with its genes");
            assertTrue(ItemStack.matches(stack(recipe, "outputs", 0), found.outputs().getFirst().item()));
            assertEquals(recipe.get("duration").getAsLong(), found.duration());
            assertEquals(recipe.get("eut").getAsLong(), found.energyPerTick());
            known.add(item.get());
        }
        assertEquals(320 + 1, known.size());
        GTBees.bees().forEach(bee -> assertEquals(known.contains(bee.get()), MortarRecipes.MORTAR.find(null, List.of(new ItemStack(bee.get()))).isPresent()));
        assertFalse(MortarRecipes.MORTAR.find(null, List.of(new ItemStack(GTBees.comb(Comb.ROCK)))).isPresent());
    }

    /** The original only shows these. What a queen really makes follows from the same numbers. */
    @Test
    void queensMakeWhatTheExamplesSay(MinecraftServer server) {
        List<JsonObject> examples = ReferenceRecipes.fixed("bumblequeen");
        assertEquals(80, examples.size());
        for (JsonObject recipe : examples) {
            BumblebeeItem queen = (BumblebeeItem) stack(recipe, "inputs", 0).getItem();
            assertEquals(stack(recipe, "outputs", 0).getItem(), GTBees.comb(queen.kind().family().comb()));
            assertEquals(recipe.getAsJsonArray("chances").get(0).getAsInt(), Breeding.productChance(queen.kind()));
        }
    }

    @Test
    void combsComeApart(MinecraftServer server) {
        Set<Item> combs = new HashSet<>();
        GTBees.combs().values().forEach(comb -> combs.add(comb.get()));
        for (Map.Entry<String, RecipeMap> machine : Map.of("centrifuge", CentrifugeRecipes.CENTRIFUGE, "squeezer", SqueezerRecipes.SQUEEZER).entrySet()) {
            int found = 0;
            for (JsonObject recipe : ReferenceRecipes.fixed(machine.getKey())) {
                if (recipe.getAsJsonArray("inputs").size() != 1) continue;
                List<Item> items = OriginalItems.itemsFor(recipe.getAsJsonArray("inputs").get(0).getAsJsonObject());
                if (items.isEmpty() || !combs.contains(items.getFirst())) continue;
                assertTrue(machine.getValue().find(null, List.of(new ItemStack(items.getFirst()))).isPresent(), recipe.toString());
                found++;
            }
            assertEquals(machine.getKey().equals("centrifuge") ? 20 : 1, found);
        }
    }
}
