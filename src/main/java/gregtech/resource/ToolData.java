package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTStorageBlocks;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates the recipes that put tools together, and the tags that let recipes use them. */
public final class ToolData {
    private static final MaterialForm ROCK = MaterialCatalog.get().form("rockGt");
    private static final MaterialForm ROD = MaterialCatalog.get().form("stick");

    /** What primitive tools can have for a handle, with the item that is used for it. */
    static final Map<String, JsonObject> PRIMITIVE_HANDLES = Map.of(
            "AnyWood", ShapedRecipe.tag(MaterialItemTags.tagOf(ROD, "AnyWood")),
            "PetrifiedWood", ShapedRecipe.tag(MaterialItemTags.tagOf(ROD, "PetrifiedWood")),
            "AnyPlastic", ShapedRecipe.tag(MaterialItemTags.tagOf(ROD, "AnyPlastic")),
            "Bone", ShapedRecipe.item(ResourceLocation.withDefaultNamespace("bone")));

    /**
     * A tool that is made straight from rocks.
     *
     * @param rocks     the materials it can be made of, which can be groups
     * @param fromFlint whether flint works as well
     */
    private record PrimitiveTool(DeferredItem<? extends MaterialToolItem> tool, List<String> rocks, boolean fromFlint,
                                 String... pattern) {}

    private static final List<PrimitiveTool> PRIMITIVE_TOOLS = List.of(
            new PrimitiveTool(GTTools.HARD_HAMMER, List.of("AnyStone", "PetrifiedWood"), false, "XX ", "XXS", "XX "),
            new PrimitiveTool(GTMoreTools.CLUB, List.of("AnyStone", "PetrifiedWood"), false, " XX", "XXX", "SX "),
            new PrimitiveTool(GTTools.HOE, List.of("AnyStone", "PetrifiedWood"), false, "XX", " S"),
            new PrimitiveTool(GTTools.AXE, List.of("AnyStone", "PetrifiedWood", "Obsidian"), true, "XX", "XS"),
            new PrimitiveTool(GTTools.SHOVEL, List.of("AnyStone", "PetrifiedWood", "Obsidian"), true, "X", "S"),
            new PrimitiveTool(GTTools.PICKAXE, List.of("AnyStone", "PetrifiedWood", "Obsidian"), true, "XXX", " S "),
            new PrimitiveTool(GTTools.KNIFE, List.of("Obsidian"), true, "SX"));

    private ToolData() {}

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        Map<String, JsonArray> electric = ElectricToolData.usableTools();
        for (DeferredItem<? extends MaterialToolItem> tool : GTTools.all()) {
            // Recipes take a monkey wrench for a wrench.
            DeferredItem<?>[] usable = tool == GTTools.WRENCH ? new DeferredItem<?>[] {tool, GTTools.MONKEY_WRENCH} : new DeferredItem<?>[] {tool};
            addTag(files, GTTools.usableAs(tool.getId().getPath()).location(), usable);
            if (tool.get().properties().headForm().isPresent()) ShapedRecipe.add(files, tool.getId(), assembly(tool));
        }
        addTag(files, GTTools.usableAs("saw_axe").location(), GTTools.SAW, GTTools.AXE);
        addTag(files, GTTools.usableAs("blade").location(), GTTools.SWORD, GTTools.KNIFE);
        GTMoreTools.entries().forEach(entry -> addMoreTool(files, entry));
        ResourceLocation wrenches = ResourceLocation.fromNamespaceAndPath("c", "tools/wrench");
        addTag(files, wrenches, GTTools.WRENCH, GTTools.MONKEY_WRENCH);
        TagFiles.add(files, "tags/item/", wrenches, electric.get("wrench"));
        electric.forEach((name, tools) -> TagFiles.add(files, "tags/item/", GTTools.usableAs(name).location(), tools));

        PRIMITIVE_TOOLS.forEach(tool -> PRIMITIVE_HANDLES.forEach((handle, rod) -> addPrimitive(files, tool, handle, rod)));
        addThermometer(files);
        addStorageForCrowbars(files);
        PartCrafting.addTo(files);
        WoodCrafting.addTo(files);
        return files;
    }

    private static void addMoreTool(Map<ResourceLocation, String> files, GTMoreTools.Entry entry) {
        ResourceLocation id = entry.item().getId();
        if (entry.item().get().properties().headForm().isPresent()) ShapedRecipe.add(files, id, assembly(entry.item()));
        JsonArray tool = new JsonArray();
        tool.add(id.toString());
        TagFiles.add(files, "tags/item/", GTTools.usableAs(id.getPath()).location(), tool);
        entry.usableAs().forEach(name -> TagFiles.add(files, "tags/item/", GTTools.usableAs(name).location(), tool));
    }

    /** Crowbars open all storage blocks but cast ones, and all crates. */
    private static void addStorageForCrowbars(Map<ResourceLocation, String> files) {
        JsonArray blocks = new JsonArray();
        List.of("iron", "gold", "lapis", "diamond", "emerald", "redstone", "coal").forEach(name -> blocks.add("minecraft:" + name + "_block"));
        GTStorageBlocks.stream().forEach(block -> blocks.add(block.getId().toString()));
        JsonObject content = new JsonObject();
        content.add("values", blocks);
        GeneratedPack.addJson(files, GregTech.id("tags/block/opened_with_crowbar"), content);
    }

    private static void addThermometer(Map<ResourceLocation, String> files) {
        JsonArray mercury = new JsonArray();
        List.of("oreRaw", "plate", "ingot", "dust").forEach(form -> mercury.add(materialItem(form, "Mercury")));
        mercury.add(ShapedRecipe.item(GTTanks.MERCURY_BOTTLE.getId()));
        JsonArray red = new JsonArray();
        red.add(ShapedRecipe.tag(Tags.Items.DYES_RED.location()));
        red.add(materialItem("dust", "Red"));
        ShapedRecipe.add(files, GTTools.THERMOMETER.getId(), new ShapedRecipe(" GD", "GQG", "PG ")
                .with('G', materialItem("plate", "Glass"))
                .with('D', red)
                .with('Q', mercury)
                .with('P', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("plate"), "AnyCopper")))
                .makes(GTTools.THERMOMETER.getId(), 1));
    }

    private static JsonObject materialItem(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return ShapedRecipe.materialItem(catalog.form(form), catalog.material(material)).orElseThrow();
    }

    private static JsonObject assembly(DeferredItem<?> tool) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", GTTools.ASSEMBLY_SERIALIZER.getId().toString());
        recipe.addProperty("tool", tool.getId().toString());
        return recipe;
    }

    private static void addPrimitive(Map<ResourceLocation, String> files, PrimitiveTool type, String handle, JsonObject rod) {
        ResourceLocation tool = type.tool.getId();
        String handlePath = "/" + ResourceNames.toSnakeCase(handle);
        JsonArray rocks = new JsonArray();
        type.rocks.forEach(rock -> rocks.add(ShapedRecipe.tag(MaterialItemTags.tagOf(ROCK, rock))));
        ShapedRecipe.add(files, tool.withSuffix("_from_rocks" + handlePath),
                new ShapedRecipe(type.pattern).with('S', rod).makesRockTool(tool, handle, rocks));
        if (!type.fromFlint) return;
        ShapedRecipe.add(files, tool.withSuffix("_from_flint" + handlePath), new ShapedRecipe(type.pattern)
                .with('S', rod)
                .with('X', ShapedRecipe.item(ResourceLocation.withDefaultNamespace("flint")))
                .makesTool(tool, "Flint", handle));
    }

    private static void addTag(Map<ResourceLocation, String> files, ResourceLocation tag, DeferredItem<?>... tools) {
        JsonArray values = new JsonArray();
        for (DeferredItem<?> tool : tools) values.add(tool.getId().toString());
        JsonObject content = new JsonObject();
        content.add("values", values);
        GeneratedPack.addJson(files, tag.withPrefix("tags/item/"), content);
    }
}
