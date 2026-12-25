package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.RockShape;
import gregtech.block.ToolLevels;
import gregtech.machine.crucible.FoundryBlock;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Creates the drops, recipes and mining tags of crucibles, molds and what connects them. */
final class CrucibleData {
    /** The dropped item keeps the shape of a mold. Crucibles have none, so nothing is copied for them. */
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
                    "include": ["%s"]
                  }]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    /** Stones that are not named after their material. */
    private static final Map<String, String> VANILLA_STONES = Map.of("Stone", "stone", "NetherBrick", "nether_bricks");
    private static final String CLAY = "clay_ball";
    private static final int CLAY_FOR_MOLD = 5;
    private static final int SMELTING_TICKS = 200;

    private CrucibleData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        JsonArray mineable = new JsonArray();
        GTCrucibles.all().forEach(block -> {
            mineable.add(block.getId().toString());
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), JsonParser.parseString(
                    LOOT_TABLE.formatted(block.getId(), GTDataComponents.MOLD_SHAPE.getId())).getAsJsonObject());
        });
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_PICKAXE.location().withPrefix("tags/block/"), mineable);
        addHarvestLevels(files);

        GTCrucibles.crucibles().forEach(block -> {
            String tool = isChiselled(block.get().material()) ? "y" : "w";
            addRecipe(files, block, "BhB", "B" + tool + "B", "BBB");
        });
        GTCrucibles.molds().forEach(block -> addRecipe(files, block, "h y", "B B", "BBB"));
        GTCrucibles.basins().forEach(block -> addRecipe(files, block, "BhB", "ByB", " B "));
        GTCrucibles.crossings().forEach(block -> addRecipe(files, block, "hBy", "BBB", " B "));
        GTCrucibles.faucets().forEach(block -> addRecipe(files, block, "h y", "B B", " B "));
        addClay(files);
    }

    /** Molds and faucets can be picked up by hand. The others ask for a good pickaxe. */
    private static void addHarvestLevels(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        Stream.of(GTCrucibles.crucibles(), GTCrucibles.basins(), GTCrucibles.crossings()).flatMap(List::stream).forEach(block ->
                ToolLevels.tagOf(block.get().definition().harvestLevel()).ifPresent(level ->
                        tags.computeIfAbsent(level.location(), name -> new JsonArray()).add(block.getId().toString())));
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
    }

    /** Everything is hammered into shape from the same pieces, which the letter {@code B} stands for. */
    private static void addRecipe(Map<ResourceLocation, String> files, DeferredBlock<? extends FoundryBlock> block, String... pattern) {
        ingredient(block).ifPresent(ingredient -> ShapedRecipe.add(files, block.getId(),
                new ShapedRecipe(pattern).with('B', ingredient).makes(block.getId(), 1)));
    }

    private static boolean isChiselled(Material material) {
        return material.hasTag(MaterialTags.STONE) || material.name().equals("Quartz") || material.name().equals("Carbon");
    }

    /** What it is made from, or empty for ceramics, which are fired, and for stone that does not exist without other mods. */
    private static Optional<JsonElement> ingredient(DeferredBlock<? extends FoundryBlock> block) {
        Material material = block.get().material();
        String vanillaStone = VANILLA_STONES.get(material.name());
        if (vanillaStone != null) return Optional.of(ShapedRecipe.item(ResourceLocation.withDefaultNamespace(vanillaStone)));
        if (material.name().equals("Quartz")) return Optional.of(part("gem", material.name()));
        if (material.name().equals("Carbon")) return Optional.of(part("plate", "Graphene"));
        if (material.name().equals("Ceramic")) return Optional.empty();
        if (!material.hasTag(MaterialTags.STONE)) return Optional.of(part("plate", material.name()));

        JsonArray stones = new JsonArray();
        for (RockShape shape : RockShape.values()) {
            if (!shape.isPure()) continue;
            ResourceLocation stone = GregTech.id(shape.path() + "/" + ResourceNames.toSnakeCase(material.name()));
            if (BuiltInRegistries.ITEM.containsKey(stone)) stones.add(ShapedRecipe.item(stone));
        }
        return stones.isEmpty() ? Optional.empty() : Optional.of(stones);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static void addClay(Map<ResourceLocation, String> files) {
        addClayPart(files, GTCrucibles.CLAY_CRUCIBLE, "crucible/ceramic", "CkC", "CRC", "CCC");
        addClayPart(files, GTCrucibles.CLAY_MOLD, "mold/ceramic", "C C", "CCC", "k R");
        addClayPart(files, GTCrucibles.CLAY_BASIN, "basin/ceramic", "CkC", "CRC", " C ");
        addClayPart(files, GTCrucibles.CLAY_FAUCET, "faucet/ceramic", "C C", "kCR");
        addClayPart(files, GTCrucibles.CLAY_CROSSING, "crossing/ceramic", "kCR", "CCC", " C ");
        ResourceLocation crossing = GTCrucibles.CLAY_CROSSING.getId();
        ShapedRecipe.add(files, crossing.withSuffix("_from_below"), clayRecipe(" C ", "CCC", "kCR").makes(crossing, 1));
        GTCrucibles.shapedClayMolds().forEach(shaped -> {
            addFiring(files, shaped.item().getId(), GregTech.id("mold/ceramic"), shaped.shape());
            addRecycling(files, shaped.item().getId(), CLAY_FOR_MOLD);
        });
        ClayImprints.addTo(files);
    }

    /** Clay is shaped by hand and fired in a furnace. As long as it is soft, all of it can be used again. */
    static void addClayPart(Map<ResourceLocation, String> files, DeferredItem<?> clay, String ceramic, String... pattern) {
        ShapedRecipe.add(files, clay.getId(), clayRecipe(pattern).makes(clay.getId(), 1));
        addFiring(files, clay.getId(), GregTech.id(ceramic), 0);
        addRecycling(files, clay.getId(), (int) String.join("", pattern).chars().filter(letter -> letter == 'C').count());
    }

    private static ShapedRecipe clayRecipe(String... pattern) {
        return new ShapedRecipe(pattern)
                .with('C', ShapedRecipe.tag(GroundData.CLAY_BALLS))
                .with('R', ShapedRecipe.tag(GTTools.usableAs("rolling_pin").location()));
    }

    private static void addFiring(Map<ResourceLocation, String> files, ResourceLocation clay, ResourceLocation ceramic, int shape) {
        JsonObject result = new JsonObject();
        result.addProperty("id", ceramic.toString());
        result.addProperty("count", 1);
        if (shape != 0) {
            JsonObject components = new JsonObject();
            components.addProperty(GTDataComponents.MOLD_SHAPE.getId().toString(), shape);
            result.add("components", components);
        }
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "minecraft:smelting");
        recipe.add("ingredient", ShapedRecipe.item(clay));
        recipe.add("result", result);
        recipe.addProperty("experience", 0);
        recipe.addProperty("cookingtime", SMELTING_TICKS);
        ShapedRecipe.add(files, clay.withPrefix("smelting/"), recipe);
    }

    private static void addRecycling(Map<ResourceLocation, String> files, ResourceLocation clay, int amount) {
        ShapedRecipe.add(files, clay.withPrefix("clay_ball_from_"), ShapedRecipe.shapeless(
                ResourceLocation.withDefaultNamespace(CLAY), amount, ShapedRecipe.item(clay)));
    }
}
