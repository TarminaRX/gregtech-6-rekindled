package gregtech.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.Dynamic;
import gregtech.fluid.FluidContainers;
import gregtech.machine.tank.BarrelItem;
import gregtech.machine.tank.MeasuringPotItem;
import gregtech.recipe.RecipeComparison.Facts;
import gregtech.registry.GTBottles;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTanks;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares canning machines, injectors and electrolyzers with the export, in both directions, and tries tanks on the first. */
@ExtendWith(EphemeralTestServerProvider.class)
class CannerRecipesTest {
    private static final int PLENTY = 1_000_000;
    /** The numeric names of 1.7.10 were gone by then, but damage values still told potions apart. */
    private static final int VERSION_WITH_DAMAGE_VALUES = 100;
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";

    /** What kind of thing an item is that the port does not have yet. */
    private static String groupOf(JsonObject stack) {
        String name = stack.get("item").getAsString();
        int meta = stack.get("meta").getAsInt();
        if (name.equals(BOTTLES)) return "bottles";
        if (name.endsWith("multiitem.cans") || name.endsWith("multiitem.food")) return "food";
        // The empty can has a number between those of tools.
        if (name.endsWith("multiitem.randomtools")) return meta == 998 ? "food" : meta < 3000 ? "spray cans" : "lighters and geiger counters";
        if (name.endsWith("multitileentity")) return meta < 10_000 ? "reactor rods" : "power cells";
        if (name.contains("block.planks")) return "wood";
        if (name.contains("glass")) return "glass";
        if (name.endsWith("cfoam.fresh")) return "construction foam";
        return name.endsWith("storage.dust") ? "storage blocks" : RecipeComparison.shortName(stack);
    }

    @Test
    void canningMachine(MinecraftServer server) {
        Map<String, Integer> missing = new TreeMap<>();
        Set<String> differences = new TreeSet<>();
        Set<Facts> known = new HashSet<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.fixed("canner")) {
            assertEquals(0, ReferenceRecipes.stream(recipe.getAsJsonArray("chances")).filter(chance -> chance.getAsInt() < RecipeOutput.CERTAIN).count());
            List<ItemStack> inputs = stacks(server, recipe, "inputs", missing);
            List<ItemStack> outputs = inputs.isEmpty() ? List.of() : stacks(server, recipe, "outputs", missing);
            if (inputs.isEmpty() || outputs.isEmpty() && !recipe.getAsJsonArray("outputs").isEmpty()) continue;
            MachineRecipe expected = new MachineRecipe(inputs.stream().map(RecipeInput::used).toList(), outputs.stream().map(RecipeOutput::certain).toList(),
                    fluids(recipe, "fluidInputs"), fluids(recipe, "fluidOutputs"), recipe.get("eut").getAsLong(), recipe.get("duration").getAsLong());
            known.add(Facts.of(expected));
            Optional<MachineRecipe> actual = CannerRecipes.CANNER.find(null, new MachineInputs(inputs, expected.fluidInputs()));
            if (actual.isPresent() && Facts.of(actual.get()).equals(Facts.of(expected)) && haveSameOutputs(actual.get(), outputs)) same++;
            else differences.add(expected + "\n    but was " + actual);
        }
        assertEquals("", String.join("\n", differences.stream().limit(12).toList()), differences.size() + " differ");
        assertEquals(Map.of("bottles", 404, "food", 117, "lighters and geiger counters", 6, "long leaping", 2, "power cells", 4,
                "reactor rods", 25, "spray cans", 498, "storage blocks", 20), missing);
        assertEquals(2533, same);

        // The other way round. A machine with every fluid in it shows everything that an item can be used for.
        List<FluidStack> everyFluid = everyFluid(CannerRecipes.CANNER);
        ItemStack emptyTube = MaterialItemLookup.stack("chemtube", MaterialCatalog.get().material("Empty"), 64);
        for (ItemStack stack : everyItem(server).toList()) {
            if (stack.getItem() instanceof BarrelItem || stack.getItem() instanceof MeasuringPotItem) continue;
            // Only containers that can be empty have a use for a fluid.
            boolean canBeFilled = CannerRecipes.CANNER.findAll(null, new MachineInputs(List.of(stack), List.of())).isEmpty()
                    && CannerRecipes.CANNER.accepts(null, stack);
            for (MachineInputs inputs : List.of(new MachineInputs(List.of(stack), canBeFilled ? everyFluid : List.of()), new MachineInputs(List.of(stack, emptyTube), List.of()))) {
                for (MachineRecipe found : CannerRecipes.CANNER.findAll(null, inputs)) {
                    if (!known.contains(Facts.of(found))) differences.add(Facts.of(found).toString());
                }
            }
        }
        assertEquals("", String.join("\n", differences.stream().limit(12).toList()), differences.size() + " unknown");
    }

    private static boolean haveSameOutputs(MachineRecipe recipe, List<ItemStack> outputs) {
        for (int i = 0; i < outputs.size(); i++) if (!ItemStack.matches(outputs.get(i), recipe.outputs().get(i).item())) return false;
        return true;
    }

    /** Potions differ only in their components, so they are not among the items. */
    private static Stream<ItemStack> everyItem(MinecraftServer server) {
        return Stream.concat(BuiltInRegistries.ITEM.stream().map(item -> new ItemStack(item, 64)),
                BuiltInRegistries.POTION.holders().flatMap(potion -> Stream.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)
                        .map(item -> PotionContents.createItemStack(item, potion)))).filter(stack -> !stack.isEmpty());
    }

    private static List<FluidStack> everyFluid(RecipeMap map) {
        return BuiltInRegistries.FLUID.stream().filter(fluid -> GTFluids.definitionOf(fluid).isPresent() && fluid.defaultFluidState().isSource())
                .map(fluid -> new FluidStack(fluid, PLENTY)).filter(fluid -> map.accepts(null, fluid)).toList();
    }

    private static List<ItemStack> stacks(MinecraftServer server, JsonObject recipe, String side, Map<String, Integer> missing) {
        List<ItemStack> stacks = new ArrayList<>();
        for (var element : recipe.getAsJsonArray(side)) {
            JsonObject old = element.getAsJsonObject();
            Optional<ItemStack> stack = stackFor(server, old, recipe);
            // They were the same as short ones in the original, and FluidContainers does not know them.
            if (stack.filter(potion -> isLongLeaping(potion) && FluidContainers.contentsOf(potion).isEmpty()).isPresent()) {
                missing.merge("long leaping", 1, Integer::sum);
                return List.of();
            }
            if (stack.isEmpty()) {
                missing.merge(groupOf(old), 1, Integer::sum);
                return List.of();
            }
            stacks.add(stack.get());
        }
        return stacks;
    }

    private static boolean isLongLeaping(ItemStack stack) {
        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.LONG_LEAPING);
    }

    private static Optional<ItemStack> stackFor(MinecraftServer server, JsonObject old, JsonObject recipe) {
        String name = old.get("item").getAsString();
        if (name.equals("minecraft:potion")) return Optional.of(potion(server, old.get("meta").getAsInt()));
        if (!name.equals(BOTTLES)) return OriginalItems.stackFor(old);
        JsonArray fluids = recipe.getAsJsonArray(recipe.getAsJsonArray("fluidInputs").isEmpty() ? "fluidOutputs" : "fluidInputs");
        String fluid = fluids.get(0).getAsJsonObject().get("fluid").getAsString();
        if (fluid.equals("mercury")) return Optional.of(GTTanks.MERCURY_BOTTLE.toStack());
        return Optional.ofNullable(GTBottles.byFluid().get(fluid)).map(bottle -> bottle.toStack());
    }

    /** Minecraft itself knows what the damage value of a potion meant. */
    private static ItemStack potion(MinecraftServer server, int damage) {
        CompoundTag old = new CompoundTag();
        old.putString("id", "minecraft:potion");
        old.putByte("Count", (byte) 1);
        old.putShort("Damage", (short) damage);
        old.put("tag", new CompoundTag());
        Tag converted = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, (Tag) old),
                VERSION_WITH_DAMAGE_VALUES, SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getValue();
        return ItemStack.parse(server.registryAccess(), converted).orElseThrow();
    }

    private static List<FluidStack> fluids(JsonObject recipe, String key) {
        return ReferenceRecipes.stream(recipe.getAsJsonArray(key)).map(fluid -> fluid.getAsJsonObject())
                .map(fluid -> new FluidStack(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt())).toList();
    }

    @Test
    void injector(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(InjectorRecipes.INJECTOR, CannerRecipesTest::groupOf);
        assertEquals(Map.of("construction foam", 48, "glass", 448, "wood", 66), comparison.missing());
        assertEquals(76, comparison.assertSame());
        assertNoOtherPairs(InjectorRecipes.INJECTOR, comparison);
    }

    @Test
    void electrolyzer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(ElectrolyzerRecipes.ELECTROLYZER, CannerRecipesTest::groupOf);
        assertEquals(Map.of("storage blocks", 21), comparison.missing());
        assertEquals(269, comparison.assertSame());
        assertNoOtherPairs(ElectrolyzerRecipes.ELECTROLYZER, comparison);
        // Neither water nor salt is lost to the other.
        ItemStack tag = GTSelectorTags.all().getFirst().toStack();
        FluidStack water = new FluidStack(GTFluids.get("ic2distilledwater"), 3000);
        assertEquals(1, ElectrolyzerRecipes.ELECTROLYZER.findAll(null, new MachineInputs(List.of(tag, ItemStack.EMPTY), List.of(water))).size());
        assertTrue(ElectrolyzerRecipes.ELECTROLYZER.find(null, new MachineInputs(List.of(ItemStack.EMPTY, ItemStack.EMPTY), List.of(water))).isEmpty());
    }

    /** Tries all pairs of items that are part of any recipe, together with all fluids at once. */
    private static void assertNoOtherPairs(RecipeMap map, RecipeComparison comparison) {
        List<FluidStack> fluids = everyFluid(map);
        List<ItemStack> items = BuiltInRegistries.ITEM.stream().map(item -> new ItemStack(item, 64)).filter(stack -> !stack.isEmpty() && map.accepts(null, stack)).toList();
        comparison.assertKnown(new MachineInputs(List.of(), fluids));
        for (int first = 0; first < items.size(); first++) {
            for (int second = first; second < items.size(); second++) {
                comparison.assertKnown(new MachineInputs(List.of(items.get(first), items.get(second)), fluids));
            }
        }
    }

    @Test
    void tanksAreFilledCompletelyOrNotAtAll(MinecraftServer server) {
        ItemStack drum = stack("drum/bronze");
        int capacity = FluidContainers.fill(drum, water(PLENTY)).orElseThrow().amount();
        assertTrue(find(drum, water(capacity - 1)).isEmpty());
        MachineRecipe filling = find(drum, water(capacity + 5)).orElseThrow();
        assertEquals(capacity, filling.fluidInputs().getFirst().getAmount());
        assertEquals(capacity / 64, filling.duration());
        assertEquals(16, filling.energyPerTick());
        ItemStack full = filling.outputs().getFirst().item();
        assertTrue(FluidStack.matches(water(capacity), FluidContainers.contentsOf(full)));

        // A full one is emptied, whatever else there is.
        MachineRecipe emptying = find(full, water(capacity)).orElseThrow();
        assertTrue(FluidStack.matches(water(capacity), emptying.fluidOutputs().getFirst()));
        assertTrue(ItemStack.matches(drum, emptying.outputs().getFirst().item()));
        assertEquals(capacity / 64, emptying.duration());
    }

    /** Nobody ever tops one up. */
    @Test
    void whatIsLeftInATankComesOut(MinecraftServer server) {
        ItemStack pot = GTTanks.measuringPots().getFirst().toStack();
        ItemStack some = FluidContainers.fill(pot, water(77)).orElseThrow().container();
        MachineRecipe emptying = find(some, water(PLENTY)).orElseThrow();
        assertEquals(77, emptying.fluidOutputs().getFirst().getAmount());
        assertEquals(16, emptying.duration());
        assertTrue(ItemStack.matches(pot, emptying.outputs().getFirst().item()));
    }

    @Test
    void tanksRefuseWhatTheyCannotHold(MinecraftServer server) {
        FluidStack acid = new FluidStack(GTFluids.get("sulfuricacid"), PLENTY);
        assertTrue(find(stack("drum/bronze"), acid).isEmpty());
        assertTrue(CannerRecipes.CANNER.accepts(null, acid), "There could be a better one");
        assertTrue(CannerRecipes.CANNER.accepts(null, stack("drum/bronze")));
        assertFalse(CannerRecipes.CANNER.accepts(null, new ItemStack(Items.DIRT)));
        assertFalse(CannerRecipes.CANNER.accepts(null, PotionContents.createItemStack(Items.POTION, Potions.TURTLE_MASTER)));
    }

    /** The original waits for more water, and does not look at the second slot. */
    @Test
    void anUnfinishedBucketComesFirst(MinecraftServer server) {
        ItemStack drum = stack("drum/bronze");
        ItemStack full = FluidContainers.fill(drum, water(PLENTY)).orElseThrow().container();
        ItemStack bucket = new ItemStack(Items.BUCKET);
        assertEquals(Optional.empty(), CannerRecipes.CANNER.find(null, new MachineInputs(List.of(bucket, full), List.of(water(999)))));
        assertTrue(CannerRecipes.CANNER.find(null, new MachineInputs(List.of(bucket, full), List.of(water(1000)))).orElseThrow().outputs().getFirst().item().is(Items.WATER_BUCKET));
        assertTrue(CannerRecipes.CANNER.find(null, new MachineInputs(List.of(bucket, full), List.of(FluidStack.EMPTY))).orElseThrow().outputs().getFirst().item().is(drum.getItem()));
    }

    /** They say that they do not need a machine. */
    @Test
    void cellsOfBatteriesAreFilledByHand(MinecraftServer server) {
        Map<String, FluidStack> fillings = Map.of("lead_acid", new FluidStack(GTFluids.get("sulfuricacid"), 2000),
                "alkaline", new FluidStack(GTFluids.get("ic2distilledwater"), 1000), "nickel_cadmium", new FluidStack(GTFluids.get("ic2distilledwater"), 1000),
                "lithium_cobalt", new FluidStack(GTFluids.get("hydrochloricacid"), 2000), "lithium_manganese", new FluidStack(GTFluids.get("hydrogenfluoride"), 2000));
        fillings.forEach((kind, fluid) -> {
            ItemStack empty = stack("battery_cell/" + kind + "/empty");
            assertTrue(FluidContainers.contentsOf(empty).isEmpty());
            assertTrue(FluidContainers.fill(empty, fluid.copyWithAmount(fluid.getAmount() - 1)).isEmpty());
            assertTrue(FluidContainers.fill(empty, new FluidStack(GTFluids.get("lubricant"), PLENTY)).isEmpty());
            FluidContainers.Filled filled = FluidContainers.fill(empty, fluid.copyWithAmount(PLENTY)).orElseThrow();
            assertEquals(fluid.getAmount(), filled.amount());
            assertTrue(ItemStack.matches(stack("battery_cell/" + kind + "/filled"), filled.container()));
            assertTrue(FluidStack.matches(fluid, FluidContainers.contentsOf(filled.container())));
            assertTrue(FluidContainers.drain(filled.container(), fluid.getAmount()).orElseThrow().isEmpty(), "It breaks");
        });
    }

    private static Optional<MachineRecipe> find(ItemStack stack, FluidStack fluid) {
        return CannerRecipes.CANNER.find(null, new MachineInputs(List.of(stack, ItemStack.EMPTY), List.of(fluid)));
    }

    private static FluidStack water(int amount) {
        return new FluidStack(GTFluids.get("water"), amount);
    }

    private static ItemStack stack(String path) {
        Item item = BuiltInRegistries.ITEM.getOptional(gregtech.GregTech.id(path)).orElseThrow();
        return new ItemStack(item);
    }
}
