package gregtech.recipe.viewer;

import com.google.common.base.Suppliers;
import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.recipe.FuelMap;
import gregtech.recipe.Growth;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeExamples;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeOutput;
import gregtech.recipe.UnboxinatorRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The index of everything that the recipe viewer shows, without a viewer and without a screen. */
@ExtendWith(EphemeralTestServerProvider.class)
class RecipeViewerTest {
    private static final int SAMPLES_PER_MAP = 40;
    private static final int CHOICES_PER_SLOT = 3;
    private static final long MOST_MILLISECONDS = 60_000;
    private static final long MOST_BYTES = 100L << 20;

    /** Recipes on each page when this test was written, each choice of an ingredient counted. */
    private static final Map<String, Integer> KNOWN = Map.ofEntries(
            Map.entry("gt.recipe.cruciblesmelting", 80_999), Map.entry("gt.recipe.toolhead", 10_960), Map.entry("gt.recipe.byproductlist", 289),
            Map.entry("gt.recipe.cruciblealloying", 238), Map.entry("gt.recipe.bumblequeen", 80), Map.entry("gt.recipe.bedrockorelist", 51),
            Map.entry("gt.recipe.scannervisuals", 50), Map.entry("gt.recipe.printer", 22), Map.entry("gt.recipe.other", 71),
            Map.entry("gt.recipe.trees", 15),
            Map.entry("gt.recipe.extruder", 324_079), Map.entry("gt.recipe.bath", 66_583), Map.entry("gt.recipe.press", 64_704),
            Map.entry("gt.recipe.mixer", 64_197), Map.entry("gt.recipe.shredder", 51_971), Map.entry("gt.recipe.cutter", 27_559),
            Map.entry("gt.recipe.boxinator", 27_291), Map.entry("gt.recipe.crusher", 23_331), Map.entry("gt.recipe.hammer", 22_076),
            Map.entry("gt.recipe.smelter", 21_586), Map.entry("gt.recipe.unboxinator", 17_512), Map.entry("gt.recipe.generifier", 10_259),
            Map.entry("gt.recipe.anvil", 9228), Map.entry("gt.recipe.steamcracking", 7746), Map.entry("gt.recipe.fermenter", 7719),
            Map.entry("gt.recipe.sharpener", 7637), Map.entry("gt.recipe.melter", 6644), Map.entry("gt.recipe.loom", 6608),
            Map.entry("gt.recipe.mortar", 6372), Map.entry("gt.recipe.squeezer", 5322), Map.entry("gt.recipe.sluice", 4840),
            Map.entry("gt.recipe.welder", 4762), Map.entry("gt.recipe.canner", 4017), Map.entry("gt.recipe.sifter", 2882),
            Map.entry("gt.recipe.lathe", 2534), Map.entry("gt.recipe.rollingmill", 2438), Map.entry("gt.recipe.laserengraver", 1829),
            Map.entry("gt.recipe.distillery", 1517), Map.entry("gt.recipe.compressor", 1472), Map.entry("gt.recipe.centrifuge", 1317),
            Map.entry("mc.recipe.furnace", 1172), Map.entry("gt.recipe.implosioncompressor", 1072), Map.entry("gt.recipe.freezer", 966),
            Map.entry("gt.recipe.rollbender", 940), Map.entry("gt.recipe.polarizer", 932), Map.entry("gt.recipe.massfab", 920),
            Map.entry("gt.recipe.anvil.bend.big", 723), Map.entry("gt.recipe.injector", 638), Map.entry("gt.recipe.anvil.bend.small", 507),
            Map.entry("gt.recipe.wiremill", 455), Map.entry("gt.recipe.laminator", 426), Map.entry("gt.recipe.autoclave", 392),
            Map.entry("gt.recipe.pressurewasher", 312), Map.entry("gt.recipe.replicator", 307), Map.entry("gt.recipe.clustermill", 307),
            Map.entry("gt.recipe.electrolyzer", 290), Map.entry("gt.recipe.drying", 221), Map.entry("gt.recipe.magneticseparator", 179),
            Map.entry("gt.recipe.crystallisationcrucible", 132), Map.entry("gt.recipe.cokeoven", 124), Map.entry("gt.recipe.roaster", 115),
            Map.entry("gt.recipe.juicer", 96), Map.entry("gt.recipe.nanofab", 64), Map.entry("gt.recipe.cryomixer", 57),
            Map.entry("gt.recipe.fuels.fluidbed", 55), Map.entry("gt.recipe.fuels.burn", 49), Map.entry("gt.recipe.slicer", 33),
            Map.entry("gt.recipe.burnmixer", 29), Map.entry("gt.recipe.rollformer", 28), Map.entry("gt.recipe.fuels.engine", 21),
            Map.entry("gt.recipe.fusionreactor", 18), Map.entry("gt.recipe.lightning", 12), Map.entry("gt.recipe.fuels.hot", 12),
            Map.entry("gt.recipe.fuels.gas", 9), Map.entry("gt.recipe.distillationtower", 8), Map.entry("gt.recipe.coagulator", 5),
            Map.entry("gt.recipe.catalyticcracking", 3), Map.entry("gt.recipe.cryodistillationtower", 3));

    private record Built(RecipeIndex index, long milliseconds, ServerLevel level) {}

    private static Supplier<Built> built;

    private static synchronized Built built(MinecraftServer server) {
        if (built == null) built = Suppliers.memoize(() -> {
            ServerLevel level = TestLevels.overworld(server);
            long start = System.nanoTime();
            RecipeIndex index = RecipeIndex.build(level, ViewedMaps.all());
            return new Built(index, (System.nanoTime() - start) / 1_000_000, level);
        });
        return built.get();
    }

    @Test
    void everyMapOfTheGameHasAPage(MinecraftServer server) {
        Built built = built(server);
        for (RecipeMap map : RecipeMap.all()) {
            if (!NeiLook.of(map.settings().name()).isShown()) continue;
            assertTrue(ViewedMaps.named(map.settings().name()).isPresent(), "No page for " + map.settings().name());
        }
        for (FuelMap fuels : FuelMap.all()) assertTrue(ViewedMaps.named(fuels.name()).isPresent(), "No page for " + fuels.name());
        assertEquals(Map.of(), built.index().failures(), "Pages that could not be listed");
    }

    @Test
    void pagesHaveTheirRecipesAndMachines(MinecraftServer server) {
        RecipeIndex index = built(server).index();
        List<String> withoutMachines = new ArrayList<>();
        for (ViewedMap map : index.maps()) {
            int count = index.realCount(map);
            GregTech.LOGGER.info("The recipe viewer shows {} recipes of {} on {} entries", count, map.name(), index.count(map));
            Growth.atLeast(KNOWN.getOrDefault(map.name(), 0), count, map.name());
            if (count > 0 && map.catalysts().get().isEmpty()) withoutMachines.add(map.name());
        }
        assertEquals(List.of(), withoutMachines, "Pages with recipes but nothing that does them");
    }

    @Test
    void buildingIsQuickAndSmall(MinecraftServer server) {
        Built built = built(server);
        GregTech.LOGGER.info("The recipe viewer indexed {} recipes in {} ms, {} bytes", built.index().count(), built.milliseconds(),
                built.index().bytes());
        assertTrue(built.milliseconds() < MOST_MILLISECONDS, built.milliseconds() + " ms");
        assertTrue(built.index().bytes() < MOST_BYTES, built.index().bytes() + " bytes");
    }

    /** What a page shows for an item is a real recipe of that page, both by what it makes and by what it uses. */
    @Test
    void lookupsFindTheRecipes(MinecraftServer server) {
        RecipeIndex index = built(server).index();
        Map<String, String> wrong = new LinkedHashMap<>();
        for (ViewedMap map : index.maps()) {
            for (ShownRecipe shown : sample(index.all(map))) {
                String key = key(shown.recipe());
                for (RecipeOutput output : shown.recipe().outputs()) {
                    if (!containsKey(index.producing(map, output.item()), key)) wrong.putIfAbsent(map.name(), "making " + output.item() + ": " + key);
                }
                for (FluidStack output : shown.recipe().fluidOutputs()) {
                    if (!containsKey(index.producing(map, output.getFluid()), key)) wrong.putIfAbsent(map.name(), "making " + output + ": " + key);
                }
                for (List<ItemStack> choices : shown.choices()) {
                    for (ItemStack choice : choices) {
                        if (!containsKey(index.using(map, choice), key)) wrong.putIfAbsent(map.name(), "using " + choice + ": " + key);
                    }
                }
                for (FluidStack input : shown.recipe().fluidInputs()) {
                    if (!containsKey(index.using(map, input.getFluid()), key)) wrong.putIfAbsent(map.name(), "using " + input + ": " + key);
                }
            }
        }
        assertEquals(Map.of(), wrong);
    }

    /** Every shown recipe, with each choice in its slot, is what the machine does with exactly those ingredients. */
    @Test
    void shownRecipesAreWhatMachinesMake(MinecraftServer server) {
        Built built = built(server);
        Map<String, String> wrong = new LinkedHashMap<>();
        int checked = 0;
        for (ViewedMap map : built.index().maps()) {
            Optional<RecipeMap> machine = RecipeMap.named(map.name());
            Optional<FuelMap> fuels = FuelMap.all().stream().filter(fuel -> fuel.name().equals(map.name())).findFirst();
            for (ShownRecipe shown : sample(built.index().all(map))) {
                if (shown.isExplanation()) continue;
                for (MachineRecipe recipe : withChoices(shown)) {
                    // Loot is different every time.
                    if (map.name().equals("gt.recipe.unboxinator") && UnboxinatorRecipes.isLuck(recipe)) continue;
                    checked++;
                    String key = key(recipe);
                    boolean isMade = machine.map(recipes -> isMade(built.level(), recipes, recipe, key))
                            .or(() -> fuels.map(fuel -> fuel.find(recipe.fluidInputs().getFirst())
                                    .filter(found -> found.input().getAmount() == recipe.fluidInputs().getFirst().getAmount()
                                            && found.power() == -recipe.energyPerTick() && found.duration() == recipe.duration()).isPresent()))
                            .orElse(true);
                    if (!isMade) wrong.putIfAbsent(map.name(), key);
                }
            }
        }
        GregTech.LOGGER.info("Compared {} shown recipes with what machines make", checked);
        assertEquals(Map.of(), wrong);
    }

    /** Machines ask with their slots and tanks; blocks used by hand, such as an anvil, ask with the items alone. */
    private static boolean isMade(ServerLevel level, RecipeMap map, MachineRecipe recipe, String key) {
        MachineInputs inputs = RecipeExamples.inputsOf(recipe);
        List<MachineRecipe> found = new ArrayList<>(map.findAll(level, inputs));
        map.find(level, inputs.items()).ifPresent(found::add);
        return found.stream().anyMatch(candidate -> key(candidate).equals(key));
    }

    /** Some evenly spread recipes of a page. */
    private static List<ShownRecipe> sample(List<ShownRecipe> all) {
        if (all.size() <= SAMPLES_PER_MAP) return List.copyOf(all);
        List<ShownRecipe> sample = new ArrayList<>();
        for (int i = 0; i < SAMPLES_PER_MAP; i++) sample.add(all.get((int) ((long) i * (all.size() - 1) / (SAMPLES_PER_MAP - 1))));
        return sample;
    }

    /** The recipe, and the recipe with some other choices in the one slot that has them. */
    private static List<MachineRecipe> withChoices(ShownRecipe shown) {
        List<MachineRecipe> recipes = new ArrayList<>(List.of(shown.recipe()));
        for (int slot = 0; slot < shown.choices().size(); slot++) {
            int choices = shown.choices().get(slot).size();
            for (int i = 1; i < choices; i += Math.max(1, choices / CHOICES_PER_SLOT)) recipes.add(shown.withChoice(slot, i));
        }
        return recipes;
    }

    private static boolean containsKey(List<ShownRecipe> found, String key) {
        return found.stream().anyMatch(shown -> key(shown.recipe()).equals(key));
    }

    /** Everything that makes a recipe what it is, as text. */
    static String key(MachineRecipe recipe) {
        return recipe.inputs().stream().map(RecipeViewerTest::text).collect(Collectors.joining(",", "[", "]"))
                + recipe.outputs().stream().map(output -> text(output.item()) + "@" + output.chance()).collect(Collectors.joining(",", "->[", "]"))
                + recipe.fluidInputs().stream().map(RecipeViewerTest::text).collect(Collectors.joining(",", "+[", "]"))
                + recipe.fluidOutputs().stream().map(RecipeViewerTest::text).collect(Collectors.joining(",", "->[", "]"))
                + " " + recipe.energyPerTick() + "x" + recipe.duration();
    }

    private static String text(RecipeInput input) {
        return text(input.item()) + (input.isKept() ? " kept" : "");
    }

    private static String text(ItemStack stack) {
        return stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()) + stack.getComponentsPatch();
    }

    private static String text(FluidStack fluid) {
        return fluid.getAmount() + " " + BuiltInRegistries.FLUID.getKey(fluid.getFluid());
    }
}
