package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Compares the machines that shred, wash, mix and weave with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class SpinningMachineRecipesTest {
    /** What kind of thing an item is that the port does not have yet. */
    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        if (name.startsWith("meta.ore.")) return "ores in other grounds";
        if (name.matches("block\\.(leaves|sapling).*")) return "plants";
        if (name.equals("block.sands")) return "mineral sands";
        return HeatMachineRecipesTest.groupOf(stack);
    }

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    @Test
    void centrifuge(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(CentrifugeRecipes.CENTRIFUGE, SpinningMachineRecipesTest::groupOf);
        check(comparison, 1227, Map.of("food", 25, "machines, wires and bushes", 20, "storage blocks", 18, "mineral sands", 3, "ores in other grounds", 3));
        comparison.assertNothingElse();
    }

    @Test
    void sluice(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(SluiceRecipes.SLUICE, SpinningMachineRecipesTest::groupOf);
        check(comparison, 3872 + 968, Map.of());
        comparison.assertNothingElse();
    }

    @Test
    void burnerMixer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(
                GTMachines.basicMachines("burner_mixer").getFirst().get().type().recipes(), SpinningMachineRecipesTest::groupOf);
        check(comparison, 29, Map.of());
        comparison.assertNothingElse();
    }

    @Test
    void pressureWasher(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(
                GTMachines.basicMachines("pressure_washer").getFirst().get().type().recipes(), SpinningMachineRecipesTest::groupOf);
        check(comparison, 68, Map.of("shapes of rocks", 76, "wood", 168));
        comparison.assertNothingElse();
    }

    @Test
    void loom(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(LoomRecipes.LOOM, SpinningMachineRecipesTest::groupOf);
        check(comparison, 286, Map.of("food", 5, "machines, wires and bushes", 1020 + 23));
        comparison.assertNothingElse();
        GTSelectorTags.all().forEach(tag -> comparison.assertNothingElse(tag.toStack()));
    }

    /** What an item is made of is not in the export, see the next test. */
    @Test
    void shredder(MinecraftServer server) {
        List<RecipeSource> sources = ShredderRecipes.SHREDDER.sources();
        RecipeComparison comparison = RecipeComparison.withRules(
                new RecipeMap(ShredderRecipes.SHREDDER.settings(), sources.subList(0, sources.size() - 1)), SpinningMachineRecipesTest::groupOf);
        check(comparison, 39_416, Map.of("storage blocks", 1391, "shapes of rocks", 227, "food", 77, "plants", 71, "machines, wires and bushes", 52,
                "clay in the ground", 5, "randomtools", 4, "wood", 3));
        comparison.assertNothingElse();
    }

    @Test
    void mixer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(MixerRecipes.MIXER, SpinningMachineRecipesTest::groupOf);
        check(comparison, 59_092, Map.of("storage blocks", 4492, "randomtools", 285, "food", 254, "building blocks", 117, "clay in the ground", 5));
        comparison.assertNothingElse();
        // Every dust in every role of foam and concrete.
        FluidStack water = new FluidStack(GTFluids.get("water"), 4000);
        for (String form : List.of("dust", "dustSmall", "blockDust")) {
            for (Material material : MaterialCatalog.get().materials()) {
                ItemStack dust = MaterialItemLookup.stack(form, material, 64);
                if (dust.isEmpty()) continue;
                for (List<ItemStack> partners : List.of(
                        List.of(stack("dust", "Flint", 64), stack("dust", "Clay", 64)), List.of(stack("dust", "Stone", 64), stack("dust", "Clay", 64)),
                        List.of(stack("dust", "Stone", 64), stack("dust", "Flint", 64)), List.of(stack("dust", "Chalk", 64), stack("dust", "Ashes", 64)),
                        List.of(stack("dust", "Basalt", 64), stack("dust", "Ashes", 64)), List.of(stack("dust", "Basalt", 64), stack("dust", "Chalk", 64)))) {
                    comparison.assertKnown(new MachineInputs(Stream.concat(Stream.of(dust), partners.stream()).toList(), List.of(water)));
                }
            }
        }
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
