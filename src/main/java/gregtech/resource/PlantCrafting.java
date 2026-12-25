package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import gregtech.registry.GTPlants;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the recipes that turn flowers into dye, or into sticks if they have a wooden stem. A blade gives twice as many. */
final class PlantCrafting {
    private PlantCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTPlants.flowers().forEach((type, flower) -> {
            JsonObject ingredient = ShapedRecipe.item(flower.getId());
            String from = "_from_" + type.name();
            if (type.dye() != null) {
                ResourceLocation dye = part("dust", type.dye());
                ShapedRecipe.add(files, dye.withSuffix(from), ShapedRecipe.shapeless(dye, 1, ingredient));
            }
            if (type.wood() != null) {
                ResourceLocation stick = part("stick", type.wood());
                ShapedRecipe.add(files, stick.withSuffix(from), ShapedRecipe.shapeless(stick, 1, ingredient));
                ShapedRecipe.add(files, stick.withSuffix(from + "_with_saw"), new ShapedRecipe("s", "X").with('X', ingredient).makes(stick, 2));
                ShapedRecipe.add(files, stick.withSuffix(from + "_with_knife"), new ShapedRecipe("k", "X").with('X', ingredient).makes(stick, 2));
            }
        });
    }

    static JsonObject anyWoodenStick() {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyWood"));
    }

    private static ResourceLocation part(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return GregTech.id(ResourceNames.itemPath(catalog.form(form), catalog.material(material)));
    }
}
