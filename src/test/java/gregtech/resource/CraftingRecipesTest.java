package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.block.mortar.MortarType;
import gregtech.energy.ElectricPort;
import gregtech.machine.electric.BatteryItem;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.pipe.ConnectorItem;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBottles;
import gregtech.registry.GTClayware;
import gregtech.registry.GTMachines;
import gregtech.registry.GTMortars;
import gregtech.registry.GTRotation;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTSteamMachines;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.OriginalTools;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import gregtech.wire.WireBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts everything the port has a recipe for with the exported recipes of the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class CraftingRecipesTest {
    /** The forms whose recipes are generated. */
    private static final Set<String> FORMS = Set.of(
            "stick", "stickLong", "bolt", "screw", "ring", "plateGem", "gearGt", "gearGtSmall", "rotor",
            "casingMachine", "casingMachineDouble", "casingMachineQuadruple", "casingMachineDense",
            "toolHeadArrow", "toolHeadHammer", "toolHeadFile", "toolHeadScrewdriver", "toolHeadSaw", "toolHeadBuzzSaw", "toolHeadChisel",
            "toolHeadSword", "toolHeadShovel", "toolHeadPickaxe", "toolHeadAxe", "toolHeadHoe",
            "lens", "round", "wireGt01", "wireFine", "plateTiny", "plateGemTiny",
            "pipeTiny", "pipeSmall", "pipeMedium", "pipeLarge", "pipeHuge", "pipeQuadruple", "pipeNonuple");
    private static final Map<String, MaterialToolItem> TOOLS = Map.ofEntries(
            Map.entry("craftingToolHardHammer", GTTools.HARD_HAMMER.get()),
            Map.entry("craftingToolSoftHammer", GTTools.SOFT_HAMMER.get()),
            Map.entry("craftingToolFile", GTTools.FILE.get()),
            Map.entry("craftingToolSaw", GTTools.SAW.get()),
            Map.entry("craftingToolSawAxe", GTTools.AXE.get()),
            Map.entry("craftingToolWrench", GTTools.WRENCH.get()),
            Map.entry("craftingToolScrewdriver", GTTools.SCREWDRIVER.get()),
            Map.entry("craftingToolChisel", GTTools.CHISEL.get()),
            Map.entry("craftingToolWireCutter", GTTools.WIRE_CUTTER.get()),
            Map.entry("craftingToolHandDrill", GTTools.HAND_DRILL.get()),
            Map.entry("craftingToolKnife", GTTools.KNIFE.get()),
            Map.entry("craftingToolRollingPin", GTTools.ROLLING_PIN.get()),
            Map.entry("craftingToolBendingCylinder", GTTools.BENDING_CYLINDER.get()));
    /** The newest machines, whose recipes are still being written. */
    private static final Set<String> BEING_WRITTEN = Set.of("nanoscale_fabricator", "matter_fabricator", "matter_replicator", "molecular_scanner",
            "plantalyzer", "bumblelyzer");
    private static final int BENDING_CYLINDERS = 200;
    /** Five sizes of 35 materials, and two kinds of bundles of all 40. */
    private static final int PIPES = 5 * 35 + 2 * 40;
    private static final int PUSH_MACHINES = 5 * 4;
    private static final int FORMING_MACHINES = 8 * 4;
    /** Lenses, tiny plates of gems and of everything else, rounds and fine wire. */
    private static final int SMALL_PIECES = 120 + 623 + 443 + 345 + 219;
    /** Tool heads and the panes themselves, which are the gem plates of glass. */
    private static final int MADE_OF_GLASS_PANES = 6 + 4;
    /** Tiny plates and rounds from planks and the wooden button. */
    private static final int SMALL_PIECES_OF_MISSING_THINGS = 38 + 35;
    /** With the empty one for food, and copper wiring. */
    private static final int MOLDS = 6 + 3 + 1;
    /** Gears, small gears and rotors. */
    private static final int GEARS_AND_ROTORS = 212 + 318 + 206;
    private static final int WIRE_CUTTERS = 317;
    private static final int BUZZSAW_BLADES = 313;
    /** Extruder shapes for high and low heat, and selector tags. */
    private static final int FOR_MACHINES = 2 * 32 + 25;
    /** Nine kinds in four tiers and two with only one. */
    private static final int HEAT_MACHINES = 9 * 4 + 2;
    /** Those that shred, wash, mix and weave. */
    private static final int SPINNING_MACHINES = 7 * 4;
    /** Single ones from a plate. */
    private static final int WIRES = 29;
    /** Seven kinds in five tiers, and transformers in nine. */
    private static final int ELECTRIC_MACHINES = 6 * 5 + 9;
    /** Rods, plates and the like, which are cut from energium crystals. */
    private static final int PARTS_OF_CRYSTALS = 20 + 6;
    /** Seven motors, pumps, conveyors and pistons each, some in two ways. */
    private static final int COMPONENTS = 42 + 4 * 7;
    /** Ten machines for magnetism and ten for light, the bath, everything with USB, and solar panels. */
    private static final int FOR_ELECTRICITY = 10 + 10 + 1 + 12 + 2;
    /** Three machines in five tiers, batteries and their cells, both sizes of box for them, lasers and the tube in them, and the socket of crystal processors. */
    private static final int WITH_CIRCUITS = 3 * 5 + 25 + 5 + 2 * 7 + 5 + 1 + 1;
    /** Electric mixers, looms and sifters, slicers and lightning processors. */
    private static final int ELECTRIC_TWINS = 5 * 5;
    /** What a slicer cuts with. */
    private static final int SLICER_BLADES = 8;
    /** Rings of wax and rubber, and the machines that take only time. */
    private static final int RUBBER = 9 + 3;
    /** Boxinators, unboxinators, autocrafters, printers and scanners. */
    private static final int PACKING_AND_PRINTING = 5 * 5;
    /** Freezers and cryo mixers. */
    private static final int COLD_MACHINES = 2 * 5;
    private static final int THERMOMETER_ID = 10_000;
    /** Axles, gearboxes and the like by their number in the original. */
    private static final Map<Integer, DeferredBlock<?>> TURNING_BLOCKS = GTRotation.all().entrySet().stream()
            .collect(Collectors.toMap(entry -> entry.getKey().id(), Map.Entry::getValue));
    private static final List<String> TREES = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak");
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed())
            .toList();

    /** An item of every group in the original's OreDictionary, by names such as {@code plateAnyCopper}. */
    private final Map<String, ItemStack> groups = new HashMap<>();

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> entry.get("name").getAsString().contains("Any")).forEach(
                entry -> materialItems(entry).findFirst().ifPresent(item -> groups.put(entry.get("name").getAsString(), item)));

        Map<String, Integer> same = new TreeMap<>();
        Map<String, Integer> missingItems = new TreeMap<>();
        Map<String, Integer> different = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", CraftingRecipesTest::isCovered)) {
            ItemStack expected = output(recipe.getAsJsonObject("output")).orElseThrow();
            String kind = BuiltInRegistries.ITEM.getKey(expected.getItem()).getPath().replaceAll("/.*", "");
            Optional<ItemStack[]> grid = grid(recipe.getAsJsonArray("inputs"));
            if (grid.isEmpty()) {
                missingItems.merge(kind, 1, Integer::sum);
                continue;
            }
            ItemStack result = Crafting.craft(
                    server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.get());
            (ItemStack.matches(expected, result) ? same : different).merge(kind, 1, Integer::sum);
            if (result.getItem() instanceof MaterialToolItem) {
                assertEquals(OriginalTools.durability(recipe.getAsJsonObject("output")), ToolWear.maximum(result));
            }
        }
        // Known gaps, see docs/PARITY.md: sticks straight from planks, and flint arrow heads.
        assertEquals(Map.of("stick", 8, "tool_head_arrow", 1), different.entrySet().stream().filter(entry -> !BEING_WRITTEN.contains(entry.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        // Mostly wood that does not exist yet. Five wooden pipes are missing as well. Wooden barrels also take glue, and
        // taps and funnels a small bending cylinder. Gears of
        // stone and other wood need their blocks, and four wooden things that turn need treated planks or a beam.
        assertEquals(221 + 68 + 5 + 7 + 4 + 4 + 80 + 54 + 4 + SMALL_PIECES_OF_MISSING_THINGS + 2 * 5, missingItems.values().stream().mapToInt(Integer::intValue).sum(), missingItems.toString());
        assertEquals(14_949 + 24 + 6 + 26 + 28 + 344 + BENDING_CYLINDERS + PIPES + WIRE_CUTTERS + BUZZSAW_BLADES + FOR_MACHINES + HEAT_MACHINES
                + PUSH_MACHINES + MOLDS + FORMING_MACHINES + SPINNING_MACHINES + SMALL_PIECES + MADE_OF_GLASS_PANES + GEARS_AND_ROTORS + TURNING_BLOCKS.size() - 4
                + WIRES + ELECTRIC_MACHINES + PARTS_OF_CRYSTALS + COMPONENTS + FOR_ELECTRICITY + WITH_CIRCUITS + ELECTRIC_TWINS + SLICER_BLADES + RUBBER + COLD_MACHINES + PACKING_AND_PRINTING, same.values().stream().mapToInt(Integer::intValue).sum(), same.toString());

        // The other way round: nothing that the original does not have. One of our recipes makes blaze rods, and
        // the gem plates of glass are panes, for which vanilla has a recipe as well.
        same.merge("stick", same.remove("blaze_rod"), Integer::sum);
        assertEquals(4, same.remove("glass_pane"));
        same.merge("plate_gem", 3, Integer::sum);
        same.merge("ring", -9, Integer::sum); // RubberCrafting makes those of wax and rubber.
        generatedFrom(ToolData.create()).forEach((kind, count) -> assertEquals(same.get(kind), count, kind));
    }

    @Test
    void bundlesOfPipesComeApart(MinecraftServer server) {
        List<JsonObject> recipes = ReferenceRecipes.readMatching("crafting.json.gz", recipe ->
                recipe.get("type").getAsString().equals("shapeless") && recipe.has("output")
                        && output(recipe.getAsJsonObject("output")).filter(stack -> stack.getItem() instanceof ConnectorItem).isPresent());
        assertEquals(2 * 40, recipes.size());
        for (JsonObject recipe : recipes) {
            ItemStack bundle = materialItem(recipe.getAsJsonArray("inputs").get(0).getAsJsonObject());
            ItemStack expected = output(recipe.getAsJsonObject("output")).orElseThrow();
            assertTrue(ItemStack.matches(expected, Crafting.craft(server, 1, 1, bundle)), expected.toString());
        }
        // Nothing beyond what the original has.
        Map<ResourceLocation, String> files = new HashMap<>();
        PipeData.addTo(files);
        assertEquals(PIPES + recipes.size(), files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count());
    }

    /** Bundling wires is a rule for pieces, which has a test of its own. */
    @Test
    void thinWiresAreWrappedInRubber(MinecraftServer server) {
        int cables = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.get("type").getAsString().equals("shapeless")
                && recipe.has("output") && recipe.getAsJsonObject("output").has("prefix")
                && recipe.getAsJsonObject("output").get("prefix").getAsString().startsWith("cableGt"))) {
            ItemStack expected = materialItem(recipe.getAsJsonObject("output"));
            if (expected.isEmpty()) continue;
            ItemStack[] grid = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(input -> ingredient(input.getAsJsonObject()))
                    .map(stack -> stack.isEmpty() ? MaterialItemLookup.stack("plate", MaterialCatalog.get().material("Rubber"), 1) : stack)
                    .toArray(ItemStack[]::new);
            assertTrue(ItemStack.matches(expected, Crafting.craft(server, 2, 1, grid)), expected.toString());
            cables++;
        }
        assertEquals(2 * 28, cables);
        // Nothing beyond what the original has.
        Map<ResourceLocation, String> files = new HashMap<>();
        WireData.addTo(files);
        assertEquals(WIRES + cables, files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count());
    }

    /** The place of the tool decides, so these must not work mirrored like all others. */
    @Test
    void selectorTagsTurnLikeADial(MinecraftServer server) {
        ItemStack driver = GTTools.SCREWDRIVER.get().create(ToolMaterials.of("Steel", "Wood"));
        ItemStack tag = GTSelectorTags.all().get(5).toStack();
        ItemStack none = ItemStack.EMPTY;
        assertTrue(Crafting.craft(server, 2, 2, driver, none, none, tag).is(GTSelectorTags.all().get(1)));
        assertTrue(Crafting.craft(server, 2, 2, none, driver, tag, none).is(GTSelectorTags.all().get(3)));
        assertTrue(Crafting.craft(server, 3, 3, none, none, tag, driver, none, none, none, none, none).is(GTSelectorTags.all().get(16)));
        assertTrue(Crafting.craft(server, 1, 1, tag).is(GTSelectorTags.all().getFirst()));
        Map<ResourceLocation, String> files = new HashMap<>();
        TechnologyData.addTo(files);
        assertEquals(MOLDS, files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count());
    }

    /** The number of ordinary recipes for each kind of item. Recipes for tools from rocks stand for many each. */
    private static Map<String, Integer> generatedFrom(Map<ResourceLocation, String> files) {
        Map<String, Integer> generated = new TreeMap<>();
        files.forEach((file, content) -> {
            if (!file.getPath().startsWith("recipe/") || !content.contains("minecraft:crafting_shaped")) return;
            String kind = file.getPath().split("/")[1].replace(".json", "");
            if (!kind.contains("_from_")) generated.merge(kind, 1, Integer::sum);
        });
        generated.computeIfPresent("knife", (kind, count) -> count + 2 * 4); // Flint and obsidian on four handles.
        return generated;
    }

    /** Every form of a group is a tag of its own, and has to contain what the original accepted. */
    @Test
    void groupsHaveTheSameMembersAsInTheOriginal(MinecraftServer server) {
        Set<String> names = Stream.of(MaterialGroup.values()).map(MaterialGroup::originalName).collect(Collectors.toSet());
        int compared = 0;
        for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz",
                candidate -> names.stream().anyMatch(candidate.get("name").getAsString()::endsWith))) {
            String name = entry.get("name").getAsString();
            for (String group : names) {
                Optional<MaterialForm> form = MaterialCatalog.get().forms().stream()
                        .filter(MaterialForm::hasItem)
                        .filter(candidate -> name.equals(candidate.name() + group)).findFirst();
                if (form.isEmpty()) continue;
                Set<Item> expected = materialItems(entry).map(ItemStack::getItem).collect(Collectors.toSet());
                if (expected.isEmpty()) continue;
                Set<Item> actual = new HashSet<>();
                BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, MaterialItemTags.tagOf(form.get(), group)))
                        .forEach(item -> actual.add(item.value()));
                // These did not exist in 1.7.10.
                actual.removeAll(Set.of(Items.COPPER_INGOT, Items.RAW_COPPER, Items.IRON_NUGGET, Items.RAW_IRON));
                assertEquals(expected, actual, name);
                compared++;
            }
        }
        assertEquals(576, compared);
    }

    /** The groups that only matter in one form are files, which could be wrong or out of date. */
    @Test
    void mortarsAcceptEveryPestleOfTheOriginal(MinecraftServer server) {
        Map<String, String> tags = Map.of("ingotAnyIronOrSteel", "ingots/any_iron_or_steel",
                "gemAnySapphire", "gems/any_sapphire", "gemAnyDiamond", "gems/any_diamond", "gemAnyAmethyst", "gems/any_amethyst");
        List<JsonObject> entries = ReferenceRecipes.readMatching(
                "oredict.json.gz", entry -> tags.containsKey(entry.get("name").getAsString()));
        assertEquals(tags.size(), entries.size());
        for (JsonObject entry : entries) {
            Set<Item> expected = materialItems(entry).map(ItemStack::getItem).collect(Collectors.toSet());
            Set<Item> actual = new HashSet<>();
            ResourceLocation tag = ResourceLocation.fromNamespaceAndPath("c", tags.get(entry.get("name").getAsString()));
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tag)).forEach(item -> actual.add(item.value()));
            assertEquals(expected, actual, tag.toString());
        }
    }

    private static boolean isCovered(JsonObject recipe) {
        return recipe.get("type").getAsString().equals("shaped") && recipe.has("output")
                && output(recipe.getAsJsonObject("output")).isPresent();
    }

    /** The result as an item of the port, or empty if it is not covered yet. */
    private static Optional<ItemStack> output(JsonObject output) {
        int count = output.get("count").getAsInt();
        if (output.has("prefix") && output.has("material")) {
            return FORMS.contains(output.get("prefix").getAsString()) || output.get("item").getAsString().equals("minecraft:glass_pane")
                    ? Optional.of(materialItem(output).copyWithCount(count)).filter(stack -> !stack.isEmpty())
                    : Optional.empty();
        }
        Set<Item> stored = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt());
        if (isForMachines(output)) return stored.stream().findFirst().map(ItemStack::new);
        Optional<Item> clayware = GTClayware.findOriginal(output.get("item").getAsString(), output.get("meta").getAsInt());
        if (clayware.isPresent()) return clayware.map(ItemStack::new);
        if (output.get("item").getAsString().equals("gregtech:gt.multiitem.randomtools")) {
            int id = output.get("meta").getAsInt();
            if (id == THERMOMETER_ID) return Optional.of(GTTools.THERMOMETER.toStack());
            return Optional.ofNullable(GTTanks.clayPartsById().get(id)).map(clay -> clay.toStack());
        }
        if (output.get("item").getAsString().equals("gregtech:gt.multitileentity")) {
            var tank = GTTanks.byId().get(output.get("meta").getAsInt());
            if (tank != null) return Optional.of(tank.toStack());
            // Wires, and everything electric.
            if (isElectric(stored)) return stored.stream().findFirst().map(ItemStack::new);
            Optional<ItemStack> turning = turningBlock(output.get("meta").getAsInt());
            if (turning.isPresent()) return turning;
            for (MortarType type : MortarType.values()) {
                if (type.definition().id() == output.get("meta").getAsInt()) return Optional.of(GTMortars.get(type).toStack());
            }
            return Stream.concat(GTMachines.all(), GTSteamMachines.all()).filter(machine -> machine.get().definition().id() == output.get("meta").getAsInt())
                    .findFirst().map(machine -> machine.toStack());
        }
        return OriginalTools.read(output);
    }

    private static boolean isElectric(Set<Item> items) {
        return items.stream().anyMatch(item -> item instanceof BatteryItem || item instanceof BlockItem block
                && (block.getBlock() instanceof ElectricPort || block.getBlock() instanceof WireBlock));
    }

    private static Optional<ItemStack> turningBlock(int id) {
        return Optional.ofNullable(TURNING_BLOCKS.get(id)).map(DeferredBlock::toStack);
    }

    /** Extruder shapes, molds, circuit parts and selector tags. */
    private static boolean isForMachines(JsonObject stack) {
        String item = stack.get("item").getAsString();
        return item.equals(OldItems.TECHNOLOGICAL) || item.equals(GTSelectorTags.ORIGINAL_ID);
    }

    /** The ingredients as items of the port, or empty if one of them does not exist yet. */
    private Optional<ItemStack[]> grid(JsonArray inputs) {
        List<ItemStack> grid = new ArrayList<>();
        for (JsonElement input : inputs) {
            if (input.isJsonNull()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            ItemStack stack = ingredient(input.getAsJsonObject());
            if (stack.isEmpty()) return Optional.empty();
            grid.add(stack);
        }
        return Optional.of(grid.toArray(ItemStack[]::new));
    }

    private ItemStack ingredient(JsonObject input) {
        if (input.has("prefix")) return input.get("item").getAsString().contains("planks") ? ItemStack.EMPTY : materialItem(input);
        if (input.has("ore")) return ore(input.get("ore").getAsString());
        int meta = input.get("meta").getAsInt();
        // "Any" selector tag stands for one with some other number.
        if (input.get("item").getAsString().equals("gregapi:gt.integrated_circuit")) return GTSelectorTags.all().getLast().toStack();
        return switch (input.get("item").getAsString()) {
            case "minecraft:planks" -> vanilla(TREES.get(meta) + "_planks");
            case "minecraft:log" -> vanilla(TREES.get(meta) + "_log");
            case "minecraft:log2" -> vanilla(TREES.get(4 + meta) + "_log");
            case "minecraft:brick_block" -> new ItemStack(Items.BRICKS);
            case "minecraft:glass" -> new ItemStack(Items.GLASS);
            case "minecraft:bone" -> new ItemStack(Items.BONE);
            case OldItems.MACHINES, OldItems.TECHNOLOGICAL, GTSelectorTags.ORIGINAL_ID ->
                    OldItems.find(input.get("item").getAsString(), meta).stream().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
            default -> GTClayware.findOriginal(input.get("item").getAsString(), meta).map(ItemStack::new).orElse(ItemStack.EMPTY);
        };
    }

    private ItemStack ore(String name) {
        MaterialToolItem tool = TOOLS.get(name);
        if (tool != null) return tool.create(ToolMaterials.of("Steel", "Wood"));
        if (name.equals("blockGlassColorless")) return new ItemStack(Items.GLASS);
        if (name.equals("itemClay")) return new ItemStack(Items.CLAY_BALL);
        if (name.equals("itemQuicksilver")) return GTTanks.MERCURY_BOTTLE.toStack();
        if (name.equals("itemLubricantEarly")) return GTBottles.byFluid().get("seedoil").toStack();
        if (name.equals("itemLubricant")) return GTBottles.lubricant().toStack();
        if (name.equals("dyeRed")) return new ItemStack(Items.RED_DYE);
        if (name.equals("sandstone")) return new ItemStack(Items.SANDSTONE);
        if (name.equals("itemFlint")) return new ItemStack(Items.FLINT);
        if (name.equals("craftingFirestarter")) return new ItemStack(Items.FLINT_AND_STEEL);
        if (name.equals("craftingHardenedClay")) return new ItemStack(Items.TERRACOTTA);
        if (name.equals("craftingLensYellow")) return MaterialItemLookup.stack("lens", MaterialCatalog.get().material("YellowSapphire"), 1);
        if (name.equals("record")) return new ItemStack(Items.MUSIC_DISC_CAT);
        if (name.startsWith("gt:circuit")) return GTTechnology.get(30300 + Math.max(1, name.charAt(name.length() - 1) - '0')).toStack();
        if (groups.containsKey(name)) return groups.get(name);
        for (MaterialForm form : LONGEST_NAMES_FIRST) {
            if (!name.startsWith(form.name())) continue;
            String material = name.substring(form.name().length());
            Optional<ItemStack> stack = MaterialCatalog.get().materials().stream()
                    .filter(candidate -> candidate.name().equals(material)).findFirst()
                    .map(found -> MaterialItemLookup.stack(form.name(), found, 1));
            if (stack.isPresent()) return stack.get();
        }
        return ItemStack.EMPTY;
    }

    private static Stream<ItemStack> materialItems(JsonObject oreDictionaryEntry) {
        return ReferenceRecipes.stream(oreDictionaryEntry.getAsJsonArray("items")).map(JsonElement::getAsJsonObject)
                .filter(item -> item.has("prefix"))
                .map(CraftingRecipesTest::materialItem)
                .filter(stack -> !stack.isEmpty());
    }

    private static ItemStack materialItem(JsonObject stack) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return MaterialItemLookup.stack(
                stack.get("prefix").getAsString(), catalog.material(stack.get("material").getAsString()), 1);
    }

    private static ItemStack vanilla(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(path)));
    }
}
