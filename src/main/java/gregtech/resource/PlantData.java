package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import gregtech.registry.GTPlants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/** Creates the drops and tags of flowers and glowtus. */
final class PlantData {
    private PlantData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTPlants.flowers().forEach((type, flower) -> {
            addDrops(files, flower, flower.getId().toString());
            addDrops(files, GTPlants.pots().get(type), "minecraft:flower_pot", flower.getId().toString());
            JsonArray entry = listOf(flower);
            TagFiles.add(files, "tags/block/", BlockTags.FLOWERS.location(), entry);
            TagFiles.add(files, "tags/item/", ItemTags.FLOWERS.location(), entry);
            TagFiles.add(files, "tags/block/", BlockTags.REPLACEABLE_BY_TREES.location(), entry);
            TagFiles.add(files, "tags/block/", BlockTags.FLOWER_POTS.location(), listOf(GTPlants.pots().get(type)));
        });
        GTPlants.glowtus().forEach(glowtus -> addDrops(files, glowtus, glowtus.getId().toString()));
        PlantCrafting.addTo(files);
        BaleResources.addDataTo(files);
        BushResources.addDataTo(files);
    }

    private static void addDrops(Map<ResourceLocation, String> files, DeferredBlock<?> block, String... items) {
        JsonArray pools = new JsonArray();
        for (String item : items) {
            pools.add(JsonParser.parseString("""
                    {
                        "rolls": 1,
                        "conditions": [{ "condition": "minecraft:survives_explosion" }],
                        "entries": [{ "type": "minecraft:item", "name": "%s" }]
                    }""".formatted(item)));
        }
        var table = JsonParser.parseString("""
                { "type": "minecraft:block" }""").getAsJsonObject();
        table.add("pools", pools);
        GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), table);
    }

    private static JsonArray listOf(DeferredBlock<?> block) {
        JsonArray list = new JsonArray();
        list.add(block.getId().toString());
        return list;
    }
}
