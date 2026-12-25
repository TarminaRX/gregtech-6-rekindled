package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTHandwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.Map;

/** Creates the drops, mining tags and recipes of the blocks for work by hand. */
final class HandworkData {
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": "%s"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private HandworkData() {}

    /** Has to run after the tags of machines were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        GTHandwork.all().forEach(block -> {
            ResourceLocation id = block.getId();
            JsonObject loot = JsonParser.parseString(LOOT_TABLE.formatted(id)).getAsJsonObject();
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), loot);
            JsonArray entry = new JsonArray();
            entry.add(id.toString());
            ResourceLocation tool = (block.get().isMinedWithAxe() ? BlockTags.MINEABLE_WITH_AXE : BlockTags.MINEABLE_WITH_PICKAXE).location();
            GeneratedPack.addToTag(files, tool.withPrefix("tags/block/"), entry);
            int level = block.get().definition().harvestLevel();
            if (level > 0) GeneratedPack.addToTag(files, GregTech.id("tags/block/machine_harvest_level/" + level), entry);
        });
        HandworkCrafting.addTo(files);
    }
}
