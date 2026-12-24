package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.registry.GTRocks;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/** Creates the block states, models and English names of the rocks. */
final class RockAssets {
    private RockAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        englishNames.addProperty(GTRocks.TAB_TITLE, "Rocks");
        GTRocks.rocks().forEach((rock, shapes) -> shapes.forEach((shape, block) ->
                addBlock(files, englishNames, block, shape.englishName(rock.englishName()))));
        GTRocks.rockOres().forEach((type, block) -> addBlock(files, englishNames, block, type.englishName()));
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    private static void addBlock(
            Map<ResourceLocation, String> files, JsonObject englishNames, DeferredBlock<?> block, String englishName) {
        ResourceLocation id = block.getId();
        String model = id.withPrefix("block/").toString();
        englishNames.addProperty(Util.makeDescriptionId("block", id), englishName);
        addJson(files, id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(model));
        addJson(files, id.withPrefix("models/item/"), """
                { "parent": "%s" }""".formatted(model));
        addJson(files, id.withPrefix("models/block/"), """
                { "parent": "minecraft:block/cube_all", "textures": { "all": "%s" } }""".formatted(model));
    }

    private static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
