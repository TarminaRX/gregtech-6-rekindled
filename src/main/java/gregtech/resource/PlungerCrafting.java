package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the recipes of plungers: rubber on a rod of any material that is good for tools. */
final class PlungerCrafting {
    /** As for wrenches, the original only makes them of what it has this form of. */
    private static final MaterialForm RELATED_FORM = MaterialCatalog.get().form("toolHeadWrench");
    private static final MaterialForm ROD = MaterialCatalog.get().form("stick");

    private PlungerCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        CoverCrafting.addPressureValve(files);
        MaterialCatalog.get().materials().stream().filter(PlungerCrafting::isGoodForTools).forEach(material ->
                ShapedRecipe.materialItem(ROD, material).ifPresent(rod -> {
                    JsonObject recipe = new ShapedRecipe("xVV", " SV", "S f").with('S', rod)
                            .with('V', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("plate"), "AnyRubber")))
                            .makesTool(GTTools.PLUNGER.getId(), material.name(), material.name());
                    // It does not work mirrored.
                    recipe.addProperty("type", GTTools.EXACT_SHAPED_SERIALIZER.getId().toString());
                    ShapedRecipe.add(files, GTTools.PLUNGER.getId().withSuffix("/" + ResourceNames.toSnakeCase(material.name())), recipe);
                }));
    }

    private static boolean isGoodForTools(Material material) {
        return !material.isReplaced() && MaterialItemLookup.find(RELATED_FORM, material).isPresent()
                && !material.hasTag(MaterialTags.ANTIMATTER) && material.toolTypes() > 0 && !material.name().equals("Wood");
    }
}
