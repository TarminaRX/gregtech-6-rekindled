package gregtech.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.item.UsbData;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares machines that build things atom by atom, or out of matter, with the original, in both directions.
 *
 * <p>Scanners and replicators work out their recipes when they are needed. The two files of samples hold what the original's
 * own code answered for every material and for every item in the ore dictionary.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class FabricatorRecipesTest {
    private static final RecipeMap REPLICATOR = ReplicatorRecipes.REPLICATOR;
    private static final RecipeMap SCANNER = MolecularScannerRecipes.MOLECULAR_SCANNER;

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    @Test
    void nanoscaleFabricator(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(NanoFabricatorRecipes.NANO_FABRICATOR, HeatMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        GTSelectorTags.all().forEach(tag -> comparison.assertNothingElse(tag.toStack()));
        check(comparison, 64, Map.of());
    }

    @Test
    void matterFabricator(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(MatterFabricatorRecipes.MATTER_FABRICATOR, HeatMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        for (int tag = 0; tag < 3; tag++) comparison.assertNothingElse(GTSelectorTags.all().get(tag).toStack());
        check(comparison, 507, Map.of("storage blocks", 413));
    }

    @Test
    void replicatorOfOrganicThings(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(REPLICATOR, HeatMachineRecipesTest::groupOf);
        List<ItemStack> tags = GTSelectorTags.all().stream().map(tag -> tag.toStack()).toList();
        List<List<FluidStack>> mixtures = new ArrayList<>();
        for (String biomass : List.of("biomass", "ic2biomass")) {
            mixtures.add(List.of(fluid("neutralmatter"), fluid("chargedmatter"), fluid(biomass)));
            mixtures.add(List.of(fluid("ic2uumatter"), fluid(biomass)));
        }
        for (ItemStack first : tags) {
            comparison.assertNothingElse(first);
            for (ItemStack second : tags) {
                if (first != second) mixtures.forEach(mixture -> comparison.assertKnown(new MachineInputs(List.of(first, second), mixture)));
            }
        }
        check(comparison, 119, Map.of("food", 188));
    }

    private static FluidStack fluid(String name) {
        return new FluidStack(GTFluids.get(name), 16_000);
    }

    // Data

    private static List<JsonObject> samples(String file) {
        try (var reader = new InputStreamReader(new GZIPInputStream(FabricatorRecipesTest.class.getResourceAsStream(file)), StandardCharsets.UTF_8)) {
            return ReferenceRecipes.stream(JsonParser.parseReader(reader).getAsJsonArray()).map(sample -> sample.getAsJsonObject()).toList();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static ItemStack stick(int version) {
        return new ItemStack(GTTechnology.get(32000 + version).get());
    }

    private static ItemStack stickWith(String material) {
        return MolecularScannerRecipes.dataOf(MaterialCatalog.get().material(material)).writeTo(stick(3));
    }

    private static final List<FluidStack> MATTER = List.of(fluid("neutralmatter").copyWithAmount(1000), fluid("chargedmatter").copyWithAmount(1000));

    @Test
    void everyMaterialIsReplicatedAsInTheOriginal(MinecraftServer server) {
        Set<String> known = new HashSet<>();
        Set<String> waiting = new TreeSet<>();
        List<String> different = new ArrayList<>();
        int same = 0;
        for (JsonObject sample : samples("replicator-samples.json.gz")) {
            String material = sample.get("material").getAsString();
            if (!known.add(material)) continue; // A few have several numbers.
            Optional<ItemStack> item = Optional.of(ItemStack.EMPTY);
            if (!sample.getAsJsonArray("outputs").isEmpty()) item = OriginalItems.stackFor(sample.getAsJsonArray("outputs").get(0).getAsJsonObject());
            Optional<MachineRecipe> actual = REPLICATOR.find(null, new MachineInputs(List.of(stickWith(material), ItemStack.EMPTY, ItemStack.EMPTY), MATTER));
            if (item.isEmpty()) {
                waiting.add(material);
                assertTrue(actual.isEmpty(), material);
                continue;
            }
            List<ItemStack> items = item.filter(stack -> !stack.isEmpty()).stream().toList();
            boolean matches = actual.isPresent() && actual.get().energyPerTick() == sample.get("eut").getAsLong()
                    && actual.get().duration() == sample.get("duration").getAsLong()
                    && ItemStack.listMatches(items, actual.get().outputs().stream().map(RecipeOutput::item).toList())
                    && amounts(sample, "fluidInputs").equals(amounts(actual.get().fluidInputs()))
                    && amounts(sample, "fluidOutputs").equals(amounts(actual.get().fluidOutputs()))
                    && actual.get().inputs().size() == 1 && actual.get().inputs().getFirst().isKept();
            if (matches) same++;
            else different.add(sample + " was " + actual);
        }
        assertEquals("", String.join("\n", different.stream().limit(20).toList()), different.size() + " are different");
        assertEquals(Set.of("Rainbowood", "Wood", "WoodTreated"), waiting, "Planks that do not exist yet");
        assertEquals(known.size() - waiting.size(), same);
        for (Material material : MaterialCatalog.get().materials()) {
            if (!known.contains(material.name())) assertTrue(ReplicatorRecipes.recipe(material, stick(3)).isEmpty(), material.name());
        }
    }

    private static Map<Object, Integer> amounts(JsonObject sample, String key) {
        Map<Object, Integer> amounts = new HashMap<>();
        ReferenceRecipes.stream(sample.getAsJsonArray(key)).map(fluid -> fluid.getAsJsonObject())
                .forEach(fluid -> amounts.put(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt()));
        return amounts;
    }

    private static Map<Object, Integer> amounts(List<FluidStack> fluids) {
        Map<Object, Integer> amounts = new HashMap<>();
        fluids.forEach(fluid -> amounts.put(fluid.getFluid(), fluid.getAmount()));
        return amounts;
    }

    @Test
    void everyItemIsScannedAsInTheOriginal(MinecraftServer server) {
        record Scan(String material, long duration) {}
        Map<Item, Scan> expected = new HashMap<>();
        Map<String, Integer> missing = new TreeMap<>();
        for (JsonObject sample : samples("scanner-samples.json.gz")) {
            Scan scan = new Scan(sample.get("material").getAsString(), sample.get("duration").getAsLong());
            List<Item> items = OriginalItems.itemsFor(sample);
            if (items.isEmpty()) missing.merge(HeatMachineRecipesTest.groupOf(sample), 1, Integer::sum);
            items.forEach(item -> expected.put(item, scan));
        }
        List<String> different = new ArrayList<>();
        int same = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR || GTTechnology.entries().stream().anyMatch(entry -> GTTechnology.get(entry.id()).get() == item)) continue;
            Optional<MachineRecipe> recipe = SCANNER.find(null, new MachineInputs(List.of(new ItemStack(item, 64), stick(3)), List.of()));
            Scan actual = recipe.map(found -> {
                assertEquals(512, found.energyPerTick());
                assertEquals(List.of(1, 1), found.inputs().stream().map(RecipeInput::usedCount).toList());
                ItemStack written = found.outputs().getFirst().item();
                assertEquals(1, written.getCount());
                assertEquals(3, UsbData.of(written).orElseThrow().tier());
                return new Scan(UsbData.of(written, UsbData.MATERIAL).orElseThrow().getString("material"), found.duration());
            }).orElse(null);
            if (Objects.equals(expected.get(item), actual)) {
                if (actual != null) same++;
            } else {
                different.add(item + " should be " + expected.get(item) + " and was " + actual);
            }
        }
        assertEquals("", String.join("\n", different.stream().limit(40).toList()), different.size() + " are different, " + same + " the same, missing " + missing);
        assertEquals(expected.size(), same);
        assertEquals(30_003, same);
        assertEquals(Map.of("block.sands", 3, "food", 10, "machines, wires and bushes", 66, "shapes of rocks", 17, "storage blocks", 2667, "wood", 5), missing);
    }

    @Test
    void onlyGoodSticksWork(MinecraftServer server) {
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 5);
        for (int version : List.of(1, 2)) assertTrue(scan(iron, stick(version)).isEmpty(), "USB " + version);
        for (int version : List.of(3, 4)) {
            assertEquals("Iron", materialOn(scan(iron, stick(version)).orElseThrow()));
            assertEquals("Iron", materialOn(scan(stick(version), iron).orElseThrow()), "The order does not matter");
        }
        for (int other : List.of(32013, 32023)) assertTrue(scan(iron, new ItemStack(GTTechnology.get(other).get())).isEmpty(), "Cables and drives");
        assertTrue(scan(stick(3), stick(3)).isEmpty());

        // New data replaces old data, but a name stays.
        ItemStack named = stickWith("Gold");
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        ItemStack written = scan(iron, named).orElseThrow();
        assertEquals("Iron", materialOn(written));
        assertEquals("Mine", written.getHoverName().getString());

        assertTrue(SCANNER.accepts(null, iron) && SCANNER.accepts(null, stick(3)) && SCANNER.accepts(null, stick(4)));
        assertFalse(SCANNER.accepts(null, stick(2)) || SCANNER.accepts(null, new ItemStack(Items.APPLE)));
    }

    private static Optional<ItemStack> scan(ItemStack first, ItemStack second) {
        return SCANNER.find(null, new MachineInputs(List.of(first, second), List.of())).map(recipe -> recipe.outputs().getFirst().item());
    }

    private static String materialOn(ItemStack stick) {
        return UsbData.of(stick, UsbData.MATERIAL).orElseThrow().getString("material");
    }

    @Test
    void replicatorsReadTheFirstGoodStick(MinecraftServer server) {
        assertEquals(Optional.of(Items.IRON_INGOT), replicate(stickWith("Iron"), stickWith("Gold")));
        assertEquals(Optional.of(Items.IRON_INGOT), replicate(stick(2), stickWith("Iron")));
        assertEquals(Optional.empty(), replicate(stick(3), stickWith("Iron")), "The first one is empty");
        assertEquals(Optional.empty(), replicate(new UsbData(1, UsbData.BLUEPRINT, new CompoundTag()).writeTo(stick(3))));
        // Fixed recipes come first.
        ItemStack tag = GTSelectorTags.all().getFirst().toStack();
        MachineInputs both = new MachineInputs(List.of(stickWith("Iron"), tag), List.of(MATTER.getFirst(), MATTER.getLast(), new FluidStack(GTFluids.get("molten.redstone"), 36)));
        assertEquals("gemChipped", MaterialItemLookup.contentOf(REPLICATOR.find(null, both).orElseThrow().outputs().getFirst().item()).orElseThrow().form().name());
        // Iron takes 26 protons and 30 neutrons.
        assertTrue(REPLICATOR.find(null, new MachineInputs(List.of(stickWith("Iron")), List.of(MATTER.getFirst(), MATTER.getLast().copyWithAmount(25)))).isEmpty());
        assertTrue(Stream.of("neutralmatter", "chargedmatter", "biomass").allMatch(name -> REPLICATOR.accepts(null, fluid(name))));
        assertFalse(REPLICATOR.accepts(null, fluid("water")));
        assertTrue(REPLICATOR.accepts(null, stick(3)));
    }

    private static Optional<Item> replicate(ItemStack... sticks) {
        return REPLICATOR.find(null, new MachineInputs(List.of(sticks), MATTER)).map(recipe -> recipe.outputs().getFirst().item().getItem());
    }
}
