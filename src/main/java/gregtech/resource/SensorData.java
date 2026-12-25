package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTReactors;
import gregtech.registry.GTSensors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;

import java.util.Map;

/** Creates the drops, tags and recipes of sensors, instruments and the advanced button. */
final class SensorData {
    /** It keeps what it is set to. */
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{"function": "minecraft:copy_components", "source": "block_entity", "include": ["%s"]}]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private SensorData() {}

    /** Has to run after the other tags were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        GTSensors.sensors().values().forEach(sensor -> {
            addDrops(files, sensor.getId(), GTReactors.SENSOR_SETTINGS.getId());
            addTags(files, sensor.getId(), sensor.get().definition());
        });
        addDrops(files, GTSensors.BUTTON.getId(), GTSensors.BUTTON_SETTINGS.getId());
        addTags(files, GTSensors.BUTTON.getId(), GTSensors.BUTTON.get().definition());
        // As good as any other button in recipes, for example those of covers.
        JsonArray buttons = new JsonArray();
        buttons.add(GTSensors.BUTTON.getId().toString());
        TagFiles.add(files, "tags/item/", ItemTags.BUTTONS.location(), buttons);
        SensorCrafting.addTo(files);
    }

    private static void addDrops(Map<ResourceLocation, String> files, ResourceLocation block, ResourceLocation settings) {
        JsonObject drops = JsonParser.parseString(LOOT_TABLE.formatted(block, settings)).getAsJsonObject();
        GeneratedPack.addJson(files, block.withPrefix("loot_table/blocks/"), drops);
    }

    static void addTags(Map<ResourceLocation, String> files, ResourceLocation block, MachineDefinition definition) {
        addToTag(files, definition.harvestTool().equals("wrench") ? GregTech.id("machines/mined_with_wrench") : BlockTags.MINEABLE_WITH_PICKAXE.location(), block);
        ToolLevels.tagOf(definition.harvestLevel()).ifPresent(level -> addToTag(files, level.location(), block));
    }

    private static void addToTag(Map<ResourceLocation, String> files, ResourceLocation tag, ResourceLocation block) {
        JsonArray blocks = new JsonArray();
        blocks.add(block.toString());
        TagFiles.add(files, "tags/block/", tag, blocks);
    }
}
