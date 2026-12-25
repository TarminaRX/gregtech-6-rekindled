package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTMultiblocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;

/** Creates the drops of large machines and their parts, and the tags that say which tool picks them up. */
final class MultiblockData {
    private MultiblockData() {}

    /** Has to run after the other tags were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTMultiblocks.mains().values().forEach(main -> add(files, tags, main.getId(), main.get().definition()));
        GTMultiblocks.parts().values().forEach(part -> add(files, tags, part.getId(), part.get().definition()));
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
    }

    private static void add(Map<ResourceLocation, String> files, Map<ResourceLocation, JsonArray> tags, ResourceLocation id, MachineDefinition definition) {
        GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), CasingData.dropsItself(id));
        addToTag(tags, switch (definition.harvestTool()) {
            case "wrench" -> GregTech.id("machines/mined_with_wrench");
            case "pickaxe" -> GregTech.id("machines/mined_with_pickaxe");
            case "axe" -> BlockTags.MINEABLE_WITH_AXE.location();
            default -> throw new IllegalStateException("No tag for " + definition.harvestTool());
        }, id);
        ToolLevels.tagOf(definition.harvestLevel()).ifPresent(level -> addToTag(tags, level.location(), id));
    }

    private static void addToTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }
}
