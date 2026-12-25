package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;

/** Creates the drops and tags of chests, safes, drawers, lockers, crafting tables and the like, and adds their recipes. */
final class ContainerData {
    /** The contents drop by themselves. A chest that nobody has opened yet keeps its secret, also as an item. */
    private static final String DROPS = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{"function": "minecraft:copy_components", "source": "block_entity",
                    "include": ["minecraft:custom_name", "minecraft:container_loot"]}]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private ContainerData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTStorage.byId().forEach((number, block) -> {
            MachineDefinition definition = GTStorage.definition(number);
            ResourceLocation id = block.getId();
            if (block != GTStorage.GARBAGE_DUMP) {
                JsonObject drops = block == GTStorage.LOOT_CRATE ? CasingData.dropsItself(id)
                        : JsonParser.parseString(DROPS.formatted(id)).getAsJsonObject();
                GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), drops);
            }
            tags.computeIfAbsent(minedWith(definition.harvestTool()), name -> new JsonArray()).add(id.toString());
            ToolLevels.tagOf(definition.harvestLevel()).ifPresent(level ->
                    tags.computeIfAbsent(level.location(), name -> new JsonArray()).add(id.toString()));
        });
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
        ContainerCrafting.addTo(files);
    }

    private static ResourceLocation minedWith(String tool) {
        return switch (tool) {
            case "pickaxe" -> BlockTags.MINEABLE_WITH_PICKAXE.location();
            case "axe" -> BlockTags.MINEABLE_WITH_AXE.location();
            case "wrench" -> GregTech.id("machines/mined_with_wrench");
            default -> throw new IllegalStateException("Nothing is mined with a " + tool);
        };
    }
}
