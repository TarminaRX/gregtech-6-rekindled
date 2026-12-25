package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.BedrockOres.Yield;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares everything that only large machines do with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargeMachineRecipesTest {
    private static final int PLENTY = 1_000_000;

    private static RecipeComparison compare(RecipeMap map, int same, Map<String, Integer> missing) {
        RecipeComparison comparison = RecipeComparison.of(map, HeatMachineRecipesTest::groupOf);
        int compared = comparison.assertSame();
        comparison.assertNothingElse();
        Growth.check(missing, comparison.missing(), same, compared);
        return comparison;
    }

    @Test
    void distillationTower(MinecraftServer server) {
        compare(DistillationTowerRecipes.DISTILLATION_TOWER, 8, Map.of());
    }

    @Test
    void cryoDistillationTower(MinecraftServer server) {
        compare(CryoDistillationTowerRecipes.CRYO_DISTILLATION_TOWER, 3, Map.of());
        Set<String> gases = new HashSet<>();
        for (String air : List.of("air", "netherair", "enderair")) {
            MachineInputs input = new MachineInputs(List.of(), List.of(new FluidStack(GTFluids.get(air), 200)));
            CryoDistillationTowerRecipes.CRYO_DISTILLATION_TOWER.find(null, input).orElseThrow().fluidOutputs()
                    .forEach(gas -> gases.add(BuiltInRegistries.FLUID.getKey(gas.getFluid()).toString()));
        }
        for (String needed : List.of("neon", "krypton", "xenon")) {
            assertTrue(gases.contains(BuiltInRegistries.FLUID.getKey(GTFluids.get(needed)).toString()), needed);
        }
    }

    @Test
    void cokeOven(MinecraftServer server) {
        compare(CokeOvenRecipes.COKE_OVEN, 41, Map.of("wood", 75, "storage blocks", 7, "randomtools", 1));
    }

    @Test
    void implosionCompressor(MinecraftServer server) {
        RecipeComparison comparison = compare(ImplosionRecipes.IMPLOSION, 268, Map.of("machines, wires and bushes", 804));
        for (int size = 0; size < GTSelectorTags.all().size(); size++) {
            comparison.assertNothingElse(new ItemStack(Items.TNT, 64), GTSelectorTags.all().get(size).toStack());
        }
    }

    @Test
    void fusionReactor(MinecraftServer server) {
        RecipeComparison comparison = compare(FusionRecipes.FUSION, 18, Map.of());
        List<FluidStack> fluids = BuiltInRegistries.FLUID.stream().map(fluid -> new FluidStack(fluid, PLENTY))
                .filter(fluid -> !fluid.isEmpty() && FusionRecipes.FUSION.accepts(null, fluid)).toList();
        Set<MachineRecipe> found = new HashSet<>();
        for (var tag : GTSelectorTags.all()) {
            MachineInputs everything = new MachineInputs(List.of(tag.toStack()), fluids);
            comparison.assertKnown(everything);
            found.addAll(FusionRecipes.FUSION.findAll(null, everything));
        }
        assertEquals(18, found.size());

        // How much it takes to start is the only thing the comparison does not know.
        Map<Map<Fluid, Integer>, Long> expected = new HashMap<>();
        for (JsonObject recipe : ReferenceRecipes.fixed("fusionreactor")) expected.put(amounts(recipe), recipe.get("special").getAsLong());
        assertEquals(found.size(), expected.size());
        for (MachineRecipe recipe : found) {
            Map<Fluid, Integer> inputs = new HashMap<>();
            recipe.fluidInputs().forEach(fluid -> inputs.put(fluid.getFluid(), fluid.getAmount()));
            assertEquals(expected.get(inputs), FusionRecipes.startEnergy(recipe));
        }
        assertThrows(IllegalArgumentException.class, () -> FusionRecipes.startEnergy(new MachineRecipe(List.of(), List.of(), 0, 1)));
    }

    private static Map<Fluid, Integer> amounts(JsonObject recipe) {
        Map<Fluid, Integer> amounts = new HashMap<>();
        for (JsonElement fluid : recipe.getAsJsonArray("fluidInputs")) {
            amounts.put(GTFluids.get(fluid.getAsJsonObject().get("fluid").getAsString()), fluid.getAsJsonObject().get("amount").getAsInt());
        }
        return amounts;
    }

    @Test
    void fuels(MinecraftServer server) {
        compareFuels(FuelMap.HOT, "fuels.hot", 12);
        compareFuels(FuelMap.GAS, "fuels.gas", 9);
        FuelMap.Fuel methane = FuelMap.GAS.find(new FluidStack(GTFluids.get("methane"), 1)).orElseThrow();
        assertEquals(64 * 30, methane.energy());
        assertEquals(2, methane.uses(14));
        assertFalse(FuelMap.HOT.accepts(new FluidStack(GTFluids.get("methane"), PLENTY)));
    }

    private static void compareFuels(FuelMap map, String name, int count) {
        Set<String> expected = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.fixed(name)) {
            expected.add(texts(recipe, "fluidInputs") + " " + -recipe.get("eut").getAsLong() + " " + recipe.get("duration").getAsLong()
                    + " " + texts(recipe, "fluidOutputs"));
        }
        Set<String> actual = new HashSet<>();
        for (FuelMap.Fuel fuel : map.fuels()) {
            actual.add(texts(List.of(fuel.input())) + " " + fuel.power() + " " + fuel.duration() + " " + texts(fuel.outputs()));
        }
        assertEquals(expected, actual);
        assertEquals(count, actual.size());
    }

    private static List<String> texts(JsonObject recipe, String side) {
        return texts(ReferenceRecipes.stream(recipe.getAsJsonArray(side)).map(JsonElement::getAsJsonObject)
                .map(fluid -> new FluidStack(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt())).toList());
    }

    private static List<String> texts(List<FluidStack> fluids) {
        return fluids.stream().map(fluid -> fluid.getAmount() + " " + BuiltInRegistries.FLUID.getKey(fluid.getFluid())).toList();
    }

    /** The last two entries of the original's list are stone and the dust of bedrock, and one is bedrock without any ore. */
    @Test
    void bedrockOres(MinecraftServer server) {
        Set<String> listed = new HashSet<>();
        int compared = 0;
        for (JsonObject recipe : ReferenceRecipes.fixed("bedrockorelist")) {
            JsonObject input = recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
            if (!input.has("material")) {
                assertEquals("minecraft:bedrock", input.get("item").getAsString());
                continue;
            }
            compared++;
            listed.add(input.get("material").getAsString());
            List<String> expected = new ArrayList<>();
            for (int i = 0; i < recipe.getAsJsonArray("outputs").size() - 2; i++) {
                expected.add(recipe.getAsJsonArray("outputs").get(i).getAsJsonObject().get("material").getAsString() + " " + recipe.getAsJsonArray("chances").get(i));
            }
            List<Yield> yields = BedrockOres.yields(MaterialCatalog.get().material(input.get("material").getAsString()));
            assertEquals(expected, yields.stream().map(yield -> yield.material().name() + " " + yield.chance()).toList());
        }
        assertEquals(51, compared);

        // Everything that lies in bedrock is in the list, and the other way round.
        Set<String> generated = new HashSet<>();
        for (JsonElement generator : ReferenceRecipes.read("worldgen.json").getAsJsonObject().getAsJsonArray("generators")) {
            JsonObject ore = generator.getAsJsonObject();
            if (!ore.get("class").getAsString().endsWith("WorldgenOresBedrock")) continue;
            String name = ore.get("material").getAsString();
            if (name.equals("Hexorium")) generated.addAll(Set.of("HexoriumWhite", "HexoriumBlack", "HexoriumRed", "HexoriumGreen", "HexoriumBlue"));
            else generated.add(name);
        }
        assertEquals(generated, listed);
    }

    @Test
    void theDrillFollowsItsOdds(MinecraftServer server) {
        Material copper = MaterialCatalog.get().material("Copper");
        RandomSource random = RandomSource.create(6);
        int runs = 1_000_000;
        assertEquals(Optional.empty(), BedrockOres.mine(List.of(), random));
        Map<String, Integer> mined = count(Collections.nCopies(18, copper), random, runs);
        assertEquals(1 + copper.byproducts().size(), mined.size());
        assertEquals(18 / 128.0, mined.values().stream().mapToInt(Integer::intValue).sum() / (double) runs, 0.002);
        assertEquals(18 / 128.0 * 31 / 32, mined.get("Copper") / (double) runs, 0.002);
        assertEquals(18 / 128.0 / 32 / copper.byproducts().size(), mined.get("Gold") / (double) runs, 0.0002);

        Map<String, Integer> crystals = count(Collections.nCopies(18, MaterialCatalog.get().material("HexoriumRed")), random, runs);
        assertEquals(5, crystals.size());
        assertEquals(18 / 128.0 / 2, crystals.get("HexoriumWhite") / (double) runs, 0.002);
    }

    private static Map<String, Integer> count(List<Material> found, RandomSource random, int runs) {
        Map<String, Integer> counts = new HashMap<>();
        for (int run = 0; run < runs; run++) BedrockOres.mine(found, random).ifPresent(ore -> counts.merge(ore.name(), 1, Integer::sum));
        return counts;
    }
}
