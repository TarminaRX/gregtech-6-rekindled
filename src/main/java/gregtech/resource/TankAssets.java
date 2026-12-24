package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTTanks;
import gregtech.machine.tank.BarrelBlock;
import gregtech.machine.tank.FunnelBlock;
import gregtech.machine.tank.TapBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Stream;

/**
 * Creates the block states and models of barrels, taps, funnels and measuring pots.
 *
 * <p>Like machines they have a layer in the colour of the material and an uncoloured one above it.
 */
final class TankAssets {
    private static final EnumSet<Direction> WITHOUT_BACK = EnumSet.complementOf(EnumSet.of(Direction.SOUTH));

    private static final List<ModelBox> BARREL = List.of(new ModelBox(0, 0, 0, 16, 16, 16, ModelBox.ALL));

    /** On a tank in the north. */
    private static final List<ModelBox> TAP = List.of(
            new ModelBox(6, 6, 2, 10, 7, 4, ModelBox.ALL),
            new ModelBox(7, 4, 0, 9, 6, 4, WITHOUT_BACK),
            new ModelBox(7, 3, 4, 9, 6, 6, ModelBox.ALL));
    private static final List<ModelBox> HANGING_FUNNEL = List.of(
            new ModelBox(5, 9, 0, 11, 10, 6, ModelBox.ALL),
            new ModelBox(6, 8, 0, 10, 9, 4, ModelBox.ALL),
            new ModelBox(7, 7, 0, 9, 8, 2, ModelBox.ALL));
    private static final List<ModelBox> STANDING_FUNNEL = List.of(
            new ModelBox(5, 2, 5, 11, 3, 11, ModelBox.ALL),
            new ModelBox(6, 1, 6, 10, 2, 10, ModelBox.ALL),
            new ModelBox(7, 0, 7, 9, 1, 9, ModelBox.ALL));

    /** The four walls, each named after the side it is on, and the floor. */
    private static final Map<Direction, ModelBox> MEASURING_POT = Map.of(
            Direction.WEST, new ModelBox(4, 1, 5, 5, 8, 11, ModelBox.ALL),
            Direction.NORTH, new ModelBox(5, 1, 4, 11, 8, 5, ModelBox.ALL),
            Direction.EAST, new ModelBox(11, 1, 5, 12, 8, 11, ModelBox.ALL),
            Direction.SOUTH, new ModelBox(5, 1, 11, 11, 8, 12, ModelBox.ALL),
            Direction.DOWN, new ModelBox(5, 0, 5, 11, 1, 11, ModelBox.ALL));

    private TankAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (BarrelBlock.Kind kind : BarrelBlock.Kind.values()) {
            addModel(files, kind.texture(), kind.texture(), BARREL);
        }
        GTTanks.barrels().forEach(block -> addSimple(files, block, model(block.get().kind().texture())));

        ResourceLocation tap = addModel(files, "tap", "tap", TAP);
        GTTanks.taps().forEach(block -> CrucibleAssets.addBlock(
                files, block, CrucibleAssets.turnedVariants(TapBlock.FACING.getName(), tap), tap));

        ResourceLocation hanging = addModel(files, "hanging_funnel", "funnel", HANGING_FUNNEL);
        ResourceLocation standing = addModel(files, "standing_funnel", "funnel", STANDING_FUNNEL);
        GTTanks.funnels().forEach(block -> {
            JsonObject variants = CrucibleAssets.turnedVariants(FunnelBlock.FACING.getName(), hanging);
            variants.add(FunnelBlock.FACING.getName() + "=down", variant(standing));
            CrucibleAssets.addBlock(files, block, variants, standing);
        });

        addMeasuringPots(files);
        Stream.concat(GTTanks.clayPartsById().values().stream(), Stream.of(GTTanks.MERCURY_BOTTLE)).forEach(item -> addPicture(files, item));
    }

    private static void addPicture(Map<ResourceLocation, String> files, DeferredItem<?> item) {
        GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
    }

    /** The inner side of each wall has a picture of its own. */
    private static void addMeasuringPots(Map<ResourceLocation, String> files) {
        List<JsonObject> elements = new ArrayList<>();
        for (boolean isOverlay : new boolean[] {false, true}) {
            MEASURING_POT.forEach((wall, box) -> elements.add(box.element(side -> textureVariable(
                    side.getAxis().isVertical() ? side == Direction.UP ? "top" : "bottom" : side == wall.getOpposite() ? "insides" : "sides",
                    isOverlay), !isOverlay, false)));
        }
        ResourceLocation model = addModel(files, "measuring_pot", "measuring_pot", List.of("bottom", "top", "sides", "insides"), elements);
        GTTanks.measuringPots().forEach(block -> addSimple(files, block, model));
    }

    private static void addSimple(Map<ResourceLocation, String> files, DeferredBlock<?> block, ResourceLocation model) {
        JsonObject variants = new JsonObject();
        variants.add("", variant(model));
        CrucibleAssets.addBlock(files, block, variants, model);
    }

    private static ResourceLocation model(String name) {
        return GregTech.id("block/tank/" + name);
    }

    private static ResourceLocation addModel(Map<ResourceLocation, String> files, String name, String textures, List<ModelBox> boxes) {
        BiFunction<Direction, Boolean, String> texture = (side, isOverlay) ->
                textureVariable(side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : "side", isOverlay);
        List<JsonObject> elements = new ArrayList<>();
        boxes.forEach(box -> elements.add(box.element(side -> texture.apply(side, false), true, false)));
        boxes.forEach(box -> elements.add(box.element(side -> texture.apply(side, true), false, false)));
        return addModel(files, name, textures, List.of("bottom", "top", "side"), elements);
    }

    private static String textureVariable(String picture, boolean isOverlay) {
        return (isOverlay ? "#overlay_" : "#colored_") + picture;
    }

    private static ResourceLocation addModel(Map<ResourceLocation, String> files, String name, String textureFolder,
                                             List<String> pictures, List<JsonObject> elements) {
        JsonObject textures = new JsonObject();
        for (String layer : List.of("colored", "overlay")) {
            for (String picture : pictures) {
                textures.addProperty(layer + "_" + picture,
                        GregTech.id("block/machine/" + textureFolder + "/" + layer + "/" + picture).toString());
            }
        }
        textures.addProperty("particle", "#colored_" + pictures.getLast());
        JsonArray allElements = new JsonArray();
        elements.forEach(allElements::add);

        JsonObject content = new JsonObject();
        content.addProperty("parent", "minecraft:block/block");
        content.addProperty("render_type", "minecraft:cutout");
        content.add("textures", textures);
        content.add("elements", allElements);
        ResourceLocation model = model(name);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
        return model;
    }

    private static JsonObject variant(ResourceLocation model) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        return variant;
    }
}
