package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.crucible.CrucibleBlock;
import gregtech.machine.crucible.FaucetBlock;
import gregtech.machine.crucible.FoundryBlock;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCrucibles;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Creates the block states and models of crucibles, molds and what connects them. They share one shape for each texture.
 *
 * <p>What is inside, and the carved squares of a mold, change all the time. {@code gregtech.client} adds those.
 */
final class CrucibleAssets {
    private static final int DEGREES_FROM_SOUTH_TO_NORTH = 180;

    private static final Set<Direction> ALONG_X = EnumSet.of(Direction.EAST, Direction.WEST, Direction.UP);
    private static final Set<Direction> ALONG_Z = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.UP);
    private static final Set<Direction> FLAT = EnumSet.of(Direction.UP, Direction.DOWN);
    private static final Set<Direction> UPRIGHT = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);

    private static final List<ModelBox> CRUCIBLE = List.of(
            new ModelBox(0, 0, 0, 2, 16, 16, ALONG_X), new ModelBox(14, 0, 0, 16, 16, 16, ALONG_X),
            new ModelBox(0, 0, 0, 16, 16, 2, ALONG_Z), new ModelBox(0, 0, 14, 16, 16, 16, ALONG_Z),
            new ModelBox(0, 0, 0, 16, 2, 16, FLAT));

    /** A tray with a rim and a little handle on each side. */
    private static final List<ModelBox> MOLD = List.of(
            new ModelBox(0, 0, 0, 16, 1, 16, FLAT),
            new ModelBox(0, 0, 0, 2, 4, 16, ALONG_X), new ModelBox(14, 0, 0, 16, 4, 16, ALONG_X),
            new ModelBox(0, 0, 0, 16, 4, 2, ALONG_Z), new ModelBox(0, 0, 14, 16, 4, 16, ALONG_Z),
            new ModelBox(6, 4, 0, 7, 6, 2, UPRIGHT), new ModelBox(9, 4, 0, 10, 6, 2, UPRIGHT), new ModelBox(6, 6, 0, 10, 7, 2, ModelBox.ALL),
            new ModelBox(6, 4, 14, 7, 6, 16, UPRIGHT), new ModelBox(9, 4, 14, 10, 6, 16, UPRIGHT), new ModelBox(6, 6, 14, 10, 7, 16, ModelBox.ALL),
            new ModelBox(0, 4, 6, 2, 6, 7, UPRIGHT), new ModelBox(0, 4, 9, 2, 6, 10, UPRIGHT), new ModelBox(0, 6, 6, 2, 7, 10, ModelBox.ALL),
            new ModelBox(14, 4, 6, 16, 6, 7, UPRIGHT), new ModelBox(14, 4, 9, 16, 6, 10, UPRIGHT), new ModelBox(14, 6, 6, 16, 7, 10, ModelBox.ALL));

    private static final List<ModelBox> BASIN = List.of(
            new ModelBox(0, 0, 0, 1, 16, 16, ALONG_X), new ModelBox(15, 0, 0, 16, 16, 16, ALONG_X),
            new ModelBox(0, 0, 0, 16, 16, 1, ALONG_Z), new ModelBox(0, 0, 15, 16, 16, 16, ALONG_Z),
            new ModelBox(0, 0, 0, 16, 1, 16, FLAT));

    /** The end of a channel, on a crucible in the north. */
    private static final List<ModelBox> FAUCET = List.of(
            new ModelBox(6, 1, 0, 10, 2, 4, ModelBox.ALL),
            new ModelBox(5, 2, 0, 6, 6, 4, ModelBox.ALL), new ModelBox(10, 2, 0, 11, 6, 4, ModelBox.ALL));

    /** Two channels that meet in the middle. */
    private static final List<ModelBox> CROSSING = List.of(
            new ModelBox(6, 1, 0, 10, 2, 16, ModelBox.ALL),
            new ModelBox(0, 1, 6, 6, 2, 10, ModelBox.ALL), new ModelBox(10, 1, 6, 16, 2, 10, ModelBox.ALL),
            new ModelBox(5, 2, 0, 6, 6, 5, ModelBox.ALL), new ModelBox(5, 2, 11, 6, 6, 16, ModelBox.ALL),
            new ModelBox(0, 2, 5, 6, 6, 6, ModelBox.ALL), new ModelBox(10, 2, 5, 16, 6, 6, ModelBox.ALL),
            new ModelBox(10, 2, 0, 11, 6, 5, ModelBox.ALL), new ModelBox(10, 2, 11, 11, 6, 16, ModelBox.ALL),
            new ModelBox(0, 2, 10, 6, 6, 11, ModelBox.ALL), new ModelBox(10, 2, 10, 16, 6, 11, ModelBox.ALL));

    private CrucibleAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTCrucibles.crucibles().forEach(block -> {
            boolean alwaysGlows = block.get().material().hasTag(MaterialTags.GLOWING);
            ResourceLocation normal = addModel(files, "crucible", block.get(), CRUCIBLE, alwaysGlows);
            ResourceLocation hot = addModel(files, "crucible", block.get(), CRUCIBLE, true);
            JsonObject variants = new JsonObject();
            variants.add(CrucibleBlock.OVERHEATING.getName() + "=false", with("model", normal));
            variants.add(CrucibleBlock.OVERHEATING.getName() + "=true", with("model", hot));
            addBlock(files, block, variants, normal);
        });
        GTCrucibles.molds().forEach(block -> addSimple(files, block, addModel(files, "mold", block.get(), MOLD, false)));
        GTCrucibles.basins().forEach(block -> addSimple(files, block, addModel(files, "basin", block.get(), BASIN, false)));
        GTCrucibles.crossings().forEach(block -> addSimple(files, block,
                addModel(files, "crossing", block.get(), CROSSING, block.get().material().hasTag(MaterialTags.GLOWING))));
        GTCrucibles.faucets().forEach(block -> addFaucet(files, block,
                addModel(files, "faucet", block.get(), FAUCET, block.get().material().hasTag(MaterialTags.GLOWING))));
        Stream.concat(GTCrucibles.plainClay().stream(),
                GTCrucibles.shapedClayMolds().stream().map(GTCrucibles.ClayMold::item)).forEach(item -> addClay(files, item));
    }

    private static void addSimple(Map<ResourceLocation, String> files, DeferredBlock<?> block, ResourceLocation model) {
        JsonObject variants = new JsonObject();
        variants.add("", with("model", model));
        addBlock(files, block, variants, model);
    }

    private static void addFaucet(Map<ResourceLocation, String> files, DeferredBlock<FaucetBlock> block, ResourceLocation model) {
        addBlock(files, block, turnedVariants(FaucetBlock.FACING.getName(), model), model);
    }

    /** A model that faces north, turned to every side. Locking the texture makes it fit the blocks around it. */
    static JsonObject turnedVariants(String property, ResourceLocation model) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            JsonObject variant = with("model", model);
            variant.addProperty("y", ((int) facing.toYRot() + DEGREES_FROM_SOUTH_TO_NORTH) % 360);
            variant.addProperty("uvlock", true);
            variants.add(property + "=" + facing.getName(), variant);
        }
        return variants;
    }

    static void addBlock(Map<ResourceLocation, String> files, DeferredBlock<?> block, JsonObject variants, ResourceLocation model) {
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState);
        GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), with("parent", model));
    }

    private static void addClay(Map<ResourceLocation, String> files, DeferredItem<?> item) {
        GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
    }

    private static ResourceLocation addModel(Map<ResourceLocation, String> files, String kind, FoundryBlock block, List<ModelBox> boxes, boolean glows) {
        String textureSet = ResourceNames.toSnakeCase(block.material().blockTextureSet());
        ResourceLocation model = GregTech.id("block/" + kind + "/" + textureSet + (glows ? "_glowing" : ""));

        JsonObject textures = with("all", GregTech.id(AnvilAssets.texturePath(block.material())));
        textures.addProperty("particle", "#all");
        JsonArray elements = new JsonArray();
        boxes.forEach(box -> elements.add(box.element(side -> "#all", true, glows)));

        JsonObject content = new JsonObject();
        content.addProperty("parent", "minecraft:block/block");
        content.add("textures", textures);
        content.add("elements", elements);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
        return model;
    }

    private static JsonObject with(String key, ResourceLocation value) {
        JsonObject object = new JsonObject();
        object.addProperty(key, value.toString());
        return object;
    }
}
