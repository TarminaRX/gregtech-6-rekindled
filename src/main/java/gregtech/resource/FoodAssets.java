package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTFood;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and names of food and cans. Each has a picture of its own. */
final class FoodAssets {
    private FoodAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTFood.items().forEach((type, item) -> {
            GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
            names.addProperty(item.get().getDescriptionId(), type.name());
            if (!type.tooltip().isEmpty()) names.addProperty(item.get().getDescriptionId() + ".tooltip", type.tooltip());
        });
        ResourceLocation can = GTFood.EMPTY_CAN.getId();
        GeneratedPack.addJson(files, can.withPrefix("models/item/"), GeneratedPack.flatItemModel(can.withPrefix("item/")));
        names.addProperty(GTFood.EMPTY_CAN.get().getDescriptionId(), "Empty Food Can");
        names.addProperty(GTFood.EMPTY_CAN.get().getDescriptionId() + ".tooltip", "Used for canning Food");
        addSandwich(files);
        names.addProperty(GTFood.SANDWICH_BLOCK.get().getDescriptionId(), "Sandwich");
        names.addProperty("itemGroup.gregtech.food", "GregTech: Nature & Foods");
        names.addProperty("itemGroup.gregtech.cans", "GregTech: Cans");
        names.addProperty("tooltip.gregtech.food", "Food: %s - Saturation: %s");
        names.addProperty("tooltip.gregtech.food.explosive", "smells like explosives");
        names.addProperty("tooltip.gregtech.food.rotten", "smells rotten");
        names.addProperty("tooltip.gregtech.food.feedcat", "Is usable as Cat Food");
        names.addProperty("tooltip.gregtech.food.feeddog", "Is usable as Dog Food");
        names.addProperty("tooltip.gregtech.food.feedpig", "Is usable as Pig Food");
        names.addProperty("tooltip.gregtech.food.feedchocolate", "Do not feed this to Pets!");
        names.addProperty("tooltip.gregtech.food.curezombie", "Can be used to cure strong Zombie Villagers");
        GeneratedPack.addEnglishNames(files, names);
    }

    /** It draws itself, because nobody can count the ways to make one. */
    private static void addSandwich(Map<ResourceLocation, String> files) {
        ResourceLocation path = GregTech.id("block/sandwich");
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", path.withSuffix("/toast_top").toString());
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("loader", GregTech.id("sandwich").toString());
        model.addProperty("render_type", "minecraft:cutout");
        model.add("textures", textures);
        GeneratedPack.addJson(files, path.withPrefix("models/"), model);
        JsonObject variant = new JsonObject();
        variant.addProperty("model", path.toString());
        JsonObject variants = new JsonObject();
        variants.add("", variant);
        CrucibleAssets.addBlock(files, GTFood.SANDWICH_BLOCK, variants, path);
    }
}
