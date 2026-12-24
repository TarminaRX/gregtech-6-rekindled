package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.OreBlockType;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTOreBlocks;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Creates the loot tables of all ore blocks.
 *
 * <p>Fortune gives 1 to 1 + level pieces of raw ore, even together with silk touch. Without fortune, silk touch gives
 * the ore itself and any other tool gives the rubble. Loose ores and rubble always drop themselves without fortune.
 */
final class OreLootTables {
    private static final String FORTUNE = "minecraft:fortune";
    private static final String SILK_TOUCH = "minecraft:silk_touch";

    private OreLootTables() {}

    static void addTo(Map<ResourceLocation, String> files) {
        MaterialForm rawOre = MaterialCatalog.get().form("oreRaw");
        GTOreBlocks.all().forEach((type, blocks) -> blocks.forEach((material, block) -> {
            ResourceLocation id = block.getId();
            JsonArray choices = new JsonArray();
            if (!type.broken()) {
                choices.add(fortuneDrop(GTMaterialItems.find(rawOre, material).orElseThrow().getId()));
                if (!type.ground().isLoose()) choices.add(enchantedDrop(id, SILK_TOUCH));
            }
            choices.add(drop(rubbleOf(type, material)));
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), table(choices));
        }));
    }

    /** What is left without any enchantment. */
    private static ResourceLocation rubbleOf(OreBlockType type, Material material) {
        String path = type.blockPath(material);
        return GregTech.id(type.broken() || type.ground().isLoose() ? path : "broken_" + path);
    }

    private static JsonObject fortuneDrop(ResourceLocation item) {
        JsonObject drop = enchantedDrop(item, FORTUNE);
        drop.add("functions", JsonParser.parseString("""
                [{
                    "function": "minecraft:apply_bonus",
                    "enchantment": "%s",
                    "formula": "minecraft:uniform_bonus_count",
                    "parameters": { "bonusMultiplier": 1 }
                }]""".formatted(FORTUNE)));
        return drop;
    }

    private static JsonObject enchantedDrop(ResourceLocation item, String enchantment) {
        JsonObject drop = drop(item);
        drop.add("conditions", JsonParser.parseString("""
                [{
                    "condition": "minecraft:match_tool",
                    "predicate": { "predicates": { "minecraft:enchantments": [
                        { "enchantments": "%s", "levels": { "min": 1 } }
                    ] } }
                }]""".formatted(enchantment)));
        return drop;
    }

    private static JsonObject drop(ResourceLocation item) {
        JsonObject drop = new JsonObject();
        drop.addProperty("type", "minecraft:item");
        drop.addProperty("name", item.toString());
        return drop;
    }

    /** Drops the first choice whose conditions hold. Explosions can destroy it, as with other blocks. */
    private static JsonObject table(JsonArray choices) {
        JsonObject table = JsonParser.parseString("""
                {
                    "type": "minecraft:block",
                    "pools": [{
                        "rolls": 1,
                        "conditions": [{ "condition": "minecraft:survives_explosion" }],
                        "entries": [{ "type": "minecraft:alternatives" }]
                    }]
                }""").getAsJsonObject();
        table.getAsJsonArray("pools").get(0).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject()
                .add("children", choices);
        return table;
    }
}
