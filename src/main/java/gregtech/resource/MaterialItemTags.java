package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMaterialItems;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Creates the item tags of all material items. Tags replace the OreDictionary of old Minecraft versions.
 *
 * <p>Every combination gets its own tag ({@code c:plates/bronze}) and every form gets one that contains all of them
 * ({@code c:plates}).
 */
public final class MaterialItemTags {
    /** Forms that other mods know under a common name. All other forms keep their tags in our own namespace. */
    private static final Map<String, String> COMMON_NAMES = Map.of(
            "ingot", "ingots",
            "nugget", "nuggets",
            "dust", "dusts",
            "gem", "gems",
            "plate", "plates",
            "stick", "rods",
            "gearGt", "gears",
            "oreRaw", "raw_materials");

    private MaterialItemTags() {}

    /** The tag that contains all items of a form. */
    public static ResourceLocation tagOf(MaterialForm form) {
        String commonName = COMMON_NAMES.get(form.name());
        return commonName != null
                ? ResourceLocation.fromNamespaceAndPath("c", commonName)
                : GregTech.id(ResourceNames.toSnakeCase(form.name()));
    }

    /** The tag for one material in one form. */
    public static ResourceLocation tagOf(MaterialForm form, Material material) {
        return tagOf(form).withSuffix("/" + ResourceNames.toSnakeCase(material.name()));
    }

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        GTMaterialItems.all().forEach((form, items) -> {
            JsonArray tagsOfForm = new JsonArray();
            items.forEach((material, item) -> {
                ResourceLocation tag = tagOf(form, material);
                JsonArray content = new JsonArray();
                content.add(item.getId().toString());
                addTag(files, tag, content);
                tagsOfForm.add("#" + tag);
            });
            addTag(files, tagOf(form), tagsOfForm);
        });
        return files;
    }

    private static void addTag(Map<ResourceLocation, String> files, ResourceLocation tag, JsonArray values) {
        JsonObject content = new JsonObject();
        content.add("values", values);
        GeneratedPack.addJson(files, tag.withPrefix("tags/item/"), content);
    }
}
