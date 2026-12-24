package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;

/** Creates the models and names of molds, circuit parts and selector tags. Each has a picture of its own. */
final class TechnologyAssets {
    private TechnologyAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        for (GTTechnology.Entry entry : GTTechnology.entries()) {
            DeferredItem<Item> item = GTTechnology.get(entry.id());
            addModel(files, item);
            names.addProperty(item.get().getDescriptionId(), entry.name());
            if (!entry.tooltip().isEmpty()) names.addProperty(item.get().getDescriptionId() + ".tooltip", entry.tooltip());
        }
        GTSelectorTags.all().forEach(tag -> addModel(files, tag));
        names.addProperty(GTSelectorTags.NAME_KEY, "Selector Tag");
        names.addProperty(GTSelectorTags.TOOLTIP_KEY, "Configuration: == %s");
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addModel(Map<ResourceLocation, String> files, DeferredItem<Item> item) {
        GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"),
                GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
    }
}
