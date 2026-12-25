package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.explosive.DynamiteBlock;
import gregtech.machine.tank.small.NozzleBlock;
import gregtech.registry.GTExplosives;
import gregtech.registry.GTSmallTanks;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Creates the block states, models and names of cups, jugs, thermos cans, gas cylinders, nozzles and dynamite.
 *
 * <p>All of them have a layer in the colour of their material and an uncoloured one above it.
 */
final class SmallTankAssets {
    /** The wall in the west, in the north, in the east and in the south, and then the rest. */
    private static final List<ModelBox> CUP = List.of(box(5, 1, 6, 6, 5, 10), box(6, 1, 5, 10, 5, 6), box(10, 1, 6, 11, 5, 10), box(6, 1, 10, 10, 5, 11),
            box(6, 0, 6, 10, 1, 10));
    private static final List<ModelBox> JUG = List.of(box(5, 10, 6, 6, 14, 10), box(6, 10, 5, 10, 14, 6), box(10, 10, 6, 11, 14, 10), box(6, 10, 10, 10, 14, 11),
            box(3, 0, 3, 13, 10, 13));
    private static final List<Direction> WALLS = List.of(Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH);
    private static final List<ModelBox> THERMOS = List.of(box(4, 0, 4, 12, 16, 12));
    private static final List<ModelBox> CYLINDER = List.of(box(4, 0, 5, 12, 8, 11), box(5, 0, 4, 11, 8, 12), box(5, 8, 5, 11, 9, 11),
            box(7, 9, 7, 9, 16, 9), box(6, 10, 6, 10, 14, 10));
    /** The gauge is made of the last two boxes. */
    private static final int BOXES_BELOW_GAUGE = 3;
    /** On a tank in the north. */
    private static final List<ModelBox> NOZZLE = List.of(box(6, 3, 1, 10, 7, 2), box(7, 4, 0, 9, 6, 6));
    private static final List<ModelBox> CAP_NOZZLE = List.of(box(6, 3, 1, 10, 7, 6), box(7, 4, 0, 9, 6, 2));
    /** Pointing north. */
    private static final List<ModelBox> STICK = List.of(box(5, 5, 0, 11, 11, 16));
    private static final List<ModelBox> SUNK_STICK = List.of(box(5, 5, 14, 11, 11, 16));

    private SmallTankAssets() {}

    private static ModelBox box(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        return new ModelBox(fromX, fromY, fromZ, toX, toY, toZ, ModelBox.ALL);
    }

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        List<String> open = List.of("bottom", "insides", "top", "sides");
        ResourceLocation cup = addModel(files, "cup", "cup", "", CUP, open, SmallTankAssets::openTexture);
        ResourceLocation jug = addModel(files, "jug", "jug", "", JUG, open, SmallTankAssets::openTexture);
        ResourceLocation thermos = addModel(files, "thermos", "thermos", "", THERMOS, List.of("bottom", "top", "side"), (box, side) -> texture(side, "side"));
        ResourceLocation cylinder = addModel(files, "gas_cylinder", "gas_cylinder", "", CYLINDER, List.of("bottom", "top", "barometer", "sides"),
                (box, side) -> box >= BOXES_BELOW_GAUGE ? "barometer" : texture(side, "sides"));
        GTSmallTanks.containers().forEach(block -> {
            ResourceLocation model = switch (block.get().kind()) {
                case CUP -> cup;
                case JUG -> jug;
                case THERMOS -> thermos;
                case GAS_CYLINDER -> cylinder;
            };
            JsonObject variants = new JsonObject();
            variants.add("", variant(model, 0, 0));
            CrucibleAssets.addBlock(files, block, variants, model);
            names.addProperty(block.get().getDescriptionId(), block.get().definition().displayName());
        });
        List<String> sides = List.of("bottom", "top", "side");
        ResourceLocation nozzle = addModel(files, "nozzle", "nozzle", "", NOZZLE, sides, (box, side) -> texture(side, "side"));
        ResourceLocation capNozzle = addModel(files, "cap_nozzle", "cap_nozzle", "", CAP_NOZZLE, sides, (box, side) -> texture(side, "side"));
        GTSmallTanks.nozzles().forEach(block -> {
            ResourceLocation model = block.get().isCap() ? capNozzle : nozzle;
            CrucibleAssets.addBlock(files, block, CrucibleAssets.turnedVariants(NozzleBlock.FACING.getName(), model), model);
            names.addProperty(block.get().getDescriptionId(), block.get().definition().displayName());
        });
        GTSmallTanks.clayPartsById().values().forEach(clay ->
                GeneratedPack.addJson(files, clay.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(clay.getId().withPrefix("item/"))));
        names.addProperty(GTSmallTanks.CLAY_CUP.get().getDescriptionId(), "Modeled Porcelain Cup");
        names.addProperty(GTSmallTanks.CLAY_JUG.get().getDescriptionId(), "Clay Jug");
        addDynamite(files, names);
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addDynamite(Map<ResourceLocation, String> files, JsonObject names) {
        JsonObject variants = new JsonObject();
        ResourceLocation whole = null;
        for (boolean isLit : new boolean[] {true, false}) {
            for (boolean isSunk : new boolean[] {true, false}) {
                String name = "dynamite" + (isSunk ? "_sunk" : "") + (isLit ? "_lit" : "");
                whole = addModel(files, name, "dynamite", isLit ? "_active" : "", isSunk ? SUNK_STICK : STICK, List.of("front", "back", "side"),
                        (box, side) -> side == Direction.NORTH ? "front" : side == Direction.SOUTH ? "back" : "side");
                for (Direction facing : Direction.values()) {
                    int tilt = facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0;
                    int turn = facing.getAxis().isHorizontal() ? ((int) facing.toYRot() + 180) % 360 : 0;
                    variants.add("%s=%s,%s=%s,%s=%s".formatted(DynamiteBlock.FACING.getName(), facing.getName(),
                            DynamiteBlock.LIT.getName(), isLit, DynamiteBlock.SUNK.getName(), isSunk), variant(whole, tilt, turn));
                }
            }
        }
        for (DeferredBlock<DynamiteBlock> stick : GTExplosives.byId().values()) {
            CrucibleAssets.addBlock(files, stick, variants, whole);
            names.addProperty(stick.get().getDescriptionId(), stick.get().definition().displayName());
        }
        names.addProperty("tooltip.gregtech.dynamite.power", "Blast Power: %s");
        names.addProperty("tooltip.gregtech.dynamite.range", "Blast Range: 3x3x3");
        names.addProperty("tooltip.gregtech.dynamite.fortune", "Blast Fortune Level: %s");
        names.addProperty("tooltip.gregtech.dynamite.ignite", "Requires ignition by Flint and Tinder or similar!");
        names.addProperty("tooltip.gregtech.dynamite.explosive", "Explosive!");
    }

    private static String texture(Direction side, String horizontal) {
        return side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : horizontal;
    }

    /** The inner side of each wall has a picture of its own. */
    private static String openTexture(int box, Direction side) {
        return box < WALLS.size() && side == WALLS.get(box).getOpposite() ? "insides" : texture(side, "sides");
    }

    /**
     * @param folder  below {@code textures/block/machine}
     * @param variant what is added to the names of its two folders
     */
    private static ResourceLocation addModel(Map<ResourceLocation, String> files, String name, String folder, String variant, List<ModelBox> boxes,
                                             List<String> pictures, BiFunction<Integer, Direction, String> pictureOf) {
        JsonObject textures = new JsonObject();
        JsonArray elements = new JsonArray();
        for (String layer : List.of("colored", "overlay")) {
            for (String picture : pictures) {
                textures.addProperty(layer + "_" + picture, GregTech.id("block/machine/" + folder + "/" + layer + variant + "/" + picture).toString());
            }
            for (int number = 0; number < boxes.size(); number++) {
                int box = number;
                elements.add(boxes.get(number).element(side -> "#" + layer + "_" + pictureOf.apply(box, side), layer.equals("colored"), false));
            }
        }
        textures.addProperty("particle", "#colored_" + pictures.getLast());
        JsonObject content = new JsonObject();
        content.addProperty("parent", "minecraft:block/block");
        content.addProperty("render_type", "minecraft:cutout");
        content.add("textures", textures);
        content.add("elements", elements);
        ResourceLocation model = GregTech.id("block/tank/small/" + name);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
        return model;
    }

    private static JsonObject variant(ResourceLocation model, int tilt, int turn) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        if (tilt != 0) variant.addProperty("x", tilt);
        if (turn != 0) variant.addProperty("y", turn);
        return variant;
    }
}
