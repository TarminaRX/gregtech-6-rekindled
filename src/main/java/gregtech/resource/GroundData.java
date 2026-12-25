package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import gregtech.material.ResourceNames;
import gregtech.registry.GTFeatures;
import gregtech.registry.GTGround;
import gregtech.registry.GTGround.Ground;
import gregtech.registry.GTGround.Kind;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import gregtech.worldgen.TreesOnSurfaceFeature;
import gregtech.worldgen.ground.GroundFeature;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Creates the drops, tags and recipes of the ground, and puts it into the world. */
final class GroundData {
    /** What the original calls {@code itemClay}: balls of clay in any colour. */
    static final ResourceLocation CLAY_BALLS = GregTech.id("clay_balls");
    /** What it calls {@code blockClay}. */
    static final ResourceLocation CLAY_BLOCKS = GregTech.id("clay_blocks");

    private static final int PIECES = 4;
    private static final int GRASS_PER_DYE = 8;
    private static final int HIGHEST_FORTUNE = 10;

    private record Smelted(String item, int meta, int count) {}

    private record Smelting(Smelted input, Smelted output, float experience) {}

    private GroundData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTGround.all().forEach(ground -> {
            GeneratedPack.addJson(files, ground.block().getId().withPrefix("loot_table/blocks/"), lootOf(ground));
            boolean isCrystal = ground.kind() == Kind.CRYSTAL;
            tag(files, "block", (isCrystal ? BlockTags.MINEABLE_WITH_PICKAXE : BlockTags.MINEABLE_WITH_SHOVEL).location(), id(ground));
            if (isCrystal) {
                ResourceLocation ores = ResourceLocation.fromNamespaceAndPath("c", "ores/" + ResourceNames.toSnakeCase(ground.material()));
                tag(files, "block", ores, id(ground));
                tag(files, "item", ores, id(ground));
            }
            if (ground.kind() == Kind.GRASS) {
                tag(files, "block", BlockTags.DIRT.location(), id(ground));
                tag(files, "block", TreesOnSurfaceFeature.GROUND.location(), id(ground));
            }
            if (ground.kind() == Kind.CLAY) tag(files, "item", CLAY_BLOCKS, id(ground));
        });
        tag(files, "item", CLAY_BLOCKS, "minecraft:clay");
        tag(files, "item", CLAY_BALLS, "minecraft:clay_ball");
        GTGround.balls().forEach((ground, ball) -> {
            if (ground.kind() == Kind.CLAY) tag(files, "item", CLAY_BALLS, ball.item().getId().toString());
        });
        addCrafting(files);
        addSmelting(files);
        for (GroundFeature.Dimension dimension : GroundFeature.Dimension.values()) addToWorld(files, dimension);
    }

    private static String id(Ground ground) {
        return ground.block().getId().toString();
    }

    private static void tag(Map<ResourceLocation, String> files, String registry, ResourceLocation tag, String entry) {
        JsonArray entries = new JsonArray();
        entries.add(entry);
        TagFiles.add(files, "tags/" + registry + "/", tag, entries);
    }

    // Drops

    private static JsonObject lootOf(Ground ground) {
        JsonObject self = item(id(ground), "1");
        return switch (ground.kind()) {
            case SAND -> table(self);
            case GRASS -> table(silkTouch(self), item("minecraft:dirt", "1"));
            case CLAY, SOFT -> table(silkTouch(self), item(GTGround.balls().containsKey(ground)
                    ? GTGround.balls().get(ground).item().getId().toString() : form("ingot", ground.material()), String.valueOf(PIECES)));
            case CRYSTAL -> {
                String ore = form("oreRaw", ground.material());
                JsonObject[] choices = new JsonObject[HIGHEST_FORTUNE + 2];
                choices[0] = silkTouch(self);
                for (int level = HIGHEST_FORTUNE; level > 0; level--) {
                    choices[1 + HIGHEST_FORTUNE - level] = enchanted(item(ore, """
                            { "type": "minecraft:uniform", "min": 2, "max": %d }""".formatted(2 * level + 3)), "minecraft:fortune", level);
                }
                choices[HIGHEST_FORTUNE + 1] = item(ore, "2");
                yield table(choices);
            }
        };
    }

    private static String form(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return GTMaterialItems.find(catalog.form(form), catalog.material(material)).orElseThrow().getId().toString();
    }

    private static JsonObject item(String id, String count) {
        return JsonParser.parseString("""
                { "type": "minecraft:item", "name": "%s", "functions": [{ "function": "minecraft:set_count", "count": %s }] }"""
                .formatted(id, count)).getAsJsonObject();
    }

    private static JsonObject silkTouch(JsonObject entry) {
        return enchanted(entry, "minecraft:silk_touch", 1);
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

    /** Drops the first choice whose conditions hold. */
    private static JsonObject table(JsonObject... choices) {
        JsonArray children = new JsonArray();
        for (JsonObject choice : choices) children.add(choice);
        return JsonParser.parseString("""
                {
                    "type": "minecraft:block",
                    "pools": [{
                        "rolls": 1,
                        "conditions": [{ "condition": "minecraft:survives_explosion" }],
                        "entries": [{ "type": "minecraft:alternatives", "children": %s }]
                    }]
                }""".formatted(children)).getAsJsonObject();
    }

    // Recipes

    private static void addCrafting(Map<ResourceLocation, String> files) {
        GTGround.balls().forEach((ground, ball) -> {
            ResourceLocation block = ground.block().getId();
            ResourceLocation item = ball.item().getId();
            ShapedRecipe.add(files, block, new ShapedRecipe("XX", "XX").with('X', ShapedRecipe.item(item)).makes(block, 1));
            ShapedRecipe.add(files, item, ShapedRecipe.shapeless(item, PIECES, ShapedRecipe.item(block)));
            if (ground.kind() != Kind.CLAY) return;
            ShapedRecipe.add(files, item.withPrefix("plate_from_"), new ShapedRecipe("R", "C")
                    .with('R', ShapedRecipe.tag(GTTools.usableAs("rolling_pin").location())).with('C', ShapedRecipe.item(item))
                    .makes(ResourceLocation.parse(form("plate", ground.material())), 1));
        });
        ResourceLocation grass = BuiltInRegistries.ITEM.getKey(Items.GRASS_BLOCK);
        GTGround.GRASSES.forEach((dye, dyed) -> {
            ResourceLocation block = dyed.block().getId();
            JsonObject[] ingredients = new JsonObject[GRASS_PER_DYE + 1];
            for (int i = 0; i < GRASS_PER_DYE; i++) ingredients[i] = ShapedRecipe.item(grass);
            ingredients[GRASS_PER_DYE] = ShapedRecipe.tag(dye.getTag().location());
            ShapedRecipe.add(files, block, ShapedRecipe.shapeless(block, GRASS_PER_DYE, ingredients));
            ShapedRecipe.add(files, block.withPrefix("grass_block_from_"), ShapedRecipe.shapeless(grass, 1, ShapedRecipe.item(block)));
        });
    }

    private static void addSmelting(Map<ResourceLocation, String> files) {
        Map<String, Map<Integer, Item>> own = GTGround.byOriginalId();
        List<Smelting> recipes = ReferenceDataLoader.read("smelting.json", new TypeToken<List<Smelting>>() {});
        for (Smelting recipe : recipes) {
            Item input = own.getOrDefault(recipe.input.item, Map.of()).get(recipe.input.meta);
            Optional<Item> output = OldItems.find(recipe.output.item, recipe.output.meta).stream().findFirst();
            if (input == null || output.isEmpty()) continue;
            GeneratedPack.addJson(files, BuiltInRegistries.ITEM.getKey(input).withPrefix("recipe/smelting/"), JsonParser.parseString("""
                    {
                        "type": "minecraft:smelting",
                        "ingredient": { "item": "%s" },
                        "result": { "id": "%s", "count": %d },
                        "experience": %s,
                        "cookingtime": 200
                    }""".formatted(BuiltInRegistries.ITEM.getKey(input), BuiltInRegistries.ITEM.getKey(output.get()),
                    recipe.output.count, recipe.experience)).getAsJsonObject());
        }
    }

    // World

    /**
     * The game sorts these modifiers by name and adds features in that order. "Original ground" comes after "ores", which only replace stone,
     * and before "trees".
     */
    private static void addToWorld(Map<ResourceLocation, String> files, GroundFeature.Dimension dimension) {
        ResourceLocation id = GregTech.id("original_ground_" + dimension.getSerializedName());
        addJson(files, id.withPrefix("worldgen/configured_feature/"), """
                { "type": "%s", "config": { "dimension": "%s" } }""".formatted(GTFeatures.GROUND.getId(), dimension.getSerializedName()));
        addJson(files, id.withPrefix("worldgen/placed_feature/"), """
                { "feature": "%s", "placement": [] }""".formatted(id));
        addJson(files, id.withPrefix("neoforge/biome_modifier/add_"), """
                {
                    "type": "neoforge:add_features",
                    "biomes": "#minecraft:is_%s",
                    "features": "%s",
                    "step": "top_layer_modification"
                }""".formatted(dimension.getSerializedName(), id));
    }

    private static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
