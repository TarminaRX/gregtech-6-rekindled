package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTComputers;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models, names, drops and tags of the switches for USB sticks and hard drives. {@link SensorCrafting} has their recipes. */
final class ComputerResources {
    private static final int BLOCK = 16;

    private ComputerResources() {}

    static void addAssetsTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTComputers.switches().forEach(port -> {
            ResourceLocation model = port.getId().withPrefix("block/");
            GeneratedPack.addJson(files, model.withPrefix("models/"), cube("block/machine/" + port.getId().getPath() + "/"));
            CrucibleAssets.addBlock(files, port, ReactorAssets.variants("", model), model);
            names.addProperty(port.get().getDescriptionId(), port.get().definition().displayName());
        });
        GeneratedPack.addEnglishNames(files, names);
    }

    private static JsonObject cube(String folder) {
        ModelBox box = new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, ModelBox.ALL);
        JsonArray elements = new JsonArray();
        elements.add(box.element(side -> "#colored_" + partOf(side), true, false));
        elements.add(box.element(side -> "#overlay_" + partOf(side), false, false));
        JsonObject textures = new JsonObject();
        for (String layer : new String[] {"colored", "overlay"}) {
            for (String part : new String[] {"bottom", "top", "side"}) textures.addProperty(layer + "_" + part, GregTech.id(folder + layer + "/" + part).toString());
        }
        textures.addProperty("particle", "#colored_side");
        JsonObject model = ReactorAssets.blockModel(elements);
        model.add("textures", textures);
        return model;
    }

    private static String partOf(Direction side) {
        return side == Direction.DOWN ? "bottom" : side == Direction.UP ? "top" : "side";
    }

    /** Has to run after the other tags were created, because it adds to them. */
    static void addDataTo(Map<ResourceLocation, String> files) {
        GTComputers.switches().forEach(port -> {
            GeneratedPack.addJson(files, port.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(port.getId()));
            SensorData.addTags(files, port.getId(), port.get().definition());
        });
    }
}
