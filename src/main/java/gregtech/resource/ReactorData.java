package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineDefinition;
import gregtech.machine.reactor.Radiation;
import gregtech.registry.GTReactors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;

/** Creates the drops, tags and recipes of everything around reactors. */
final class ReactorData {
    /** Rods stay as used as they are, and sensors keep what they are set to. */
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
                    "include": ["%s", "%s"]
                  }]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private ReactorData() {}

    /** Has to run after the other tags were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTReactors.cores().forEach(core -> add(files, tags, core.getId(), core.get().definition()));
        GTReactors.rods().values().forEach(rod -> add(files, tags, rod.getId(), rod.get().definition()));
        add(files, tags, GTReactors.GEIGER_SENSOR.getId(), GTReactors.GEIGER_SENSOR.get().definition());
        tags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));

        JsonArray suit = new JsonArray();
        GTReactors.radiationSuit().values().forEach(piece -> suit.add(piece.getId().toString()));
        TagFiles.add(files, "tags/item/", Radiation.SUITS.location(), suit);
        ReactorCrafting.addTo(files);
    }

    private static void add(Map<ResourceLocation, String> files, Map<ResourceLocation, JsonArray> tags, ResourceLocation id, MachineDefinition definition) {
        JsonObject drops = JsonParser.parseString(LOOT_TABLE.formatted(id, GTReactors.ROD_STATE.getId(), GTReactors.SENSOR_SETTINGS.getId())).getAsJsonObject();
        GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), drops);
        addToTag(tags, switch (definition.harvestTool()) {
            case "wrench" -> GregTech.id("machines/mined_with_wrench");
            case "pickaxe" -> BlockTags.MINEABLE_WITH_PICKAXE.location();
            default -> throw new IllegalStateException("No tag for " + definition.harvestTool());
        }, id);
        ToolLevels.tagOf(definition.harvestLevel()).ifPresent(level -> addToTag(tags, level.location(), id));
    }

    private static void addToTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }
}
