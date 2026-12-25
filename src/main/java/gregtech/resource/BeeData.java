package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.bee.Stings;
import gregtech.registry.GTBees;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the drops and tags of hives, bumbliaries, combs and stings. */
final class BeeData {
    /** Only a scoop gets it. What is inside drops by itself. */
    private static final String HIVE_DROPS = """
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

    private BeeData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GeneratedPack.addJson(files, GTBees.HIVE.getId().withPrefix("loot_table/blocks/"),
                JsonParser.parseString(HIVE_DROPS.formatted(GTBees.HIVE.getId(), GTBees.HIVE_COLOR.getId())).getAsJsonObject());
        GTBees.bumbliaries().forEach(block -> GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(block.getId())));

        TagFiles.add(files, "tags/block/", GregTech.id("mineable/scoop"), list(Stream.of(GTBees.HIVE.getId())));
        TagFiles.add(files, "tags/block/", BlockTags.MINEABLE_WITH_AXE.location(), list(GTBees.bumbliaries().stream().map(block -> block.getId())));
        TagFiles.add(files, "tags/item/", GTBees.COMBS.location(), list(GTBees.combs().values().stream().map(comb -> comb.getId())));
        TagFiles.add(files, "tags/item/", GTBees.CROSSBRED_COMBS.location(), list(GTBees.combs().entrySet().stream()
                .filter(comb -> comb.getKey().isCrossbred()).map(comb -> comb.getValue().getId())));
        List<ResourceLocation> stings = List.of(Stings.STING.location(), Stings.FIERY_STING.location());
        TagFiles.add(files, "tags/damage_type/", DamageTypeTags.BYPASSES_ARMOR.location(), list(stings.stream()));
        TagFiles.add(files, "tags/damage_type/", DamageTypeTags.IS_FIRE.location(), list(Stream.of(Stings.FIERY_STING.location())));
        BeeCrafting.addTo(files);
    }

    private static JsonArray list(Stream<ResourceLocation> ids) {
        JsonArray list = new JsonArray();
        ids.forEach(id -> list.add(id.toString()));
        return list;
    }
}
