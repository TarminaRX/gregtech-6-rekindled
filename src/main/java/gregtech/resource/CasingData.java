package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.MachineCasing;
import gregtech.block.ToolLevels;
import gregtech.material.MaterialForm;
import gregtech.registry.GTCasings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Creates the drops of machine casings and cast blocks, and the tags that say what mines them. Their item tags are with all others. */
final class CasingData {
    private static final ResourceLocation MINED_WITH_WRENCH = GregTech.id("mineable/wrench");

    private CasingData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        Set<MaterialForm> hulls = MachineCasing.ALL.stream().filter(MachineCasing::isHull).map(MachineCasing::form).collect(Collectors.toSet());
        GTCasings.all().forEach((form, casings) -> casings.forEach((material, block) -> {
            ResourceLocation id = block.getId();
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), dropsItself(id));
            if (hulls.contains(form)) tags.computeIfAbsent(MINED_WITH_WRENCH, name -> new JsonArray()).add(id.toString());
            Stream.of(BlockTags.MINEABLE_WITH_PICKAXE.location(), BlockTags.BEACON_BASE_BLOCKS.location())
                    .forEach(tag -> tags.computeIfAbsent(tag, name -> new JsonArray()).add(id.toString()));
            ToolLevels.tagOf(material.toolQuality()).ifPresent(level ->
                    tags.computeIfAbsent(level.location(), name -> new JsonArray()).add(id.toString()));
        }));
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
    }

    static JsonObject dropsItself(ResourceLocation block) {
        return JsonParser.parseString("""
                {
                  "type": "minecraft:block",
                  "pools": [{
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "%s"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}]
                  }]
                }""".formatted(block)).getAsJsonObject();
    }
}
