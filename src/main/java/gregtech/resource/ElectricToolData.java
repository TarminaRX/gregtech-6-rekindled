package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.RockShape;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.electric.ElectricToolType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Creates the recipes of electric tools, their heads and branch cutters, and the tags that say what they can do. */
public final class ElectricToolData {
    private static final int MOTORS = 12_000;
    private static final int PISTONS = 12_060;
    private static final String IRON_OR_STEEL = MaterialGroup.STEEL.originalName();
    /** Of the housing, from LV to HV. */
    private static final List<String> METALS = List.of("SteelGalvanized", "Aluminium", "StainlessSteel");
    private static final List<String> VOLTAGES = List.of("lv", "mv", "hv");

    private static final Predicate<Material> TOOL = material -> !material.isReplaced() && !material.hasTag(MaterialTags.ANTIMATTER)
            && material.toolTypes() >= 2 && !material.name().equals("Wood");
    private static final Predicate<Material> CUTTING = TOOL.and(material -> !material.hasTag(MaterialTags.BOUNCY) && !material.hasTag(MaterialTags.STRETCHY));

    /**
     * How a tool is put together. V is always the battery and W the motor or piston.
     *
     * @param parts   the forms made of the material of the tool. The first one has to exist, even if the recipe does not use it
     * @param housing the forms made of the metal of the tier
     */
    private record Assembly(int engine, Map<Character, String> parts, String head, Map<Character, String> housing, String... pattern) {}

    private static final Map<String, Assembly> ASSEMBLIES = Map.of(
            "mining_drill", withPowerUnit("toolHeadDrill"),
            "chainsaw", withPowerUnit("toolHeadChainsaw"),
            "wrench", withPowerUnit("toolHeadWrench"),
            "jack_hammer", new Assembly(PISTONS, Map.of('S', "stick"), "toolHeadDrill", Map.of('X', "plateCurved", 'Y', "spring"), "SVS", "XWX", "YSY"),
            "mixer", new Assembly(MOTORS, Map.of('S', "stick"), "toolHeadDrill",
                    Map.of('X', "plateCurved", 'Y', "ring", 'Z', "plate"), "SSY", "SXW", "hVZ"),
            "hand_drill", new Assembly(MOTORS, Map.of('S', "stick", 'T', "screw"), "toolHeadDrill",
                    Map.of('X', "plateCurved", 'Y', "ring", 'Z', "plate"), "fSY", "TXW", "dVZ"),
            "screwdriver", new Assembly(MOTORS, Map.of('A', "toolHeadScrewdriver", 'T', "screw"), "toolHeadScrewdriver",
                    Map.of('X', "plateCurved", 'Y', "ring"), "XdA", "TWY", "VYX"),
            "buzzsaw", new Assembly(MOTORS, Map.of('A', "toolHeadBuzzSaw", 'T', "screw"), "toolHeadBuzzSaw",
                    Map.of('X', "plateCurved", 'Y', "plate"), "YXV", "TWX", "AdY"),
            "trimmer", new Assembly(PISTONS, Map.of('A', "toolHeadSword", 'T', "screw"), "toolHeadSword",
                    Map.of('X', "plateCurved", 'Y', "ring", 'Z', "stickLong"), "XAT", "ZYA", "VWd"));

    /** A head whose mount is made of any iron or steel. */
    private record Head(String form, String suffix, int leastQuality, Map<Character, String> ingredients, Map<Character, String> mount, String... pattern) {}

    private static final List<Head> HEADS = List.of(
            new Head("toolHeadChainsaw", "", 0, Map.of('X', "chain"), Map.of('V', "ring", 'W', "plate"), "WVW", "XhX", "WVW"),
            new Head("toolHeadDrill", "", 0, Map.of('P', "plate"), Map.of('V', "plateCurved"), "PVP", "PVP", "VhV"),
            new Head("toolHeadDrill", "_from_gem", 0, Map.of('P', "plateGem"), Map.of('V', "plateCurved"), "PVP", "PVP", "VhV"),
            new Head("toolHeadWrench", "", 1, Map.of('P', "plate"), Map.of('V', "ring", 'W', "screw"), "hPW", "PVP", "WPd"),
            new Head("toolHeadWrench", "_from_gem", 1, Map.of('P', "plateGem"), Map.of('V', "ring", 'W', "screw"), "hPW", "PVP", "WPd"));

    private ElectricToolData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        HEADS.forEach(head -> materialsWith(head.form, TOOL.and(material -> material.toolQuality() >= head.leastQuality))
                .forEach(material -> addHead(files, head, material)));
        materialsWith("toolHeadSword", CUTTING).forEach(material -> {
            addBranchCutter(files, material, "", "plate", "PfP", "PdP", "STS");
            addBranchCutter(files, material, "_from_gem", "plateGem", "PfP", "PdP", "STS");
        });
        // The other mode of a tool has no recipe of its own.
        GTElectricTools.electric().map(tool -> tool.get().type()).filter(type -> !type.path().startsWith("monkey") && !type.path().endsWith("no_ores"))
                .forEach(type -> addAssembly(files, type));
        addMinedWithoutOres(files);
    }

    /** Which electric tools recipes accept as which tool, by the name of that tool. */
    static Map<String, JsonArray> usableTools() {
        Map<String, JsonArray> tools = new LinkedHashMap<>();
        tools.computeIfAbsent("branch_cutter", name -> new JsonArray()).add(GTElectricTools.BRANCH_CUTTER.getId().toString());
        GTElectricTools.electric().forEach(tool -> tool.get().type().usableAs().forEach(name ->
                tools.computeIfAbsent(name, key -> new JsonArray()).add(tool.getId().toString())));
        return tools;
    }

    private static Assembly withPowerUnit(String head) {
        return new Assembly(MOTORS, Map.of('A', head, 'T', "screw"), head, Map.of('X', "plateCurved"), "dAT", "XWX", "XVX");
    }

    private static void addAssembly(Map<ResourceLocation, String> files, ElectricToolType type) {
        Assembly assembly = ASSEMBLIES.entrySet().stream().filter(entry -> type.path().startsWith(entry.getKey())).findFirst().orElseThrow().getValue();
        String metal = METALS.get(type.tier() - 1);
        Optional<ResourceLocation> engine = OldItems.find(OldItems.TECHNOLOGICAL, assembly.engine + type.tier()).stream().findFirst().map(BuiltInRegistries.ITEM::getKey);
        if (engine.isEmpty()) return;
        ShapedRecipe shape = new ShapedRecipe(assembly.pattern)
                .with('W', ShapedRecipe.item(engine.get()))
                .with('V', ShapedRecipe.tag(GregTech.id("batteries/" + VOLTAGES.get(type.tier() - 1))));
        JsonArray parts = new JsonArray();
        assembly.parts.forEach((letter, form) -> {
            shape.with(letter, ShapedRecipe.tag(MaterialItemTags.tagOf(form(form))));
            parts.add(form);
        });
        for (Map.Entry<Character, String> part : assembly.housing.entrySet()) {
            Optional<JsonObject> item = ShapedRecipe.materialItem(form(part.getValue()), MaterialCatalog.get().material(metal));
            if (item.isEmpty()) return;
            shape.with(part.getKey(), item.get());
        }
        JsonObject recipe = shape.makes(GregTech.id(type.path()), 1);
        recipe.remove("result");
        recipe.remove("category");
        recipe.addProperty("type", GTElectricTools.RECIPE_SERIALIZER.getId().toString());
        recipe.addProperty("tool", GregTech.id(type.path()).toString());
        recipe.addProperty("head", assembly.head);
        recipe.add("parts", parts);
        ShapedRecipe.add(files, GregTech.id(type.path()), recipe);
    }

    private static void addHead(Map<ResourceLocation, String> files, Head head, Material material) {
        ShapedRecipe shape = new ShapedRecipe(head.pattern);
        head.mount.forEach((letter, form) -> shape.with(letter, ShapedRecipe.tag(MaterialItemTags.tagOf(form(form), IRON_OR_STEEL))));
        if (!fill(shape, head.ingredients, material)) return;
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(MaterialItemLookup.find(form(head.form), material).orElseThrow());
        ShapedRecipe.add(files, item.withSuffix(head.suffix), shape.makesExactly(item, 1));
    }

    private static void addBranchCutter(Map<ResourceLocation, String> files, Material material, String suffix, String plate, String... pattern) {
        ShapedRecipe shape = new ShapedRecipe(pattern);
        if (!fill(shape, Map.of('P', plate, 'S', "stick", 'T', "screw"), material)) return;
        JsonObject recipe = shape.makesTool(GTElectricTools.BRANCH_CUTTER.getId(), material.name(), material.name());
        recipe.addProperty("type", GTTools.EXACT_SHAPED_SERIALIZER.getId().toString());
        ShapedRecipe.add(files, GTElectricTools.BRANCH_CUTTER.getId().withSuffix("/" + ResourceNames.toSnakeCase(material.name()) + suffix), recipe);
    }

    private static boolean fill(ShapedRecipe shape, Map<Character, String> ingredients, Material material) {
        for (Map.Entry<Character, String> ingredient : ingredients.entrySet()) {
            Optional<JsonObject> item = ShapedRecipe.materialItem(form(ingredient.getValue()), material);
            if (item.isEmpty()) return false;
            shape.with(ingredient.getKey(), item.get());
        }
        return true;
    }

    private static Stream<Material> materialsWith(String form, Predicate<Material> condition) {
        return MaterialCatalog.get().materials().stream().filter(condition).filter(material -> MaterialItemLookup.find(form(form), material).isPresent());
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }

    /** Adds our own rock to what a jackhammer breaks while it spares ores, but nothing that somebody built of it. */
    private static void addMinedWithoutOres(Map<ResourceLocation, String> files) {
        JsonArray blocks = new JsonArray();
        GTRocks.rocks().values().forEach(shapes -> Stream.of(RockShape.STONE, RockShape.COBBLESTONE, RockShape.MOSSY_COBBLESTONE)
                .forEach(shape -> blocks.add(shapes.get(shape).getId().toString())));
        GTRocks.rockOres().values().forEach(ore -> blocks.add(ore.getId().toString()));
        TagFiles.add(files, "tags/block/", GregTech.id("mineable/jack_hammer_no_ores"), blocks);
    }
}
