package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Creates the crafting recipes of molds and copper wiring.
 *
 * <p>Other circuit parts come from machines. The recipe for the socket of a crystal processor is missing, because it
 * takes lasers and circuits.
 */
final class TechnologyData {
    private static final int EMPTY_FOOD_MOLD = 10800;
    private static final int COPPER_WIRING = 30001;
    private static final String STEEL = "AnyIronSteel";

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
        ShapedRecipe.add(files, GTTechnology.get(EMPTY_FOOD_MOLD).getId(), new ShapedRecipe("hf", "xP")
                .with('P', part("plateDouble", "StainlessSteel")).makes(GTTechnology.get(EMPTY_FOOD_MOLD).getId(), 1));
        ShapedRecipe.add(files, GTTechnology.get(COPPER_WIRING).getId(), new ShapedRecipe("WWW", "WxW", "WWW")
                .with('W', part("wireFine", "AnyCopper")).makes(GTTechnology.get(COPPER_WIRING).getId(), 1));
    }

    private static void foodMold(Map<ResourceLocation, String> files, int id, String... pattern) {
        ShapedRecipe.add(files, GTTechnology.get(id).getId(), new ShapedRecipe(pattern)
                .with('P', ShapedRecipe.item(GTTechnology.get(EMPTY_FOOD_MOLD).getId()))
                .makesExactly(GTTechnology.get(id).getId(), 1));
    }

    private static void bulletCasingMold(Map<ResourceLocation, String> files, int id, String plate) {
        ResourceLocation mold = GTTechnology.get(id).getId();
        ShapedRecipe.add(files, mold, new ShapedRecipe("TPT", "dyh", "SPS")
                .with('T', part("screw", STEEL)).with('P', part(plate, STEEL)).with('S', part("stick", STEEL))
                .makes(mold, 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
