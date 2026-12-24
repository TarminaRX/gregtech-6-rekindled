package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the recipe of the bath. */
final class BathCrafting {
    private BathCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTMachines.basicMachines("bath").forEach(bath -> {
            String material = bath.get().definition().parameters().getString("gt.material");
            ShapedRecipe.add(files, bath.getId(), new ShapedRecipe("CwC", "PMP", "PPP")
                    .with('C', part("casingSmall", material)).with('M', part("casingMachine", material)).with('P', part("plate", material))
                    .makes(bath.getId(), 1));
        });
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
