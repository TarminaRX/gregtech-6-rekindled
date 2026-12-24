package gregtech.resource;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTTools;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates the models of tool heads and handles. Some tool materials have neither as an item. */
public final class ToolAssets {
    /** The forms whose looks tools borrow. */
    public static List<MaterialForm> partForms() {
        return List.of(GTTools.HARD_HAMMER_HEAD, MaterialCatalog.get().form("stick"));
    }

    private ToolAssets() {}

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        for (MaterialForm form : partForms()) {
            MaterialCatalog.get().materials().forEach(material -> {
                ResourceLocation model = MaterialAssets.sharedModel(form, material);
                GeneratedPack.addJson(files, model.withPrefix("models/"), MaterialAssets.tintedModel(model));
            });
        }
        return files;
    }
}
