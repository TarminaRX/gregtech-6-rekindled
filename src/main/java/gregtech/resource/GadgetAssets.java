package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.item.gadget.CompassItem;
import gregtech.item.gadget.CompassNeedle;
import gregtech.registry.GTGadgets;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and names of the small things in {@link GTGadgets}. */
final class GadgetAssets {
    private GadgetAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTGadgets.entries().forEach(entry -> {
            ResourceLocation id = entry.item().getId();
            JsonObject model = GeneratedPack.flatItemModel(id.withPrefix("item/"));
            if (entry.asItem() instanceof CompassItem) model = compass(files, id);
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), model);
            names.addProperty(entry.asItem().getDescriptionId(), entry.name());
            if (!entry.tooltip().isEmpty()) names.addProperty(entry.asItem().getDescriptionId() + ".tooltip", entry.tooltip());
        });
        names.addProperty("tooltip.gregtech.lighter.lights", "Can light things on Fire");
        names.addProperty("tooltip.gregtech.lighter.uses", "Remaining Uses: %s");
        names.addProperty("tooltip.gregtech.lighter.single_use", "Single Use");
        names.addProperty("tooltip.gregtech.lighter.chance", "Chance: %s%%");
        names.addProperty("tooltip.gregtech.gadget.unstackable", "Not usable when stacked!");
        names.addProperty("tooltip.gregtech.gadget.open_loot", "Rightclick this on a Block to loot");
        names.addProperty("message.gregtech.remote.added", "Coordinates added!");
        names.addProperty("message.gregtech.remote.removed", "Coordinates removed!");
        names.addProperty("message.gregtech.remote.full", "Cant hold more than 64 Coordinates per Dimension!");
        names.addProperty("message.gregtech.remote.impossible", "This cannot be added!");
        GeneratedPack.addEnglishNames(files, names);
    }

    /** One model for each place of the needle. The one of the item itself has the first. */
    private static JsonObject compass(Map<ResourceLocation, String> files, ResourceLocation id) {
        JsonArray overrides = new JsonArray();
        for (int picture = 0; picture < CompassNeedle.PICTURES; picture++) {
            ResourceLocation model = id.withPrefix("item/").withSuffix("/" + picture);
            GeneratedPack.addJson(files, model.withPrefix("models/"), withNeedle(id, picture));
            JsonObject predicate = new JsonObject();
            predicate.addProperty(GTGadgets.NEEDLE.toString(), (float) picture / CompassNeedle.PICTURES);
            JsonObject override = new JsonObject();
            override.add("predicate", predicate);
            override.addProperty("model", model.toString());
            overrides.add(override);
        }
        JsonObject compass = withNeedle(id, 0);
        compass.add("overrides", overrides);
        return compass;
    }

    private static JsonObject withNeedle(ResourceLocation id, int picture) {
        JsonObject model = GeneratedPack.flatItemModel(id.withPrefix("item/"));
        model.getAsJsonObject("textures").addProperty("layer1", GregTech.id("item/compass/needle_" + picture).toString());
        return model;
    }
}
