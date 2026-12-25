package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Creates the recipes of the tools in {@link GTMoreTools} and of their heads, and of the clay molds that are made with
 * them. See the original's {@code Loader_Tools}. Recipes only work mirrored if they did there.
 */
final class MoreToolCrafting {
    private static final Predicate<Material> TOOL = material -> !material.isReplaced() && !material.hasTag(MaterialTags.ANTIMATTER)
            && material.toolTypes() > 0 && !material.name().equals("Wood");
    private static final Predicate<Material> ANY_WAND = material -> !material.isReplaced() && !material.hasTag(MaterialTags.ANTIMATTER)
            && material.toolTypes() > 0;
    private static final Predicate<Material> ADVANCED = TOOL.and(material -> material.toolTypes() >= 2);
    private static final Predicate<Material> CUTTING = ADVANCED.and(material ->
            !material.hasTag(MaterialTags.BOUNCY) && !material.hasTag(MaterialTags.STRETCHY));
    private static final Predicate<Material> MULTITOOL = CUTTING.and(material ->
            material.toolTypes() >= 3 && material.toolQuality() >= 1 && !material.hasTag(MaterialTags.WOOD));
    private static final Predicate<Material> UNCOATED = material -> !material.hasTag(MaterialTags.COATED);
    private static final Predicate<Material> HEAD = TOOL.and(UNCOATED);
    private static final Predicate<Material> ADVANCED_HEAD = ADVANCED.and(UNCOATED);
    private static final Predicate<Material> SHARPENED = material -> !material.isReplaced() && !material.hasTag(MaterialTags.ANTIMATTER);

    private static final String IRON_OR_STEEL = "AnyIronOrSteel";
    private static final String FLINT = "Flint";
    /** The rod that suits a material, often of a whole group such as "any wood or plastic". */
    private static final char HANDLE = 'H';

    /** @param parts the forms of the material for each capital letter */
    private record Head(String form, Predicate<Material> condition, Map<Character, String> parts, String... pattern) {}

    private static final List<Head> HEADS = List.of(
            sharpened("AxeDouble"), sharpened("Plow"), sharpened("Sense"), sharpened("Spade"), sharpened("UniversalSpade"),
            new Head("toolHeadBuilderwand", ANY_WAND, Map.of('X', "plate"), " X ", "f h", " s "),
            new Head("toolHeadBuilderwand", ANY_WAND, Map.of('X', "plateGem"), " X ", "f h", " s "),
            new Head("toolHeadBuilderwand", ANY_WAND, Map.of('X', "gem"), " X ", "f h", " s "),
            new Head("toolHeadConstructionPickaxe", HEAD, Map.of('P', "plate", 'I', "ingot"), "PIP", "f h"),
            new Head("toolHeadConstructionPickaxe", HEAD, Map.of('P', "plateGem", 'I', "gem"), "PIP", "f  "),
            new Head("toolHeadSpade", HEAD, Map.of('P', "plate"), "fPh", " s "),
            new Head("toolHeadSpade", HEAD, Map.of('P', "plateGem"), "fP ", " s "),
            new Head("toolHeadAxeDouble", ADVANCED_HEAD, Map.of('P', "plate", 'I', "ingot"), "PIP", "P P", "f h"),
            new Head("toolHeadAxeDouble", ADVANCED_HEAD, Map.of('P', "plateGem", 'I', "gem"), "PIP", "P P", "f  "),
            new Head("toolHeadSense", ADVANCED_HEAD, Map.of('P', "plate", 'I', "ingot"), "PPI", "f h"),
            new Head("toolHeadSense", ADVANCED_HEAD, Map.of('P', "plateGem", 'I', "gem"), "PPI", "f  "),
            new Head("toolHeadPlow", ADVANCED_HEAD, Map.of('P', "plate"), "PPP", "PPP", "f h"),
            new Head("toolHeadPlow", ADVANCED_HEAD, Map.of('P', "plateGem"), "PPP", "PPP", "f  "));

    /**
     * A tool in one piece.
     *
     * @param relatedForm      the original only makes the tool of what it has this form of
     * @param hasForeignHandle whether the rod is of another material
     */
    private record Tool(DeferredItem<? extends MaterialToolItem> item, String relatedForm, boolean hasForeignHandle, Predicate<Material> condition,
                        Map<Character, String> parts, String... pattern) {}

    private static final List<Tool> TOOLS = List.of(
            new Tool(GTMoreTools.UNIVERSAL_SPADE, "toolHeadUniversalSpade", false, ADVANCED,
                    Map.of('A', "toolHeadUniversalSpade", 'T', "screw", 'S', "stick"), "AT", "Sd"),
            new Tool(GTMoreTools.SMALL_BENDING_CYLINDER, "toolHeadWrench", false, ADVANCED, Map.of('I', "ingot"), "sfh", "III"),
            new Tool(GTMoreTools.BUTCHERY_KNIFE, "toolHeadSword", false, CUTTING, Map.of('P', "plate", 'S', "stick"), "fPP", "hPP", "  S"),
            new Tool(GTMoreTools.BUTCHERY_KNIFE, "toolHeadSword", false, CUTTING, Map.of('P', "plateGem", 'S', "stick"), "fPP", " PP", "  S"),
            new Tool(GTMoreTools.CLUB, "toolHeadHammer", true, TOOL, Map.of('I', "ingot"), " II", "III", "HI "),
            new Tool(GTMoreTools.CLUB, "toolHeadHammer", true, TOOL, Map.of('I', "gem"), " II", "III", "HI "));

    private static final Map<String, Item> VANILLA_STONES = Map.of("Stone", Items.STONE, "Obsidian", Items.OBSIDIAN,
            "NetherBrick", Items.NETHER_BRICKS, "Endstone", Items.END_STONE, "Bedrock", Items.BEDROCK);

    /** What sparks when flint hits it, by the form that it is used in. */
    private static final Map<String, List<String>> TINDERS = Map.of(
            "nugget", List.of("CastIron", "Iron", "WroughtIron", "Knightmetal", "MeteoricIron", "MeteoricSteel", "PigIron", "Meteorite", "IronCompressed", "Gold",
                    "Arsenic", "Cobalt", "Cobalt60", "Nickel", "HSLASteel", "Thaumium", "Manasteel", "DamascusSteel", "Netherite", "NetherizedDiamond"),
            "gemChipped", List.of("RedJasper", "OceanJasper", "RainforestJasper", "BlueJasper", "GreenJasper", "YellowJasper", "TigerEye", "CatsEye", "DragonEye",
                    "HawksEye", "BlackEye", "TigerIron", "BlueAventurine", "RedAventurine", "GreenAventurine", "BrownAventurine", "YellowAventurine", "BlackAventurine"),
            "gem", List.of("MilkyQuartz", "NetherQuartz", "VoidQuartz", "SunnyQuartz", "Quartzite", "LavenderQuartz", "RedQuartz", "BlazeQuartz", "SmokeyQuartz",
                    "ManaQuartz", "ElvenQuartz", "QuartzBlack", "CertusQuartz", "ChargedCertusQuartz", "Fluix", "Phosphorus", "BluePhosphorus", "RedPhosphorus",
                    "WhitePhosphorus", "Phosphorite", "Phosphate", "Phosphor", "Apatite"),
            "rockGt", List.of("Chert", "Pyrite", "Hematite", "Cobaltite", "Garnierite", "Pentlandite", "Chromite", "Ilmenite", "BrownLimonite", "YellowLimonite",
                    "Magnetite", "BasalticMineralSand", "GraniticMineralSand", "Arsenopyrite", "Chalcopyrite"));

    /** Which tool leaves its shape in a clay mold, by the form that the mold is for. */
    private static final Map<String, List<DeferredItem<? extends MaterialToolItem>>> MOLDS = Map.of(
            "toolHeadRawPickaxe", List.of(GTMoreTools.GEM_PICKAXE, GTMoreTools.CONSTRUCTION_PICKAXE),
            "toolHeadRawSpade", List.of(GTMoreTools.SPADE),
            "toolHeadRawUniversalSpade", List.of(GTMoreTools.UNIVERSAL_SPADE),
            "toolHeadRawAxeDouble", List.of(GTMoreTools.DOUBLE_AXE),
            "toolHeadRawSense", List.of(GTMoreTools.SENSE),
            "toolHeadRawPlow", List.of(GTMoreTools.PLOW),
            "toolHeadBuilderwand", List.of(GTMoreTools.BUILDER_WAND));

    private final Map<ResourceLocation, String> files;

    private MoreToolCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        MoreToolCrafting crafting = new MoreToolCrafting(files);
        HEADS.forEach(crafting::addHeads);
        crafting.addWorkedOver();
        TOOLS.forEach(crafting::addTools);
        crafting.addScoops();
        crafting.addMultitools();
        crafting.addStoneClubs();
        crafting.addPrimitiveClubs();
        crafting.addWoodenClubs();
        crafting.addFlintAndTinder();
        crafting.addMolds();
    }

    private static Head sharpened(String kind) {
        return new Head("toolHead" + kind, SHARPENED, Map.of('X', "toolHeadRaw" + kind), "X ", " f");
    }

    private void addHeads(Head head) {
        for (Material material : MaterialCatalog.get().materials()) {
            if (!head.condition.test(material)) continue;
            itemOf(head.form, material).ifPresent(item -> fill(new ShapedRecipe(head.pattern), head.parts, material).ifPresent(shape ->
                    ShapedRecipe.add(files, item.withSuffix(from(head.parts)), shape.makesExactly(item, 1))));
        }
    }

    /** Heads that are made of other heads, wherever these lie. */
    private void addWorkedOver() {
        JsonElement file = tool("file");
        JsonElement hammer = tool("hard_hammer");
        JsonElement saw = tool("saw");
        for (Material material : MaterialCatalog.get().materials()) {
            if (material.isReplaced()) continue;
            if (HEAD.test(material)) {
                add("toolHeadConstructionPickaxe", material, "raw_pickaxe", List.of("toolHeadRawPickaxe"), file, hammer);
                add("toolHeadRawUniversalSpade", material, "shovel", List.of("toolHeadShovel"), file, saw);
                add("toolHeadRawUniversalSpade", material, "spade", List.of("toolHeadSpade"), file, saw);
            }
            // Two flawed gems on the head of an ordinary pickaxe, or on one that has lost its tips.
            List<String> tips = List.of("gemFlawed", "gemFlawed");
            add("toolHeadPickaxeGem", material, "pickaxe", tips, part("toolHeadPickaxe", IRON_OR_STEEL), file, hammer, saw);
            add("toolHeadPickaxeGem", material, "raw_pickaxe", tips, part("toolHeadRawPickaxe", IRON_OR_STEEL), file, hammer, saw);
            itemOf("toolHeadPickaxeGem", MaterialCatalog.get().material("Empty")).ifPresent(worn ->
                    add("toolHeadPickaxeGem", material, "worn", tips, ShapedRecipe.item(worn), file, hammer, saw));
        }
    }

    private void add(String form, Material material, String from, List<String> parts, JsonElement... others) {
        Optional<ResourceLocation> result = itemOf(form, material);
        List<JsonElement> ingredients = new ArrayList<>(List.of(others));
        for (String part : parts) ShapedRecipe.materialItem(form(part), material).ifPresent(ingredients::add);
        if (result.isEmpty() || ingredients.size() != parts.size() + others.length) return;
        ShapedRecipe.add(files, result.get().withSuffix("_from_" + from), ShapedRecipe.shapeless(result.get(), 1, ingredients.toArray(JsonElement[]::new)));
    }

    private void addTools(Tool tool) {
        for (Material material : MaterialCatalog.get().materials()) {
            if (!tool.condition.test(material) || itemOf(tool.relatedForm, material).isEmpty()) continue;
            ShapedRecipe pattern = new ShapedRecipe(tool.pattern);
            if (tool.hasForeignHandle) pattern.with(HANDLE, part("stick", material.handleMaterial()));
            fill(pattern, tool.parts, material).ifPresent(shape -> addExactTool(tool.item, material, from(tool.parts),
                    tool.hasForeignHandle ? material.handleMaterial() : material.name(), shape));
        }
    }

    /** Whole blocks of stone, of every shape. */
    private void addStoneClubs() {
        VANILLA_STONES.forEach((material, block) -> addStoneClub(material, item(block)));
        GTRocks.rocks().keySet().forEach(rock -> addStoneClub(rock.material(), ShapedRecipe.tag(StoneGroups.ofRock(rock.material()))));
    }

    private void addStoneClub(String name, JsonObject stone) {
        Material material = MaterialCatalog.get().material(name);
        if (!TOOL.test(material) || itemOf("toolHeadHammer", material).isEmpty()) return;
        addExactTool(GTMoreTools.CLUB, material, "_from_blocks", material.handleMaterial(),
                new ShapedRecipe(" RR", "RRR", "HR ").with('R', stone).with(HANDLE, part("stick", material.handleMaterial())));
    }

    private void addScoops() {
        MaterialCatalog.get().materials().stream().filter(TOOL).filter(material -> itemOf("toolHeadPickaxe", material).isPresent())
                .forEach(material -> fill(new ShapedRecipe("SWS", "SSS", "xSh").with('W', ShapedRecipe.tag(ItemTags.WOOL.location())), Map.of('S', "stick"), material)
                        .ifPresent(shape -> addExactTool(GTMoreTools.SCOOP, material, "", material.name(), shape)));
    }

    private void addMultitools() {
        Map<Character, String> parts = Map.of('A', "toolHeadScrewdriver", 'X', "toolHeadSaw", 'O', "ring", 'Z', "toolHeadFile", 'P', "plate", 'V', "toolHeadSword",
                'Y', "toolHeadChisel");
        MaterialCatalog.get().materials().stream().filter(MULTITOOL).forEach(material ->
                fill(new ShapedRecipe("AXO", "ZPV", "OVY"), parts, material).ifPresent(shape ->
                        addExactTool(GTMoreTools.POCKET_MULTITOOL, material, "", "Blue", shape)));
    }

    private void addExactTool(DeferredItem<? extends MaterialToolItem> tool, Material head, String suffix, String handle, ShapedRecipe shape) {
        JsonObject recipe = shape.makesTool(tool.getId(), head.name(), handle);
        recipe.addProperty("type", GTTools.EXACT_SHAPED_SERIALIZER.getId().toString());
        ShapedRecipe.add(files, tool.getId().withSuffix("/" + ResourceNames.toSnakeCase(head.name()) + suffix), recipe);
    }

    /** Bones on bones or sticks. Those of rocks are in {@link ToolData}. */
    private void addPrimitiveClubs() {
        ToolData.PRIMITIVE_HANDLES.forEach((handle, rod) -> ShapedRecipe.add(files,
                GTMoreTools.CLUB.getId().withSuffix("_from_bones/" + ResourceNames.toSnakeCase(handle)),
                new ShapedRecipe("  X", " X ", "S  ").with('S', rod).with('X', item(Items.BONE)).makesTool(GTMoreTools.CLUB.getId(), "Bone", handle)));
    }

    /** A log on a stick. */
    private void addWoodenClubs() {
        Map.of("Oak", "oak", "Spruce", "spruce", "Birch", "birch", "Junglewood", "jungle", "Acacia", "acacia", "DarkOak", "dark_oak")
                .forEach((material, tree) -> addWoodenClub(ResourceLocation.withDefaultNamespace(tree + "_log"), material));
        GTTrees.all().forEach(tree -> {
            String material = GTWoods.planksOf(tree).material();
            addWoodenClub(tree.log().getId(), material);
            addWoodenClub(tree.bark().getId(), material);
            addWoodenClub(tree.beam().getId(), material);
        });
        GTWoods.fireproofTrees().forEach(tree -> {
            addWoodenClub(tree.log().getId(), tree.planks().material());
            addWoodenClub(tree.bark().getId(), tree.planks().material());
            addWoodenClub(tree.beam().getId(), tree.planks().material());
        });
        GTWoods.beams().forEach(beam -> addWoodenClub(beam.block().getId(), beam.stickMaterial().isEmpty() ? "Wood" : beam.stickMaterial()));
        GTWoods.deadLogs().forEach(log -> addWoodenClub(log.block().getId(), "Wood" + log.wood().englishName()));
    }

    private void addWoodenClub(ResourceLocation log, String material) {
        ShapedRecipe.add(files, GTMoreTools.CLUB.getId().withSuffix("_from_" + log.getPath().replace('/', '_')), new ShapedRecipe(" X", "S ")
                .with('X', ShapedRecipe.item(log)).with('S', part("stick", "AnyWood")).makesTool(GTMoreTools.CLUB.getId(), material, "Wood"));
    }

    private void addFlintAndTinder() {
        TINDERS.forEach((form, materials) -> materials.forEach(material -> {
            addTinder(form, material);
            if (!form.equals("rockGt")) addTinder("rockGt", material);
        }));
        JsonObject recipe = ShapedRecipe.shapeless(GTMoreTools.FLINT_AND_TINDER.getId(), 1, item(Items.FLINT_AND_STEEL));
        recipe.add("result", new ShapedRecipe("X").with('X', item(Items.FLINT_AND_STEEL))
                .makesTool(GTMoreTools.FLINT_AND_TINDER.getId(), "Steel", FLINT).get("result"));
        ShapedRecipe.add(files, GTMoreTools.FLINT_AND_TINDER.getId().withSuffix("_from_flint_and_steel"), recipe);
    }

    private void addTinder(String form, String material) {
        ShapedRecipe.materialItem(form(form), MaterialCatalog.get().material(material)).ifPresent(tinder -> ShapedRecipe.add(files,
                GTMoreTools.FLINT_AND_TINDER.getId().withSuffix("/" + ResourceNames.toSnakeCase(material) + "_from_" + ResourceNames.toSnakeCase(form)),
                new ShapedRecipe("T ", " F").with('T', tinder).with('F', item(Items.FLINT)).makesTool(GTMoreTools.FLINT_AND_TINDER.getId(), material, FLINT)));
    }

    private void addMolds() {
        MOLDS.forEach((form, tools) -> tools.forEach(tool -> {
            ResourceLocation mold = GregTech.id("clay_mold/" + ResourceNames.toSnakeCase(form));
            ShapedRecipe.add(files, mold.withSuffix("_from_" + tool.getId().getPath()),
                    ShapedRecipe.shapeless(mold, 1, ShapedRecipe.item(GTCrucibles.CLAY_MOLD.getId()), ShapedRecipe.item(tool.getId())));
        }));
    }

    /** The pattern with the items of a material, or empty if one of them does not exist. */
    private static Optional<ShapedRecipe> fill(ShapedRecipe shape, Map<Character, String> parts, Material material) {
        for (Map.Entry<Character, String> part : parts.entrySet()) {
            Optional<JsonObject> item = ShapedRecipe.materialItem(form(part.getValue()), material);
            if (item.isEmpty()) return Optional.empty();
            shape.with(part.getKey(), item.get());
        }
        return Optional.of(shape);
    }

    private static String from(Map<Character, String> parts) {
        return parts.containsValue("plateGem") ? "_from_gem_plate" : parts.containsValue("gem") ? "_from_gem"
                : parts.values().stream().anyMatch(part -> part.startsWith("toolHeadRaw")) ? "_from_raw" : "";
    }

    private static Optional<ResourceLocation> itemOf(String form, Material material) {
        return MaterialItemLookup.find(form(form), material).map(BuiltInRegistries.ITEM::getKey);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(form(form), material));
    }

    private static JsonObject tool(String name) {
        return ShapedRecipe.tag(GTTools.usableAs(name).location());
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }
}
