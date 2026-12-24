package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.crucible.CrucibleBlock;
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
 * Creates the block states and models of crucibles and molds. They share one shape for each texture.
 *
 * <p>What is inside, and the carved squares of a mold, change all the time. {@code gregtech.client} adds those.
 */
final class CrucibleAssets {
    private static final int FULL_BRIGHTNESS = 15;

    /** A box in sixteenths of a block, with the sides that can be seen. */
    private record Box(int fromX, int fromY, int fromZ, int toX, int toY, int toZ, Set<Direction> sides) {}

    private static final Set<Direction> ALONG_X = EnumSet.of(Direction.EAST, Direction.WEST, Direction.UP);
    private static final Set<Direction> ALONG_Z = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.UP);
    private static final Set<Direction> FLAT = EnumSet.of(Direction.UP, Direction.DOWN);
    private static final Set<Direction> UPRIGHT = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final Set<Direction> ALL = EnumSet.allOf(Direction.class);

    private static final List<Box> CRUCIBLE = List.of(
            new Box(0, 0, 0, 2, 16, 16, ALONG_X), new Box(14, 0, 0, 16, 16, 16, ALONG_X),
            new Box(0, 0, 0, 16, 16, 2, ALONG_Z), new Box(0, 0, 14, 16, 16, 16, ALONG_Z),
            new Box(0, 0, 0, 16, 2, 16, FLAT));

    /** A tray with a rim and a little handle on each side. */
    private static final List<Box> MOLD = List.of(
            new Box(0, 0, 0, 16, 1, 16, FLAT),
            new Box(0, 0, 0, 2, 4, 16, ALONG_X), new Box(14, 0, 0, 16, 4, 16, ALONG_X),
            new Box(0, 0, 0, 16, 4, 2, ALONG_Z), new Box(0, 0, 14, 16, 4, 16, ALONG_Z),
            new Box(6, 4, 0, 7, 6, 2, UPRIGHT), new Box(9, 4, 0, 10, 6, 2, UPRIGHT), new Box(6, 6, 0, 10, 7, 2, ALL),
            new Box(6, 4, 14, 7, 6, 16, UPRIGHT), new Box(9, 4, 14, 10, 6, 16, UPRIGHT), new Box(6, 6, 14, 10, 7, 16, ALL),
            new Box(0, 4, 6, 2, 6, 7, UPRIGHT), new Box(0, 4, 9, 2, 6, 10, UPRIGHT), new Box(0, 6, 6, 2, 7, 10, ALL),
            new Box(14, 4, 6, 16, 6, 7, UPRIGHT), new Box(14, 4, 9, 16, 6, 10, UPRIGHT), new Box(14, 6, 6, 16, 7, 10, ALL));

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
        GTCrucibles.molds().forEach(block -> {
            ResourceLocation model = addModel(files, "mold", block.get(), MOLD, false);
            JsonObject variants = new JsonObject();
            variants.add("", with("model", model));
            addBlock(files, block, variants, model);
        });
        Stream.concat(Stream.of(GTCrucibles.CLAY_CRUCIBLE, GTCrucibles.CLAY_MOLD),
                GTCrucibles.shapedClayMolds().stream().map(GTCrucibles.ClayMold::item)).forEach(item -> addClay(files, item));
    }

    private static void addBlock(Map<ResourceLocation, String> files, DeferredBlock<?> block, JsonObject variants, ResourceLocation model) {
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState);
        GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), with("parent", model));
    }

    private static void addClay(Map<ResourceLocation, String> files, DeferredItem<?> item) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        model.add("textures", with("layer0", item.getId().withPrefix("item/")));
        GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), model);
    }

    private static ResourceLocation addModel(Map<ResourceLocation, String> files, String kind, FoundryBlock block, List<Box> boxes, boolean glows) {
        String textureSet = ResourceNames.toSnakeCase(block.material().blockTextureSet());
        ResourceLocation model = GregTech.id("block/" + kind + "/" + textureSet + (glows ? "_glowing" : ""));

        JsonObject textures = with("all", GregTech.id(AnvilAssets.texturePath(block.material())));
        textures.addProperty("particle", "#all");
        JsonArray elements = new JsonArray();
        boxes.forEach(box -> elements.add(element(box, glows)));

        JsonObject content = new JsonObject();
        content.addProperty("parent", "minecraft:block/block");
        content.add("textures", textures);
        content.add("elements", elements);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
        return model;
    }

    private static JsonObject element(Box box, boolean glows) {
        JsonObject faces = new JsonObject();
        for (Direction side : box.sides) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", "#all");
            face.addProperty("tintindex", 0);
            faces.add(side.getName(), face);
        }
        JsonObject element = new JsonObject();
        element.add("from", array(box.fromX, box.fromY, box.fromZ));
        element.add("to", array(box.toX, box.toY, box.toZ));
        element.add("faces", faces);
        if (glows) {
            JsonObject light = new JsonObject();
            light.addProperty("block_light", FULL_BRIGHTNESS);
            light.addProperty("sky_light", FULL_BRIGHTNESS);
            element.add("neoforge_data", light);
        }
        return element;
    }

    private static JsonObject with(String key, ResourceLocation value) {
        JsonObject object = new JsonObject();
        object.addProperty(key, value.toString());
        return object;
    }

    private static JsonArray array(int... values) {
        JsonArray array = new JsonArray();
        for (int value : values) array.add(value);
        return array;
    }
}
