package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Creates the recipes that exist for every material, such as sawing a rod into two bolts.
 *
 * <p>A material gets a recipe if it meets the condition and all the items exist.
 */
final class PartCrafting {
    /** The letter for the rod that suits a material, which often is of a whole group such as "any wood or plastic". */
    private static final char HANDLE = 'H';
    /** The letter for the paint on a crowbar. */
    private static final char BLUE_DYE = 'V';

    private static final Predicate<Material> ANY_MATTER = material -> !material.hasTag(MaterialTags.ANTIMATTER);
    private static final Predicate<Material> SOLID = ANY_MATTER.and(material -> !material.hasTag(MaterialTags.COATED));
    private static final Predicate<Material> SMITHABLE = SOLID.and(material -> material.hasTag(MaterialTags.SMITHABLE));
    /** Even antimatter. Wooden ones are made from planks instead. */
    private static final Predicate<Material> SMALL_GEAR = material -> !material.hasTag(MaterialTags.COATED)
            && !material.hasTag(MaterialTags.WOOD) && !material.hasTag(MaterialTags.INVALID);
    private static final Predicate<Material> STONE = SOLID.and(material -> material.hasTag(MaterialTags.STONE));
    /** Wooden heads are made from planks instead, see {@link WoodCrafting}. */
    private static final Predicate<Material> TOOL = ANY_MATTER.and(material -> material.toolTypes() > 0 && !material.name().equals("Wood"));
    private static final Predicate<Material> TOOL_HEAD = TOOL.and(SOLID);
    /** The materials that are good enough for more than flint tools. */
    private static final Predicate<Material> ADVANCED = material -> material.toolTypes() >= 2;

    /** Thin enough to cut arrow heads out of them. */
    private static final Set<String> LEAVES_OF_METAL = Set.of("Steeleaf", "Fireleaf");

    /** Plates of these are not sawn into tiny ones. */
    private static final Set<String> NOT_SAWN = Set.of("Paper", "Wood");

    /** Nothing sticks to a rolling pin of these. */
    private static final Set<String> SMOOTH = Set.of("Syrmorite", "Gold", "Aluminium", "Chromium", "StainlessSteel",
            "Netherite", "NetherizedDiamond", "Plastic", "Teflon", "PVC", "Bakelite", "HardPlastic");

    /**
     * What a recipe makes of any material.
     *
     * @param result      form of the result, which has to exist for the material
     * @param ingredients form for each capital letter in the pattern
     */
    private record PartRecipe(String result, int count, List<String> pattern, Map<Character, String> ingredients,
                              Predicate<Material> condition) {}

    /** Like {@link PartRecipe}, but for a whole tool. The original only makes it if a related form exists. */
    private record ToolRecipe(DeferredItem<? extends MaterialToolItem> tool, String relatedForm, boolean hasForeignHandle,
                              List<String> pattern, Map<Character, String> ingredients, Predicate<Material> condition) {}

    private static final List<PartRecipe> PARTS = List.of(
            part("stick", 1, SOLID, 'X', "ingot", "X ", " f"),
            part("stick", 1, SOLID, 'X', "billet", "X ", " f"),
            part("stick", 2, SOLID, 'X', "stickLong", "s ", " X"),
            part("stick", 1, SOLID, 'X', "gem", "s ", "fX"),
            part("stick", 2, SOLID, 'X', "gemFlawless", "s ", "fX"),
            part("stick", 4, SOLID, 'X', "gemExquisite", "s ", "fX"),
            part("stick", 8, SOLID, 'X', "gemLegendary", "s ", "fX"),
            part("stickLong", 1, SOLID, 'X', "gemFlawless", "sf", " X"),
            part("stickLong", 2, SOLID, 'X', "gemExquisite", "sf", " X"),
            part("stickLong", 4, SOLID, 'X', "gemLegendary", "sf", " X"),
            part("bolt", 2, SOLID, 'X', "stick", "s ", " X"),
            part("screw", 1, SOLID, 'X', "bolt", "fX", "X "),
            part("ring", 1, SOLID, 'X', "gem", "f ", " X"),
            part("lens", 1, SOLID, 'X', "plateGem", "X ", " f"),
            part("round", 1, SOLID, 'X', "chunkGt", "f ", " X"),
            part("wireFine", 1, SOLID, 'X', "foil", "Xx"),
            part("plateTiny", 8, SOLID.and(material -> !NOT_SAWN.contains(material.name())), 'P', "plate", "s ", " P"),
            part("plateGemTiny", 2, SOLID, 'X', "gemChipped", "s ", " X"),
            part("plateGemTiny", 4, SOLID, 'X', "gemFlawed", "s ", " X"),
            part("plateGemTiny", 8, SOLID, 'X', "gem", "s ", " X"),
            part("plateGemTiny", 8, SOLID, 'C', "plateGem", "s ", " C"),
            part("gearGt", SMITHABLE, Map.of('P', "plate", 'S', "stick"), "SPS", "PwP", "SPS"),
            part("gearGtSmall", 1, SMALL_GEAR.and(material -> !material.hasTag(MaterialTags.STONE)), 'P', "plate", "P ", " h"),
            part("gearGtSmall", 1, SMALL_GEAR.and(material -> material.hasTag(MaterialTags.STONE)), 'P', "plate", "P ", " f"),
            part("rotor", SMITHABLE, Map.of('C', "plateCurved", 'T', "screw", 'R', "ring"), "ChC", "TRf", "CdC"),
            part("plateGem", 1, SOLID, 'X', "gemFlawless", "s ", " X"),
            part("plateGem", 3, SOLID, 'X', "gemExquisite", "s ", " X"),
            part("plateGem", 7, SOLID, 'X', "gemLegendary", "s ", " X"),
            part("plateGem", 3, SOLID, 'X', "bouleGt", "s ", " X"),
            casing("casingMachine", "plate"),
            casing("casingMachineDouble", "plateDouble"),
            casing("casingMachineQuadruple", "plateQuadruple"),
            casing("casingMachineDense", "plateDense"),

            part("toolHeadArrow", 2, SOLID, 'X', "gemChipped", "X ", " f"),
            part("toolHeadArrow", 8, STONE, 'X', "rockGt", "X ", " f"),
            part("toolHeadArrow", 8, material -> LEAVES_OF_METAL.contains(material.name()), 'X', "ingot", "X ", " x"),
            sharpening("Arrow"), sharpening("Saw"), sharpening("Chisel"), sharpening("Sword"), sharpening("Pickaxe"),
            sharpening("Shovel"), sharpening("Axe"), sharpening("Hoe"),

            part("toolHeadHammer", 1, TOOL_HEAD.and(ToolTypes.HARD_HAMMER.allowsHead()), 'X', "ingot", "XX ", "XXh", "XX "),
            part("toolHeadHammer", 1, TOOL_HEAD.and(ToolTypes.HARD_HAMMER.allowsHead()), 'X', "gem", "XX ", "XXf", "XX "),
            part("toolHeadFile", 1, TOOL_HEAD.and(ADVANCED).and(material -> material.toolQuality() <= 2),
                    'P', "plate", " P ", " Pk"),
            part("toolHeadScrewdriver", 1, TOOL_HEAD.and(ADVANCED), 'S', "stick", "hS", "Sf"),
            part("toolHeadSaw", 1, TOOL_HEAD.and(ADVANCED), 'P', "plate", "PP", "fh"),
            part("toolHeadSaw", 1, TOOL_HEAD.and(ADVANCED), 'C', "plateGem", "CC", "f "),
            part("toolHeadBuzzSaw", 1, SOLID, 'P', "plate", "wPh", "P P", "fPx"),
            part("toolHeadBuzzSaw", 1, SOLID, 'C', "plateGem", "wCh", "C C", "fCx"),
            part("toolHeadChisel", TOOL_HEAD.and(ADVANCED), Map.of('P', "plate", 'S', "stick"), "hPf", " S "),
            part("toolHeadChisel", TOOL_HEAD.and(ADVANCED), Map.of('C', "plateGem", 'S', "stick"), "Cf", "S "),
            part("toolHeadSword", 1, TOOL_HEAD, 'P', "plate", " P ", "fPh"),
            part("toolHeadSword", 1, TOOL_HEAD, 'C', "plateGem", " C ", "fC "),
            part("toolHeadShovel", 1, TOOL_HEAD, 'P', "plate", "fPh"),
            part("toolHeadShovel", 1, TOOL_HEAD, 'C', "plateGem", "fC "),
            part("toolHeadPickaxe", TOOL_HEAD, Map.of('P', "plate", 'I', "ingot"), "PII", "f h"),
            part("toolHeadPickaxe", TOOL_HEAD, Map.of('C', "plateGem", 'G', "gem"), "CGG", "f  "),
            part("toolHeadAxe", TOOL_HEAD, Map.of('P', "plate", 'I', "ingot"), "PIh", "P  ", "f  "),
            part("toolHeadAxe", TOOL_HEAD, Map.of('C', "plateGem", 'G', "gem"), "CG ", "C  ", "f  "),
            part("toolHeadHoe", TOOL_HEAD, Map.of('P', "plate", 'I', "ingot"), "PIh", "f  "),
            part("toolHeadHoe", TOOL_HEAD, Map.of('C', "plateGem", 'G', "gem"), "CG ", "f  "));

    /** What rolling pins are made of, apart from planks. */
    private static final List<ToolRecipe> TOOLS = List.of(
            new ToolRecipe(GTTools.ROLLING_PIN, "ingot", false, List.of("  S", " I ", "S f"),
                    Map.of('S', "stick", 'I', "ingot"), material -> SMOOTH.contains(material.name())),
            wrench(Map.of('P', "plate"), "PhP", " P ", " P "),
            wrench(Map.of('C', "plateGem"), "CfC", " C ", " C "),
            monkeyWrench(Map.of('P', "plate", 'T', "screw"), "PPd", "hPT", " P "),
            monkeyWrench(Map.of('C', "plateGem", 'T', "screw"), "CCd", "fCT", " C "),
            wireCutter(Map.of('P', "plate", 'S', "stick", 'T', "screw"), "PfP", "hPd", "STS"),
            wireCutter(Map.of('C', "plateGem", 'S', "stick", 'T', "screw"), "CfC", "hCd", "STS"),
            knife(Map.of('P', "plate", 'S', "stick"), "fP", "hS"),
            knife(Map.of('C', "plateGem", 'S', "stick"), "fC", "hS"),
            new ToolRecipe(GTTools.BENDING_CYLINDER, "toolHeadWrench", false, List.of("sfh", "III", "III"),
                    Map.of('I', "ingot"), TOOL.and(ADVANCED)),
            new ToolRecipe(GTTools.CROWBAR, "toolHeadWrench", false, List.of("hVS", "VSV", "SVf"),
                    Map.of('S', "stick"), TOOL),
            new ToolRecipe(GTTools.HAND_DRILL, "toolHeadArrow", true, List.of("  X", "HYH", "YH "),
                    Map.of('X', "toolHeadArrow", 'Y', "bolt"),
                    TOOL.and(ADVANCED).and(ToolTypes.HARD_HAMMER.allowsHead()).and(material -> material.toolQuality() >= 2)));

    private PartCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        PARTS.forEach(recipe -> materialsWith(recipe.result).filter(recipe.condition).forEach(material ->
                fill(recipe.pattern, recipe.ingredients, material).ifPresent(shape -> {
                    MaterialForm form = MaterialCatalog.get().form(recipe.result);
                    ResourceLocation item = BuiltInRegistries.ITEM.getKey(MaterialItemLookup.find(form, material).orElseThrow());
                    ShapedRecipe.add(files, idOf(ResourceNames.itemPath(form, material), recipe.ingredients),
                            shape.makes(item, recipe.count));
                })));
        TOOLS.forEach(recipe -> materialsWith(recipe.relatedForm).filter(recipe.condition).forEach(material ->
                fill(recipe.pattern, recipe.ingredients, material).ifPresent(shape -> {
                    String handle = recipe.hasForeignHandle ? material.handleMaterial() : material.name();
                    String path = recipe.tool.getId().getPath() + "/" + ResourceNames.toSnakeCase(material.name());
                    ShapedRecipe.add(files, idOf(path, recipe.ingredients),
                            shape.makesTool(recipe.tool.getId(), material.name(), handle));
                })));
    }

    /** All materials that have an item in a form, whether it is ours or from vanilla. */
    private static Stream<Material> materialsWith(String formName) {
        MaterialForm form = MaterialCatalog.get().form(formName);
        return MaterialCatalog.get().materials().stream()
                .filter(material -> !material.isReplaced())
                .filter(material -> MaterialItemLookup.find(form, material).isPresent());
    }

    /** The pattern with the items of a material, or empty if one of them does not exist. */
    private static Optional<ShapedRecipe> fill(List<String> pattern, Map<Character, String> ingredients, Material material) {
        ShapedRecipe recipe = new ShapedRecipe(pattern);
        for (Map.Entry<Character, String> ingredient : ingredients.entrySet()) {
            MaterialForm form = MaterialCatalog.get().form(ingredient.getValue());
            Optional<JsonObject> item = ShapedRecipe.materialItem(form, material);
            if (item.isEmpty()) return Optional.empty();
            recipe.with(ingredient.getKey(), item.get());
        }
        if (pattern.stream().anyMatch(row -> row.indexOf(HANDLE) >= 0)) {
            MaterialForm rod = MaterialCatalog.get().form("stick");
            recipe.with(HANDLE, ShapedRecipe.tag(MaterialItemTags.tagOf(rod, material.handleMaterial())));
        }
        if (pattern.stream().anyMatch(row -> row.indexOf(BLUE_DYE) >= 0)) recipe.with(BLUE_DYE, ShapedRecipe.tag(Tags.Items.DYES_BLUE.location()));
        return Optional.of(recipe);
    }

    private static ResourceLocation idOf(String path, Map<Character, String> ingredients) {
        return GregTech.id(path + ingredients.values().stream().sorted().map(ResourceNames::toSnakeCase)
                .collect(Collectors.joining("_and_", "_from_", "")));
    }

    private static PartRecipe part(String result, int count, Predicate<Material> condition, char letter, String form,
                                   String... pattern) {
        return new PartRecipe(result, count, List.of(pattern), Map.of(letter, form), condition);
    }

    private static PartRecipe part(String result, Predicate<Material> condition, Map<Character, String> ingredients,
                                   String... pattern) {
        return new PartRecipe(result, 1, List.of(pattern), ingredients, condition);
    }

    private static PartRecipe casing(String result, String plate) {
        return part(result, ANY_MATTER, Map.of('X', plate, 'Y', "stickLong"), "YXX", "XwX", "XXY");
    }

    private static PartRecipe sharpening(String tool) {
        return part("toolHead" + tool, 1, ANY_MATTER, 'X', "toolHeadRaw" + tool, "X ", " f");
    }

    private static ToolRecipe wrench(Map<Character, String> ingredients, String... pattern) {
        return new ToolRecipe(GTTools.WRENCH, "toolHeadWrench", false, List.of(pattern), ingredients,
                TOOL.and(ADVANCED).and(material -> material.toolQuality() >= 1));
    }

    private static ToolRecipe monkeyWrench(Map<Character, String> ingredients, String... pattern) {
        return new ToolRecipe(GTTools.MONKEY_WRENCH, "toolHeadWrench", false, List.of(pattern), ingredients,
                TOOL.and(ADVANCED).and(material -> material.toolQuality() >= 1));
    }

    private static ToolRecipe wireCutter(Map<Character, String> ingredients, String... pattern) {
        return new ToolRecipe(GTTools.WIRE_CUTTER, "toolHeadSword", false, List.of(pattern), ingredients,
                TOOL.and(ADVANCED).and(material -> !material.hasTag(MaterialTags.BOUNCY) && !material.hasTag(MaterialTags.STRETCHY)));
    }

    private static ToolRecipe knife(Map<Character, String> ingredients, String... pattern) {
        return new ToolRecipe(GTTools.KNIFE, "toolHeadSword", false, List.of(pattern), ingredients, TOOL);
    }
}
