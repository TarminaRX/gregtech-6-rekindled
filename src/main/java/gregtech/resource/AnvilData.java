package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.anvil.AnvilType;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTAnvils;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Creates the drops, recipes and mining tags of the anvils. */
public final class AnvilData {
    /** The dropped item keeps the durability that the anvil had left. */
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
                    "include": ["gregtech:anvil_durability"]
                  }]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private AnvilData() {}

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        GTAnvils.byType().forEach((type, block) -> {
            ResourceLocation id = block.getId();
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"),
                    JsonParser.parseString(LOOT_TABLE.formatted(id)).getAsJsonObject());
            if (type.isStone() && !type.materialName().equals("Stone")) return; // Their stone blocks do not exist yet.
            HammerCrafting.add(files, id, HammerCrafting.shaped(ingredientOf(type), id, "XXX", "hX ", "XXX"));
        });
        addTag(files, "anvils/mined_with_pickaxe", type -> !type.isWood());
        addTag(files, "anvils/mined_with_axe", AnvilType::isWood);
        return files;
    }

    private static JsonObject ingredientOf(AnvilType type) {
        if (type.isStone()) return HammerCrafting.item(ResourceLocation.withDefaultNamespace("stone"));
        MaterialCatalog catalog = MaterialCatalog.get();
        return HammerCrafting.tag(
                MaterialItemTags.tagOf(catalog.form("ingot"), catalog.material(type.ingredientMaterial())));
    }

    private static void addTag(Map<ResourceLocation, String> files, String tag, Predicate<AnvilType> condition) {
        JsonArray values = new JsonArray();
        GTAnvils.byType().forEach((type, block) -> {
            if (condition.test(type)) values.add(block.getId().toString());
        });
        JsonObject content = new JsonObject();
        content.add("values", values);
        GeneratedPack.addJson(files, GregTech.id("tags/block/" + tag), content);
    }
}
