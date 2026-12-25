package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;

import java.util.Map;

/** Creates the recipes of covers. None of their patterns works mirrored. */
final class CoverCrafting {
    private static final String IRON = MaterialGroup.IRON_OR_STEEL.originalName();
    private static final String COPPER = MaterialGroup.COPPER.originalName();
    private static final int BLANK = 1000;
    private static final int ITEM_FILTER = 1023;
    private static final int FLUID_FILTER = 1024;

    private CoverCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        add(files, BLANK, new ShapedRecipe("Sh", "Pd").with('P', part("plate", "Aluminium")).with('S', part("screw", "Aluminium")));
        add(files, 1001, onBlank("C", "Q").with('C', ShapedRecipe.tag(Tags.Items.PLAYER_WORKSTATIONS_CRAFTING_TABLES.location())));
        add(files, 1003, circuit(1, "Tin").with('B', vanilla("lever")));
        add(files, 1005, circuit(1, "Tin").with('B', vanilla("redstone_torch")));
        add(files, 1006, circuit(2, COPPER).with('B', vanilla("lever")));
        add(files, 1020, new ShapedRecipe("RRR", "RwR", "RRR").with('R', part("stick", IRON)));
        add(files, 1021, onBlank("BQB", "WXW").with('W', part("cableGt01", "Tin")).with('B', ShapedRecipe.tag(ItemTags.BUTTONS.location()))
                .with('X', vanilla("comparator")));
        add(files, 1022, new ShapedRecipe("RRR", "RXR", "RRR").with('R', part("stick", IRON)).with('X', part("rotor", IRON)));
        add(files, ITEM_FILTER, onBlank(" Z ", "ZQZ", " Z ").with('Z', part("foil", "Zinc")));
        add(files, FLUID_FILTER, onBlank("Z Z", " Q ", "Z Z").with('Z', part("foil", "Zinc")));
        add(files, 1025, circuit(2, "Tin").with('B', vanilla("comparator")));
        add(files, 1026, onBlank("TwT", "PQP", "TdT").with('P', part("plate", "StainlessSteel")).with('T', part("screw", "StainlessSteel")));
        // Another way to reset them.
        for (int filter : new int[] {ITEM_FILTER, FLUID_FILTER}) {
            ResourceLocation id = GTTechnology.get(filter).getId();
            ShapedRecipe.add(files, id.withSuffix("_reset"), ShapedRecipe.shapeless(id, 1, ShapedRecipe.item(id)));
        }
    }

    /** With a blank cover for the letter Q. */
    private static ShapedRecipe onBlank(String... pattern) {
        return new ShapedRecipe(pattern).with('Q', ShapedRecipe.item(GTTechnology.get(BLANK).getId()));
    }

    /** A cover with a circuit. Something for the letter B tells it apart from the others. */
    private static ShapedRecipe circuit(int tier, String cable) {
        return onBlank("BW", "CQ").with('C', ShapedRecipe.tag(CircuitTags.atLeast(tier))).with('W', part("cableGt01", cable));
    }

    private static JsonObject vanilla(String item) {
        return ShapedRecipe.item(ResourceLocation.withDefaultNamespace(item));
    }

    private static void add(Map<ResourceLocation, String> files, int number, ShapedRecipe recipe) {
        ResourceLocation cover = GTTechnology.get(number).getId();
        ShapedRecipe.add(files, cover, recipe.makesExactly(cover, 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
