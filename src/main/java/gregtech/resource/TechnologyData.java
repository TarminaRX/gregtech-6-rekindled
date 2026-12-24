package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * Creates the crafting recipes of molds and selector tags.
 *
 * <p>Circuit parts come from machines. The recipes for the empty food mold and for copper wiring are missing, because
 * they take a wire cutter, and so is the one for the socket of a crystal processor, which takes lasers and circuits.
 */
final class TechnologyData {
    private static final int EMPTY_FOOD_MOLD = 10800;
    private static final String STEEL = "AnyIronSteel";
    private static final String IRON_OR_STEEL = "AnyIronOrSteel";

    /** Where the screwdriver lies next to a selector tag, for the numbers from 1 to 24. It turns like a dial. */
    private static final List<String[]> SELECTOR_PATTERNS = List.of(
            pattern("d ", " P"), pattern("d", "P"), pattern(" d", "P "), pattern("Pd"),
            pattern("P ", " d"), pattern("P", "d"), pattern(" P", "d "), pattern("dP"),
            pattern("P d"), pattern("P  ", "  d"), pattern("P  ", "   ", "  d"), pattern("P ", "  ", " d"),
            pattern("P", " ", "d"), pattern(" P", "  ", "d "), pattern("  P", "   ", "d  "), pattern("  P", "d  "),
            pattern("d P"), pattern("d  ", "  P"), pattern("d  ", "   ", "  P"), pattern("d ", "  ", " P"),
            pattern("d", " ", "P"), pattern(" d", "  ", "P "), pattern("  d", "   ", "P  "), pattern("  d", "P  "));

    private TechnologyData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        foodMold(files, 10801, "h ", " P");
        foodMold(files, 10802, "h", "P");
        foodMold(files, 10803, " h", "P ");
        foodMold(files, 10804, "Ph");
        foodMold(files, 10805, "P ", " h");
        bulletCasingMold(files, 10896, "plateDouble");
        bulletCasingMold(files, 10897, "plateTriple");
        bulletCasingMold(files, 10898, "plateQuadruple");
        addSelectorTags(files);
    }

    private static void foodMold(Map<ResourceLocation, String> files, int id, String... pattern) {
        addUnmirrored(files, GTTechnology.get(id).getId(), new ShapedRecipe(pattern)
                .with('P', ShapedRecipe.item(GTTechnology.get(EMPTY_FOOD_MOLD).getId())));
    }

    private static void bulletCasingMold(Map<ResourceLocation, String> files, int id, String plate) {
        ResourceLocation mold = GTTechnology.get(id).getId();
        ShapedRecipe.add(files, mold, new ShapedRecipe("TPT", "dyh", "SPS")
                .with('T', part("screw", STEEL)).with('P', part(plate, STEEL)).with('S', part("stick", STEEL))
                .makes(mold, 1));
    }

    private static void addSelectorTags(Map<ResourceLocation, String> files) {
        ResourceLocation blank = GTSelectorTags.all().getFirst().getId();
        ShapedRecipe.add(files, blank, new ShapedRecipe("GhG", "SSS", "GwG")
                .with('G', part("gearGtSmall", IRON_OR_STEEL)).with('S', part("stick", IRON_OR_STEEL)).makes(blank, 1));

        ResourceLocation any = GregTech.id("selector_tags");
        JsonArray items = new JsonArray();
        GTSelectorTags.all().forEach(tag -> items.add(tag.getId().toString()));
        JsonObject content = new JsonObject();
        content.add("values", items);
        GeneratedPack.addJson(files, any.withPrefix("tags/item/"), content);

        ShapedRecipe.add(files, blank.withSuffix("_reset"), ShapedRecipe.shapeless(blank, 1, ShapedRecipe.tag(any)));
        for (int number = 1; number < GTSelectorTags.all().size(); number++) {
            addUnmirrored(files, GTSelectorTags.all().get(number).getId(),
                    new ShapedRecipe(SELECTOR_PATTERNS.get(number - 1)).with('P', ShapedRecipe.tag(any)));
        }
    }

    private static void addUnmirrored(Map<ResourceLocation, String> files, ResourceLocation item, ShapedRecipe recipe) {
        JsonObject json = recipe.makes(item, 1);
        json.addProperty("type", GTSelectorTags.UNMIRRORED_SERIALIZER.getId().toString());
        ShapedRecipe.add(files, item, json);
    }

    private static String[] pattern(String... rows) {
        return rows;
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
