package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.plant.BerryBushBlock;
import gregtech.block.plant.BushPart;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTBushes;
import gregtech.registry.GTGround;
import gregtech.registry.GTPlants;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Creates models, names, drops, tags and recipes of berry bushes and the plant pot. */
final class BushResources {
    private static final ResourceLocation MINED_WITH_SENSE = GregTech.id("mineable/sense");
    /** What the original calls {@code dustAnyStone}. */
    private static final ResourceLocation STONE_DUSTS = GregTech.id("stone_dusts");
    private static final Set<String> NO_ORDINARY_STONES = Set.of("Bedrock", "ConstructionFoam", "Flint", "Obsidian", "PetrifiedWood");
    private static final int CERAMIC_BASIN = 1755;
    private static final List<String> CLAYS = List.of("Clay", "ClayBrown", "ClayRed", "Bentonite", "Palygorskite", "Kaolinite");
    private static final int LEAVES_TINT = 0;
    private static final int BERRIES_TINT = 1;
    private static final ModelBox RIM = new ModelBox(0, 10, 0, 16, 16, 16, ModelBox.ALL);
    private static final ModelBox RIM_TOP = new ModelBox(0, 10, 0, 16, 16, 16, Set.of(Direction.UP));
    private static final ModelBox BOWL = new ModelBox(1, 0, 1, 15, 10, 15,
            EnumSet.complementOf(EnumSet.of(Direction.UP)));

    private BushResources() {}

    // Pictures and names

    static void addAssetsTo(Map<ResourceLocation, String> files, JsonObject names) {
        ResourceLocation bush = GTBushes.BUSH.getId();
        names.addProperty(Util.makeDescriptionId("block", bush), "Berry Bush");
        names.addProperty("tooltip.gregtech.bush.empty", "Rightclick with a Berry to set Output");
        names.addProperty("message.gregtech.bush.grows", "Grows %s");
        names.addProperty("tooltip.gregtech.plant_pot", "Can grow any Plants ontop of it!");
        JsonObject variants = new JsonObject();
        for (BushPart part : BushPart.values()) {
            for (int stage : BerryBushBlock.STAGE.getPossibleValues()) {
                // Unripe berries look like ripe ones in another colour.
                String look = stage == 0 ? "bush" : stage == 1 ? "berries_immature" : "berries";
                ResourceLocation model = bush.withPath("block/bush/" + part.getSerializedName() + "_" + look);
                if (stage < 3) GeneratedPack.addJson(files, model.withPrefix("models/"), bushModel(part, stage == 0 ? null : look));
                JsonObject variant = new JsonObject();
                variant.addProperty("model", model.toString());
                variants.add("part=" + part.getSerializedName() + ",stage=" + stage, variant);
            }
        }
        JsonObject states = new JsonObject();
        states.add("variants", variants);
        GeneratedPack.addJson(files, bush.withPrefix("blockstates/"), states);
        addJson(files, bush.withPrefix("models/item/"), """
                { "parent": "gregtech:block/bush/middle_berries" }""");
        addPot(files, names);
    }

    private static JsonObject bushModel(BushPart part, String berries) {
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", "gregtech:block/bush/bush");
        textures.addProperty("bush", "gregtech:block/bush/bush");
        JsonArray elements = new JsonArray();
        ModelBox box = boxOf(part);
        elements.add(tinted(box.element(side -> "#bush", true, false), LEAVES_TINT));
        if (berries != null) {
            textures.addProperty("berries", "gregtech:block/bush/" + berries);
            elements.add(tinted(box.element(side -> "#berries", true, false), BERRIES_TINT));
        }
        return model(textures, elements);
    }

    private static ModelBox boxOf(BushPart part) {
        return switch (part) {
            case MIDDLE -> RotationAssets.WHOLE_BLOCK;
            case DOWN -> new ModelBox(2, 0, 2, 14, 4, 14, ModelBox.ALL);
            case UP -> new ModelBox(2, 12, 2, 14, 16, 14, ModelBox.ALL);
            case NORTH -> new ModelBox(2, 2, 0, 14, 14, 4, ModelBox.ALL);
            case SOUTH -> new ModelBox(2, 2, 12, 14, 14, 16, ModelBox.ALL);
            case WEST -> new ModelBox(0, 2, 2, 4, 14, 14, ModelBox.ALL);
            case EAST -> new ModelBox(12, 2, 2, 16, 14, 14, ModelBox.ALL);
        };
    }

    private static JsonObject tinted(JsonObject element, int tint) {
        element.getAsJsonObject("faces").entrySet().forEach(face -> face.getValue().getAsJsonObject().addProperty("tintindex", tint));
        return element;
    }

    private static JsonObject model(JsonObject textures, JsonArray elements) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** Only the earth inside is not in the colour of ceramic. */
    private static void addPot(Map<ResourceLocation, String> files, JsonObject names) {
        ResourceLocation pot = GTBushes.PLANT_POT.getId();
        names.addProperty(Util.makeDescriptionId("block", pot), "Universal Plant Pot");
        JsonObject textures = new JsonObject();
        for (String side : List.of("top", "bottom", "side", "earth")) textures.addProperty(side, "gregtech:block/plant_pot/" + side);
        textures.addProperty("particle", "gregtech:block/plant_pot/side");
        JsonArray elements = new JsonArray();
        for (ModelBox box : List.of(RIM, BOWL)) {
            elements.add(box.element(side -> side == Direction.UP ? "#top" : side == Direction.DOWN ? "#bottom" : "#side", true, false));
        }
        elements.add(RIM_TOP.element(side -> "#earth", false, false));
        GeneratedPack.addJson(files, pot.withPrefix("models/block/"), model(textures, elements));
        addJson(files, pot.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "gregtech:block/plant_pot" } } }""");
        addJson(files, pot.withPrefix("models/item/"), """
                { "parent": "gregtech:block/plant_pot" }""");
    }

    // Data

    static void addDataTo(Map<ResourceLocation, String> files) {
        ResourceLocation bush = GTBushes.BUSH.getId();
        ResourceLocation pot = GTBushes.PLANT_POT.getId();
        addJson(files, bush.withPrefix("loot_table/blocks/"), """
                {
                    "type": "minecraft:block",
                    "pools": [{
                        "rolls": 1,
                        "conditions": [{ "condition": "minecraft:survives_explosion" }],
                        "entries": [{ "type": "minecraft:item", "name": "gregtech:bush", "functions": [
                            { "function": "minecraft:copy_components", "source": "block_entity", "include": ["gregtech:berry"] }
                        ] }]
                    }]
                }""");
        GeneratedPack.addJson(files, pot.withPrefix("loot_table/blocks/"), CasingData.dropsItself(pot));

        JsonArray greens = ids(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.ROOTED_DIRT, Blocks.FARMLAND);
        GTGround.GRASSES.values().forEach(grass -> greens.add(grass.block().getId().toString()));
        TagFiles.add(files, "tags/block/", GTBushes.PLANTABLE_GREENS.location(), greens);
        TagFiles.add(files, "tags/block/", BlockTags.MINEABLE_WITH_AXE.location(), ids(GTBushes.BUSH.get()));
        TagFiles.add(files, "tags/block/", BlockTags.MINEABLE_WITH_PICKAXE.location(), ids(GTBushes.PLANT_POT.get()));
        // A sense cuts plants and leaves, crops of vanilla included.
        JsonArray cut = ids(GTBushes.BUSH.get());
        cut.add("#" + BlockTags.CROPS.location());
        GTPlants.flowers().values().forEach(flower -> cut.add(flower.getId().toString()));
        TagFiles.add(files, "tags/block/", MINED_WITH_SENSE, cut);
        addPotRecipe(files, pot);
    }

    private static void addPotRecipe(Map<ResourceLocation, String> files, ResourceLocation pot) {
        JsonArray stones = new JsonArray();
        for (Material material : MaterialCatalog.get().materials()) {
            if (!material.hasTag(MaterialTags.STONE) || NO_ORDINARY_STONES.contains(material.name())) continue;
            MaterialItemLookup.find(MaterialCatalog.get().form("dust"), material).ifPresent(item -> stones.add(BuiltInRegistries.ITEM.getKey(item).toString()));
        }
        TagFiles.add(files, "tags/item/", STONE_DUSTS, stones);
        ShapedRecipe.add(files, pot, new ShapedRecipe("SEN", "GUC", "MBD")
                .with('S', dust("Sand")).with('E', dust("Endstone")).with('N', dust("Soulsand"))
                .with('G', ShapedRecipe.tag(STONE_DUSTS))
                .with('U', old(OldItems.MACHINES, CERAMIC_BASIN))
                .with('C', anyClay())
                .with('M', items(Items.BROWN_MUSHROOM, Items.RED_MUSHROOM))
                .with('B', old("minecraft:dye", 15))
                .with('D', old("gregtech:gt.multiitem.food", 12300))
                .makes(pot, 1));
    }

    private static JsonElement dust(String name) {
        Material material = MaterialCatalog.get().material(name);
        return ShapedRecipe.materialItem(MaterialCatalog.get().form("dust"), material).orElseThrow();
    }

    private static JsonArray anyClay() {
        JsonArray dusts = new JsonArray();
        CLAYS.forEach(clay -> dusts.add(dust(clay)));
        return dusts;
    }

    private static JsonObject old(String name, int meta) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(OldItems.find(name, meta).iterator().next()));
    }

    private static JsonArray items(Item... items) {
        JsonArray list = new JsonArray();
        for (Item item : items) list.add(ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item)));
        return list;
    }

    private static JsonArray ids(Block... blocks) {
        JsonArray list = new JsonArray();
        for (Block block : blocks) list.add(BuiltInRegistries.BLOCK.getKey(block).toString());
        return list;
    }

    private static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
