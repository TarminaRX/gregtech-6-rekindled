package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTLogistics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;

/** Creates the drops, mining tags and recipes of everything for logistics, and of extenders, bridges and filters. */
final class LogisticsData {
    /** Drums and filters keep what they are set to. */
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{
                    "function": "minecraft:copy_components",
                    "source": "block_entity",
                    "include": ["%s", "%s", "%s"]
                  }]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private LogisticsData() {}

    /** Has to run after the other tags were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        add(files, tags, GTLogistics.WIRE.getId(), GTLogistics.WIRE.get().definition());
        add(files, tags, GTLogistics.DRUM.getId(), GTLogistics.DRUM.get().definition());
        GTExtenders.all().values().forEach(block -> add(files, tags, block.getId(), block.get().definition()));
        tags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));
        LogisticsCrafting.addTo(files);
    }

    private static void add(Map<ResourceLocation, String> files, Map<ResourceLocation, JsonArray> tags, ResourceLocation id, MachineDefinition definition) {
        JsonObject drops = JsonParser.parseString(LOOT_TABLE.formatted(id, GTLogistics.DRUM_CONTENTS.getId(),
                GTExtenders.ITEM_FILTER_SETTINGS.getId(), GTExtenders.FORM_FILTER_SETTINGS.getId())).getAsJsonObject();
        GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), drops);
        addToTag(tags, switch (definition.harvestTool()) {
            case "wrench" -> GregTech.id("machines/mined_with_wrench");
            case "cutter" -> GregTech.id("machines/mined_with_wire_cutter");
            case "pickaxe" -> BlockTags.MINEABLE_WITH_PICKAXE.location();
            default -> throw new IllegalStateException("No tag for " + definition.harvestTool());
        }, id);
        ToolLevels.tagOf(definition.harvestLevel()).ifPresent(level -> addToTag(tags, level.location(), id));
    }

    private static void addToTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }
}
