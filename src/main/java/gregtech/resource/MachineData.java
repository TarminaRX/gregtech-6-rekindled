package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;
import java.util.TreeMap;

/** Creates the drops and recipes of all machines, and the tags that say which tool picks them up. */
final class MachineData {
    private static final int HIGHEST_HARVEST_LEVEL = 4;

    private MachineData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        Map<Integer, JsonArray> byHarvestLevel = new TreeMap<>();
        for (int level = 0; level <= HIGHEST_HARVEST_LEVEL; level++) byHarvestLevel.put(level, new JsonArray());

        JsonArray minedWithPickaxe = new JsonArray();
        JsonArray minedWithWrench = new JsonArray();
        GTMachines.all().forEach(block -> {
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), dropsItself(block));
            (isStone(block) ? minedWithPickaxe : minedWithWrench).add(block.getId().toString());
            byHarvestLevel.get(block.get().definition().harvestLevel()).add(block.getId().toString());
        });
        // The files in data/*/tags/block connect these to the tools.
        byHarvestLevel.forEach((level, blocks) -> addTag(files, "machine_harvest_level/" + level, blocks));
        addTag(files, "machines/mined_with_pickaxe", minedWithPickaxe);
        addTag(files, "machines/mined_with_wrench", minedWithWrench);
        MachineCrafting.addTo(files);
    }

    /** The original has a stone variant of its machine block for bricks. All others are metal. */
    private static boolean isStone(DeferredBlock<? extends MachineBlock> block) {
        return block.get().definition().originalClass().endsWith("GeneratorBrick");
    }

    private static void addTag(Map<ResourceLocation, String> files, String name, JsonArray blocks) {
        JsonObject tag = new JsonObject();
        tag.add("values", blocks);
        GeneratedPack.addJson(files, GregTech.id("tags/block/" + name), tag);
    }

    private static JsonObject dropsItself(DeferredBlock<? extends MachineBlock> block) {
        return JsonParser.parseString("""
                {
                  "type": "minecraft:block",
                  "pools": [{
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "%s"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}]
                  }]
                }""".formatted(block.getId())).getAsJsonObject();
    }
}
