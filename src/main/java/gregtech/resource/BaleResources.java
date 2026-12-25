package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTBales;
import gregtech.registry.GTBales.Bale;
import gregtech.registry.GTBales.Loose;
import gregtech.registry.GTWoods;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.Map;

/** Creates models, names, drops, tags and crafting recipes of bales, and of the grass, crops and remains of plants in and around them. */
final class BaleResources {
    /** What the original calls {@code itemGrass}, {@code itemGrassTall} and {@code itemPlantRemains}. */
    private static final ResourceLocation ANY_GRASS = GregTech.id("grass");
    private static final ResourceLocation TALL_GRASS = GregTech.id("tall_grass");
    static final ResourceLocation PLANT_REMAINS = GregTech.id("plant_remains");
    private static final ResourceLocation MINED_WITH_SWORD = GregTech.id("mineable/sword");
    private static final int PIECES = 9;

    private BaleResources() {}

    // Pictures and names

    static void addAssetsTo(Map<ResourceLocation, String> files, JsonObject names) {
        names.addProperty("tooltip.gregtech.bale", "Bale dries or rots when placed");
        names.addProperty("tooltip.gregtech.bale.dry", "It would dry if placed here at the moment");
        names.addProperty("tooltip.gregtech.bale.rot", "It would rot if placed here at the moment");
        names.addProperty("tooltip.gregtech.feed.grass", "Is usable as Cow, Sheep and Horse Food");
        for (Loose loose : GTBales.LOOSE) {
            ResourceLocation id = loose.item().getId();
            names.addProperty(Util.makeDescriptionId("item", id), loose.englishName());
            if (!loose.tooltip().isEmpty()) names.addProperty(Util.makeDescriptionId("item", id) + ".tooltip", loose.tooltip());
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("item/")));
        }
        for (Bale bale : GTBales.BALES) {
            ResourceLocation id = bale.block().getId();
            ResourceLocation model = id.withPrefix("block/");
            names.addProperty(Util.makeDescriptionId("block", id), bale.englishName());
            addJson(files, model.withPrefix("models/"), """
                    { "parent": "minecraft:block/cube_column", "textures": { "end": "%1$s_top", "side": "%1$s_side" } }""".formatted(model));
            addJson(files, id.withPrefix("blockstates/"), """
                    { "variants": {
                        "axis=y": { "model": "%1$s" }, "axis=z": { "model": "%1$s", "x": 90 }, "axis=x": { "model": "%1$s", "x": 90, "y": 90 }
                    } }""".formatted(model));
            addJson(files, id.withPrefix("models/item/"), """
                    { "parent": "%s" }""".formatted(model));
        }
    }

    // Data

    static void addDataTo(Map<ResourceLocation, String> files) {
        tag(files, TALL_GRASS, idOf(Items.SHORT_GRASS), idOf(Items.FERN));
        tag(files, ANY_GRASS, "#" + TALL_GRASS, GTBales.GRASS.item().getId().toString());
        for (Loose remains : GTBales.REMAINS) tag(files, PLANT_REMAINS, remains.item().getId().toString());
        tag(files, PLANT_REMAINS, GTWoods.NUT_REMAINS.getId().toString());
        for (Loose crop : GTBales.CROPS) {
            ResourceLocation kind = conventional(crop.name().replace("crop/", "crops/"));
            tag(files, kind, crop.item().getId().toString());
            tag(files, conventional("crops"), "#" + kind);
            tag(files, conventional("crops/grain"), "#" + kind);
        }
        tag(files, conventional("crops/grain"), "#c:crops/wheat");

        JsonArray bales = new JsonArray();
        for (Bale bale : GTBales.BALES) {
            ResourceLocation id = bale.block().getId();
            bales.add(id.toString());
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), CasingData.dropsItself(id));
            ResourceLocation content = bale.content().item().getId();
            ShapedRecipe.add(files, id, new ShapedRecipe("XXX", "XXX", "XXX").with('X', ingredient(bale.content())).makes(id, 1));
            ShapedRecipe.add(files, content.withSuffix("_from_bale"), ShapedRecipe.shapeless(content, PIECES, ShapedRecipe.item(id)));
        }
        TagFiles.add(files, "tags/block/", BlockTags.SWORD_EFFICIENT.location(), bales);
        TagFiles.add(files, "tags/block/", MINED_WITH_SWORD, bales);
        ResourceLocation grass = GTBales.GRASS.item().getId();
        ShapedRecipe.add(files, grass, ShapedRecipe.shapeless(grass, 1, ShapedRecipe.tag(TALL_GRASS)));
        ShapedRecipe.add(files, GregTech.id("torch_from_dry_grass"), new ShapedRecipe("X", "S")
                .with('X', ShapedRecipe.item(GTBales.DRY_GRASS.item().getId())).with('S', PlantCrafting.anyWoodenStick())
                .makes(BuiltInRegistries.ITEM.getKey(Items.TORCH), 1));
    }

    private static JsonObject ingredient(Loose content) {
        if (content == GTBales.GRASS) return ShapedRecipe.tag(ANY_GRASS);
        if (GTBales.CROPS.contains(content)) return ShapedRecipe.tag(conventional(content.name().replace("crop/", "crops/")));
        return ShapedRecipe.item(content.item().getId());
    }

    private static ResourceLocation conventional(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }

    private static String idOf(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem()).toString();
    }

    private static void tag(Map<ResourceLocation, String> files, ResourceLocation tag, String... entries) {
        JsonArray list = new JsonArray();
        for (String entry : entries) list.add(entry);
        TagFiles.add(files, "tags/item/", tag, list);
    }

    private static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
