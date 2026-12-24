package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCreativeTabs;
import gregtech.registry.GTMaterialItems;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Creates the models and English names of all material items. */
public final class MaterialAssets {
    private MaterialAssets() {}

    /**
     * The model that all items with this form and texture set share, such as every "metallic plate".
     *
     * <p>Only the tint differs between those items. Sharing the model saves the memory of tens of thousands of copies.
     */
    public static ResourceLocation sharedModel(MaterialForm form, Material material) {
        return GregTech.id("item/" + texturePath(form, material));
    }

    /** Where the texture of a material item is, below {@code textures/item} and without the file ending. */
    public static String texturePath(MaterialForm form, Material material) {
        return "material/" + ResourceNames.toSnakeCase(material.itemTextureSet())
                + "/" + ResourceNames.toSnakeCase(form.textureSet());
    }

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        JsonObject englishNames = new JsonObject();
        MaterialCatalog catalog = MaterialCatalog.get();

        GTMaterialItems.all().forEach((form, items) -> {
            englishNames.addProperty(GTCreativeTabs.titleKey(form), form.category());
            items.forEach((material, item) -> {
                ResourceLocation id = item.getId();
                englishNames.addProperty(Util.makeDescriptionId("item", id), catalog.englishName(form, material));
                GeneratedPack.addJson(files, id.withPrefix("models/item/"), placeholderModel());
                GeneratedPack.addJson(files, sharedModel(form, material).withPrefix("models/"),
                        tintedModel(sharedModel(form, material)));
            });
        });
        GeneratedPack.addJson(files, GregTech.id("lang/en_us"), englishNames);
        return files;
    }

    /** Stands in until {@code MaterialItemRendering} swaps in the shared model. Without it the game logs an error. */
    private static JsonObject placeholderModel() {
        JsonObject model = new JsonObject();
        model.addProperty("gui_light", "front");
        return model;
    }

    /** The bottom layer takes the colour of the material, the overlay keeps its own. */
    private static JsonObject tintedModel(ResourceLocation texture) {
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", texture.toString());
        textures.addProperty("layer1", texture.withSuffix("_overlay").toString());

        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        model.add("textures", textures);
        return model;
    }
}
