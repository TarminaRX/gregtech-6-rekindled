package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.block.explosive.DynamiteBlock;
import gregtech.block.RockShape;
import gregtech.registry.GTBottles;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTExplosives;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSmallTanks;
import gregtech.registry.GTWoodenBuckets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.Map;

/** Creates the tags of bottles and wooden buckets, and the drops and tags of small containers, nozzles and dynamite. */
final class DrinkData {
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{"function": "minecraft:copy_components", "source": "block_entity", "include": ["%s", "%s"]}]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";
    /** Slime in three colours and tar. The bottle of glue itself is in the tag already. */
    private static final List<Integer> STICKY_BOTTLES = List.of(2200, 2201, 2202, 32_762);
    private static final int BUCKET_OF_GLUE = 15;
    /** In the order of the original's dyes: water, chemical and flower dye for each. */
    private static final List<DyeColor> COLORS = List.of(DyeColor.BLACK, DyeColor.RED, DyeColor.GREEN, DyeColor.BROWN, DyeColor.BLUE, DyeColor.PURPLE,
            DyeColor.CYAN, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.PINK, DyeColor.LIME, DyeColor.YELLOW, DyeColor.LIGHT_BLUE,
            DyeColor.MAGENTA, DyeColor.ORANGE, DyeColor.WHITE);
    private static final int FIRST_DYE = 32_100;
    /** Ink, tar, indigo and the juice of blueberries. */
    private static final Map<DyeColor, List<Integer>> OTHER_DYES = Map.of(DyeColor.BLACK, List.of(32_000, 32_762), DyeColor.BLUE, List.of(2800, 32_001));
    /** What the original lists, with those of today that are the same to it. */
    private static final List<String> SOIL_AND_ROCKS = List.of("minecraft:grass_block", "minecraft:mycelium", "minecraft:clay", "minecraft:snow_block",
            "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:podzol", "minecraft:rooted_dirt", "minecraft:gravel", "minecraft:netherrack",
            "minecraft:end_stone", "minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:cobbled_deepslate", "minecraft:terracotta",
            "minecraft:infested_stone", "minecraft:infested_cobblestone", "minecraft:infested_stone_bricks", "minecraft:infested_mossy_stone_bricks",
            "minecraft:infested_cracked_stone_bricks", "minecraft:infested_chiseled_stone_bricks", "minecraft:infested_deepslate",
            "minecraft:blackstone", "minecraft:basalt", "minecraft:calcite", "#minecraft:terracotta", "#minecraft:base_stone_overworld",
            "#c:sandstone/blocks", "#c:ores");
    private static final List<RockShape> ROUGH = List.of(RockShape.values()).stream().filter(shape -> shape.originalMeta() < 3).toList();

    private DrinkData() {}

    /** Has to run after the other tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        JsonArray glue = new JsonArray();
        STICKY_BOTTLES.forEach(bottle -> glue.add(bottle(bottle)));
        GTWoodenBuckets.byId().forEach((id, bucket) -> {
            if (id % GTWoodenBuckets.VARIANTS == BUCKET_OF_GLUE) glue.add(bucket.getId().toString());
        });
        GeneratedPack.addToTag(files, WoodData.GLUE.withPrefix("tags/item/"), glue);
        for (int color = 0; color < COLORS.size(); color++) {
            JsonArray dyes = new JsonArray();
            for (int kind = 0; kind < 3; kind++) dyes.add(bottle(FIRST_DYE + kind * COLORS.size() + color));
            OTHER_DYES.getOrDefault(COLORS.get(color), List.of()).forEach(bottle -> dyes.add(bottle(bottle)));
            GeneratedPack.addToTag(files, COLORS.get(color).getTag().location().withPrefix("tags/item/"), dyes);
        }
        addBlocks(files);
        DrinkCrafting.addTo(files);
    }

    private static String bottle(int id) {
        return GTBottles.byId().get(id).getId().toString();
    }

    private static void addBlocks(Map<ResourceLocation, String> files) {
        JsonArray minedWithAxe = new JsonArray();
        JsonArray minedWithPickaxe = new JsonArray();
        GTSmallTanks.containers().forEach(block -> {
            minedWithPickaxe.add(block.getId().toString());
            JsonObject loot = JsonParser.parseString(LOOT_TABLE.formatted(block.getId(), GTDataComponents.STORED_FLUID.getId(),
                    GTDataComponents.FILL_LIMIT.getId())).getAsJsonObject();
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), loot);
        });
        GTSmallTanks.nozzles().forEach(block -> {
            (block.get().isMinedWithAxe() ? minedWithAxe : minedWithPickaxe).add(block.getId().toString());
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(block.getId()));
        });
        GTExplosives.byId().values().forEach(block ->
                GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(block.getId())));
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_AXE.location().withPrefix("tags/block/"), minedWithAxe);
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_PICKAXE.location().withPrefix("tags/block/"), minedWithPickaxe);

        JsonArray holds = new JsonArray();
        SOIL_AND_ROCKS.forEach(holds::add);
        GTRocks.rocks().values().forEach(shapes -> ROUGH.forEach(shape -> holds.add(shapes.get(shape).getId().toString())));
        GeneratedPack.addToTag(files, DynamiteBlock.HOLDS_DYNAMITE.location().withPrefix("tags/block/"), holds);
    }
}
