package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.block.RockOreType;
import gregtech.block.RockShape;
import gregtech.block.RockType;
import gregtech.block.ToolLevels;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTRocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.LinkedHashMap;
import java.util.Map;

/** Creates the drops and tags of the rocks. */
final class RockData {
    private static final ResourceLocation COBBLESTONES = common("cobblestones");
    private static final ResourceLocation STONES = common("stones");
    private static final ResourceLocation ORES = common("ores");
    /** Fortune has a different range for every level, so each needs an entry. Nothing in vanilla goes above 3. */
    private static final int HIGHEST_FORTUNE = 10;

    private final Map<ResourceLocation, String> files;
    private final Map<ResourceLocation, JsonArray> blockTags = new LinkedHashMap<>();
    private final Map<ResourceLocation, JsonArray> itemTags = new LinkedHashMap<>();

    private RockData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        RockData data = new RockData(files);
        GTRocks.rocks().forEach((rock, shapes) -> shapes.forEach((shape, block) -> data.addRock(rock, shape, block)));
        GTRocks.rockOres().forEach(data::addRockOre);
        data.blockTags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));
        data.itemTags.forEach((tag, items) -> TagFiles.add(files, "tags/item/", tag, items));
    }

    private void addRock(RockType rock, RockShape shape, DeferredBlock<?> block) {
        String id = block.getId().toString();
        addMiningTags(rock.toolLevel(), id);
        if (rock.witherProof()) add(blockTags, BlockTags.WITHER_IMMUNE.location(), id);
        if (shape == RockShape.STONE) {
            // Lets caves, geodes and plants of neighbouring chunks treat it like stone.
            add(blockTags, BlockTags.BASE_STONE_OVERWORLD.location(), id);
            add(blockTags, STONES, id);
            add(itemTags, STONES, id);
        } else {
            add(blockTags, COBBLESTONES, id);
            add(itemTags, COBBLESTONES, id);
        }
        if (shape == RockShape.COBBLESTONE) {
            // Most of the ground is not vanilla stone any more, so tools and furnaces have to accept this.
            add(itemTags, ResourceLocation.withDefaultNamespace("stone_crafting_materials"), id);
            add(itemTags, ResourceLocation.withDefaultNamespace("stone_tool_materials"), id);
        }

        String cobblestone = GTRocks.rocks().get(rock).get(RockShape.COBBLESTONE).getId().toString();
        GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"),
                shape == RockShape.STONE ? table(silkTouch(id), item(cobblestone)) : table(item(id)));
    }

    private void addRockOre(RockOreType type, DeferredBlock<?> block) {
        String id = block.getId().toString();
        addMiningTags(type.toolLevel(), id);
        ResourceLocation oresOfMaterial = ORES.withSuffix("/" + ResourceNames.toSnakeCase(type.material()));
        add(blockTags, oresOfMaterial, id);
        add(itemTags, oresOfMaterial, id);

        MaterialCatalog catalog = MaterialCatalog.get();
        String rawOre = GTMaterialItems.find(catalog.form("oreRaw"), catalog.material(type.material()))
                .orElseThrow().getId().toString();
        JsonObject[] choices = new JsonObject[HIGHEST_FORTUNE + 2];
        choices[0] = silkTouch(id);
        for (int level = HIGHEST_FORTUNE; level > 0; level--) {
            JsonObject drop = enchanted(item(rawOre), "minecraft:fortune", level);
            choices[1 + HIGHEST_FORTUNE - level] = withCount(drop, """
                    { "type": "minecraft:uniform", "min": 2, "max": %d }""".formatted(2 * level + 3));
        }
        choices[HIGHEST_FORTUNE + 1] = withCount(item(rawOre), "2");
        GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), table(choices));
    }

    private void addMiningTags(int toolLevel, String id) {
        add(blockTags, BlockTags.MINEABLE_WITH_PICKAXE.location(), id);
        ToolLevels.tagOf(toolLevel).ifPresent(tag -> add(blockTags, tag.location(), id));
    }

    private static void add(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, String entry) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(entry);
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }

    private static JsonObject item(String id) {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", id);
        return entry;
    }

    private static JsonObject silkTouch(String id) {
        return enchanted(item(id), "minecraft:silk_touch", 1);
    }

    private static JsonObject enchanted(JsonObject entry, String enchantment, int level) {
        entry.add("conditions", JsonParser.parseString("""
                [{
                    "condition": "minecraft:match_tool",
                    "predicate": { "predicates": { "minecraft:enchantments": [
                        { "enchantments": "%s", "levels": { "min": %d } }
                    ] } }
                }]""".formatted(enchantment, level)));
        return entry;
    }

    private static JsonObject withCount(JsonObject entry, String count) {
        entry.add("functions", JsonParser.parseString("""
                [{ "function": "minecraft:set_count", "count": %s }]""".formatted(count)));
        return entry;
    }

    /** Drops the first choice whose conditions hold. */
    private static JsonObject table(JsonObject... choices) {
        JsonObject table = JsonParser.parseString("""
                {
                    "type": "minecraft:block",
                    "pools": [{
                        "rolls": 1,
                        "conditions": [{ "condition": "minecraft:survives_explosion" }],
                        "entries": [{ "type": "minecraft:alternatives", "children": [] }]
                    }]
                }""").getAsJsonObject();
        JsonArray children = table.getAsJsonArray("pools").get(0).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject()
                .getAsJsonArray("children");
        for (JsonObject choice : choices) children.add(choice);
        return table;
    }
}
