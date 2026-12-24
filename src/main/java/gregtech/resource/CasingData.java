package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.registry.GTCasings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the drops of machine casings and the tags that say what mines them. Their item tags are with all others. */
final class CasingData {
    private static final ResourceLocation MINED_WITH_WRENCH = GregTech.id("mineable/wrench");

    private CasingData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTCasings.all().values().forEach(casings -> casings.forEach((material, block) -> {
            ResourceLocation id = block.getId();
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), dropsItself(id));
            Stream.of(MINED_WITH_WRENCH, BlockTags.MINEABLE_WITH_PICKAXE.location(), BlockTags.BEACON_BASE_BLOCKS.location())
                    .forEach(tag -> tags.computeIfAbsent(tag, name -> new JsonArray()).add(id.toString()));
            ToolLevels.tagOf(material.toolQuality()).ifPresent(level ->
                    tags.computeIfAbsent(level.location(), name -> new JsonArray()).add(id.toString()));
        }));
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
    }

    static JsonObject dropsItself(ResourceLocation block) {
        return JsonParser.parseString("""
                {
                  "type": "minecraft:block",
                  "pools": [{
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "%s"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}]
                  }]
                }""".formatted(block)).getAsJsonObject();
    }
}
