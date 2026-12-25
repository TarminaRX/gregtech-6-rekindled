package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.registry.GTPlants;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the block states, models and English names of flowers, their pots and glowtus. */
final class PlantAssets {
    private static final String[] TURNS = {"0", "90", "180", "270"};

    private final Map<ResourceLocation, String> files;
    private final JsonObject englishNames = new JsonObject();

    private PlantAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        PlantAssets assets = new PlantAssets(files);
        assets.englishNames.addProperty("tooltip.gregtech.exists_in_real_life", "* exists in Real Life");
        GTPlants.flowers().forEach((type, flower) -> {
            ResourceLocation id = flower.getId();
            String key = Util.makeDescriptionId("block", id);
            assets.englishNames.addProperty(key, type.englishName());
            assets.englishNames.addProperty(key + ".hint", type.hint());
            assets.addPlant(id, "minecraft:block/cross", "cross", id);
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("block/")));

            ResourceLocation pot = GTPlants.pots().get(type).getId();
            assets.englishNames.addProperty(Util.makeDescriptionId("block", pot), "Potted " + type.englishName());
            assets.addPlant(pot, "minecraft:block/flower_pot_cross", "plant", id);
        });
        for (int color = 0; color < GTPlants.GLOWTUS_COLORS.size(); color++) {
            assets.addGlowtus(GTPlants.glowtus().get(color).getId(), GTPlants.GLOWTUS_COLORS.get(color) + " Glowtus");
        }
        BaleResources.addAssetsTo(files, assets.englishNames);
        BushResources.addAssetsTo(files, assets.englishNames);
        GeneratedPack.addEnglishNames(files, assets.englishNames);
    }

    private void addPlant(ResourceLocation id, String parent, String slot, ResourceLocation texture) {
        addJson(id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(id.withPrefix("block/")));
        addJson(id.withPrefix("models/block/"), """
                { "parent": "%s", "render_type": "minecraft:cutout", "textures": { "%s": "%s" } }"""
                .formatted(parent, slot, texture.withPrefix("block/")));
    }

    /** Turned at random, like the lily pads of vanilla, but in its own colours. */
    private void addGlowtus(ResourceLocation id, String name) {
        ResourceLocation model = id.withPrefix("block/");
        englishNames.addProperty(Util.makeDescriptionId("block", id), name);
        StringBuilder variants = new StringBuilder();
        for (String turn : TURNS) variants.append(variants.isEmpty() ? "" : ", ").append("{ \"model\": \"%s\", \"y\": %s }".formatted(model, turn));
        addJson(id.withPrefix("blockstates/"), """
                { "variants": { "": [%s] } }""".formatted(variants));
        addJson(id.withPrefix("models/block/"), """
                {
                    "ambientocclusion": false, "render_type": "minecraft:cutout",
                    "textures": { "particle": "%1$s", "texture": "%1$s" },
                    "elements": [{ "from": [0, 0.25, 0], "to": [16, 0.25, 16], "faces": {
                        "down": { "uv": [16, 16, 0, 0], "texture": "#texture" }, "up": { "uv": [16, 0, 0, 16], "texture": "#texture" }
                    } }]
                }""".formatted(model));
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(model));
    }

    private void addJson(ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
