package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.mass.StorageInserterBlock;
import gregtech.registry.GTMassStorage;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;

/** Creates the drops and mining tags of mass storage, bookshelves and bottle crates, and starts their recipes. */
final class MassStorageData {
    /** Taped mass storage and bottle crates keep what is in them. */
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

    private MassStorageData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTMassStorage.byId().values().forEach(block -> {
            MachineDefinition machine = block.get() instanceof MachineBlock machineBlock
                    ? machineBlock.definition() : ((StorageInserterBlock) block.get()).definition();
            add(tags, switch (machine.harvestTool()) {
                case "wrench" -> GregTech.id("machines/mined_with_wrench");
                case "axe" -> BlockTags.MINEABLE_WITH_AXE.location();
                case "pickaxe" -> BlockTags.MINEABLE_WITH_PICKAXE.location();
                default -> throw new IllegalStateException("Nothing for storage is picked up with " + machine.harvestTool());
            }, block.getId());
            ToolLevels.tagOf(machine.harvestLevel()).ifPresent(level -> add(tags, level.location(), block.getId()));
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"),
                    JsonParser.parseString(LOOT_TABLE.formatted(block.getId(), GTMassStorage.CONTENTS.getId(),
                            BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(DataComponents.CONTAINER))).getAsJsonObject());
        });
        tags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));
        MassStorageCrafting.addTo(files);
    }

    private static void add(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }
}
