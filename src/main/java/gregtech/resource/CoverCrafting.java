package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the recipes of covers. None of their patterns works mirrored. */
final class CoverCrafting {
    private static final String IRON = MaterialGroup.IRON_OR_STEEL.originalName();
    private static final int BLANK = 1000;

    private CoverCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        add(files, BLANK, new ShapedRecipe("Sh", "Pd").with('P', part("plate", "Aluminium")).with('S', part("screw", "Aluminium")));
        add(files, 1022, new ShapedRecipe("RRR", "RXR", "RRR").with('R', part("stick", IRON)).with('X', part("rotor", IRON)));
    }

    private static void add(Map<ResourceLocation, String> files, int number, ShapedRecipe recipe) {
        ResourceLocation cover = GTTechnology.get(number).getId();
        ShapedRecipe.add(files, cover, recipe.makesExactly(cover, 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
