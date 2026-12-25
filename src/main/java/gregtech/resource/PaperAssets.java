package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.item.PaperItem;
import gregtech.registry.GTPaper;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and names of everything that comes out of a printer. */
final class PaperAssets {
    private PaperAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTPaper.byId().values().forEach(entry -> {
            ResourceLocation id = entry.item().getId();
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("item/")));
            names.addProperty(entry.asItem().getDescriptionId(), entry.name());
            if (!entry.tooltip().isEmpty()) names.addProperty(entry.asItem().getDescriptionId() + ".tooltip", entry.tooltip());
        });
        names.addProperty(PaperItem.TOOLTIP + ".empty", "These Pages are Empty");
        names.addProperty(PaperItem.TOOLTIP + ".author", "by %s");
        names.addProperty(PaperItem.TOOLTIP + ".block", "Block Image: %s");
        GeneratedPack.addEnglishNames(files, names);
    }
}
