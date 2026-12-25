package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the drops and tags of item pipes, hoppers, long distance pipelines and pumps. */
final class TransportData {
    private static final ResourceLocation MACHINES = GregTech.id("machines/mined_with_wrench");
    private static final ResourceLocation MINED_WITH_WRENCH = GregTech.id("mineable/wrench");
    private static final int PIPELINE_LEVEL = 3;
    /** A hopper remembers how it is set, unless it is like a new one, so that those stack. */
    private static final String HOPPER_DROPS = """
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

    private TransportData() {}

    /** Has to run after the other tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTItemPipes.pipes().forEach(pipe -> {
            addDrop(files, pipe);
            addTags(tags, MINED_WITH_WRENCH, pipe, pipe.get().type().definition());
        });
        GTHoppers.hoppers().forEach(hopper -> {
            GeneratedPack.addJson(files, hopper.getId().withPrefix("loot_table/blocks/"),
                    JsonParser.parseString(HOPPER_DROPS.formatted(hopper.getId(), GTHoppers.SETTING.getId())).getAsJsonObject());
            addTags(tags, MACHINES, hopper, hopper.get().definition());
        });
        GTPipelines.machines().forEach(block -> {
            addDrop(files, block);
            addTags(tags, MACHINES, block, block.get().definition());
        });
        GTPipelines.pipelines().forEach(pipeline -> {
            addDrop(files, pipeline);
            addTag(tags, MINED_WITH_WRENCH, pipeline);
            ToolLevels.tagOf(PIPELINE_LEVEL).ifPresent(level -> addTag(tags, level.location(), pipeline));
        });
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
        addItemTags(files);
        TransportCrafting.addTo(files);
    }

    private static void addDrop(Map<ResourceLocation, String> files, DeferredBlock<?> block) {
        GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(block.getId()));
    }

    private static void addTags(Map<ResourceLocation, JsonArray> tags, ResourceLocation tool, DeferredBlock<?> block, MachineDefinition definition) {
        if (!definition.harvestTool().equals("wrench")) throw new IllegalStateException("Not picked up with a wrench: " + definition.displayName());
        addTag(tags, tool, block);
        ToolLevels.tagOf(definition.harvestLevel()).ifPresent(level -> addTag(tags, level.location(), block));
    }

    private static void addTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, DeferredBlock<?> block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.getId().toString());
    }

    /** Fluid pipes have some of the same forms, so this adds to tags that may exist already. */
    private static void addItemTags(Map<ResourceLocation, String> files) {
        GTItemPipes.byForm().forEach((form, pipes) -> {
            pipes.forEach((material, pipe) -> {
                ResourceLocation tag = MaterialItemTags.tagOf(form, material.name());
                GeneratedPack.addToTag(files, tag.withPrefix("tags/item/"), array(pipe.getId().toString()));
                Stream.concat(Stream.of(MaterialItemTags.tagOf(form)), Stream.of(MaterialGroup.values())
                                .filter(group -> group.members().contains(material)).map(group -> MaterialItemTags.tagOf(form, group.originalName())))
                        .forEach(group -> GeneratedPack.addToTag(files, group.withPrefix("tags/item/"), array("#" + tag)));
            });
        });
    }

    private static JsonArray array(String value) {
        JsonArray array = new JsonArray();
        array.add(value);
        return array;
    }
}
