package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTBurners;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the drops, tags and recipes of burning boxes for fluids, heat exchangers, diesel engines and automatic tools. */
final class BurnerData {
    private BurnerData() {}

    /** Has to run after the tags of other machines were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        GTBurners.all().forEach(block -> {
            MachineDefinition definition = block.get().definition();
            if (!definition.harvestTool().equals("wrench")) throw new IllegalStateException("Not picked up with a wrench: " + definition.displayName());
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), MachineData.dropsItself(block));
            for (String tag : new String[] {"machines/mined_with_wrench", "machine_harvest_level/" + definition.harvestLevel()}) {
                JsonArray entry = new JsonArray();
                entry.add(block.getId().toString());
                GeneratedPack.addToTag(files, GregTech.id("tags/block/" + tag), entry);
            }
        });
        BurnerCrafting.addTo(files);
    }
}
