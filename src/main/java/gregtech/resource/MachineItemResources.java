package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.item.DescribedItem;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.GTSelectorTags;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Map;

/** Creates models, names and recipes of the items that stay in machines: extruder shapes and selector tags. */
final class MachineItemResources {
    private static final ResourceLocation SELECTOR_TAGS = GregTech.id("selector_tags");

    /** Where the screwdriver has to lie next to a tag for each number, starting with 1. */
    private static final List<String[]> SELECTOR_PATTERNS = List.of(
            grid("d ", " P"), grid("d ", "P "), grid(" d", "P "), grid("Pd", "  "),
            grid("P ", " d"), grid("P ", "d "), grid(" P", "d "), grid("dP", "  "),
            grid("P d", "   ", "   "), grid("P  ", "  d", "   "), grid("P  ", "   ", "  d"), grid("P  ", "   ", " d "),
            grid("  P", "   ", "  d"), grid("  P", "   ", " d "), grid("  P", "   ", "d  "), grid("  P", "d  ", "   "),
            grid("   ", "   ", "d P"), grid("   ", "d  ", "  P"), grid("d  ", "   ", "  P"), grid(" d ", "   ", "  P"),
            grid("d  ", "   ", "P  "), grid(" d ", "   ", "P  "), grid("  d", "   ", "P  "), grid("   ", "  d", "P  "));

    private MachineItemResources() {}

    private static String[] grid(String... rows) {
        return rows;
    }

    static void addAssetsTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTExtruderShapes.all().forEach((heat, shapes) -> shapes.forEach((shape, item) ->
                addAssets(files, names, item, shape.englishName(heat), shape.englishTooltip())));
        for (int number = 0; number < GTSelectorTags.all().size(); number++) {
            addAssets(files, names, GTSelectorTags.all().get(number), "Selector Tag", "Configuration: == " + number);
        }
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addAssets(Map<ResourceLocation, String> files, JsonObject names, DeferredItem<DescribedItem> item,
                                  String name, String tooltip) {
        GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"),
                GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
        names.addProperty(item.get().getDescriptionId(), name);
        names.addProperty(item.get().getDescriptionId() + ".tooltip", tooltip);
    }

    static void addDataTo(Map<ResourceLocation, String> files) {
        addShapes(files);
        addSelectorTags(files);
    }

    private static void addShapes(Map<ResourceLocation, String> files) {
        GTExtruderShapes.all().forEach((heat, shapes) -> shapes.forEach((shape, item) -> {
            ShapedRecipe recipe = shape.cutFrom()
                    .map(source -> new ShapedRecipe(patternOf(shape.cutterPosition()))
                            .with('P', ShapedRecipe.item(shapes.get(source).getId())))
                    .orElseGet(() -> new ShapedRecipe("hf", "xP").with('P', ShapedRecipe.tag(
                            MaterialItemTags.tagOf(MaterialCatalog.get().form("plateDouble"), heat.plate()))));
            ShapedRecipe.add(files, item.getId(), recipe.makesExactly(item.getId(), 1));
        }));
    }

    /** The shape in the middle of the grid, and the wire cutter somewhere around it. */
    private static List<String> patternOf(int cutterPosition) {
        StringBuilder cells = new StringBuilder("    P    ");
        cells.setCharAt(cutterPosition, 'x');
        return List.of(cells.substring(0, 3), cells.substring(3, 6), cells.substring(6, 9));
    }

    private static void addSelectorTags(Map<ResourceLocation, String> files) {
        JsonArray all = new JsonArray();
        GTSelectorTags.all().forEach(tag -> all.add(tag.getId().toString()));
        JsonObject itemTag = new JsonObject();
        itemTag.add("values", all);
        GeneratedPack.addJson(files, SELECTOR_TAGS.withPrefix("tags/item/"), itemTag);

        MaterialCatalog catalog = MaterialCatalog.get();
        ResourceLocation blank = GTSelectorTags.all().getFirst().getId();
        ShapedRecipe.add(files, blank, new ShapedRecipe("GhG", "SSS", "GwG")
                .with('G', ShapedRecipe.tag(MaterialItemTags.tagOf(catalog.form("gearGtSmall"), "AnyIronOrSteel")))
                .with('S', ShapedRecipe.tag(MaterialItemTags.tagOf(catalog.form("stick"), "AnyIronOrSteel")))
                .makes(blank, 1));
        ShapedRecipe.add(files, blank.withSuffix("_from_selector_tag"), ShapedRecipe.shapeless(blank, 1, ShapedRecipe.tag(SELECTOR_TAGS)));
        for (int i = 0; i < SELECTOR_PATTERNS.size(); i++) {
            ResourceLocation tag = GTSelectorTags.all().get(i + 1).getId();
            ShapedRecipe.add(files, tag, new ShapedRecipe(SELECTOR_PATTERNS.get(i))
                    .with('P', ShapedRecipe.tag(SELECTOR_TAGS)).makesExactly(tag, 1));
        }
    }
}
