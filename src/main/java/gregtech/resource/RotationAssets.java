package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.rotation.AxleSize;
import gregtech.machine.rotation.ConverterBlock;
import gregtech.machine.rotation.RotationConverterBlock;
import gregtech.machine.rotation.RotationTransformerBlock;
import gregtech.machine.rotation.SteamTurbineBlock;
import gregtech.machine.rotation.TurbineMotion;
import gregtech.registry.GTBottles;
import gregtech.registry.GTRotation;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Creates the models and English names of turbines, axles, gearboxes and everything else that turns.
 *
 * <p>Like the original, every direction has a model of its own instead of being turned, which would turn its textures as
 * well. Axles and gearboxes draw themselves, because there are too many ways to put them together.
 */
final class RotationAssets {
    private static final String FOLDER = "block/machine/";
    private static final ModelBox WHOLE_BLOCK = new ModelBox(0, 0, 0, 16, 16, 16, ModelBox.ALL);
    private static final List<String> AXLE_TEXTURES =
            List.of("end", "end_clockwise", "end_counterclockwise", "vertical", "horizontal", "up", "down", "left", "right");
    private static final List<String> GEARBOX_TEXTURES =
            List.of("box", "box_with_axle", "gear", "gear_clockwise", "gear_counterclockwise");

    private RotationAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTRotation.all().forEach((machine, block) ->
                englishNames.addProperty(Util.makeDescriptionId("block", block.getId()), machine.displayName()));
        GeneratedPack.addEnglishNames(files, englishNames);

        addTurbines(files);
        addTransformers(files);
        addEngines(files);
        addCrank(files);
        addAxles(files);
        addGearboxes(files);
        GTBottles.byFluid().values().forEach(bottle -> GeneratedPack.addJson(files, bottle.getId().withPrefix("models/item/"),
                GeneratedPack.flatItemModel(bottle.getId().withPrefix("item/"))));
    }

    private static void addTurbines(Map<ResourceLocation, String> files) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            for (TurbineMotion motion : TurbineMotion.values()) {
                String overlay = switch (motion) {
                    case STILL -> "overlay";
                    case CLOCKWISE_SLOW -> "overlay_active_rs";
                    case CLOCKWISE_FAST -> "overlay_active_rf";
                    case COUNTERCLOCKWISE_SLOW -> "overlay_active_ls";
                    case COUNTERCLOCKWISE_FAST -> "overlay_active_lf";
                };
                Sides colored = new Sides("turbine_steam/colored/", "front", "back");
                ResourceLocation model = addModel(files, "turbine_steam/" + facing.getName() + "_" + motion.getSerializedName(),
                        "turbine_steam/colored/side", List.of(
                                WHOLE_BLOCK.element(side -> colored.textureOn(side, facing), true, false),
                                WHOLE_BLOCK.element(side -> colored.in("turbine_steam/" + overlay + "/").textureOn(side, facing), false, false)));
                variants.add(key(facing) + "," + SteamTurbineBlock.MOTION.getName() + "=" + motion.getSerializedName(), variant(model));
            }
        }
        addBlocks(files, GTRotation.steamTurbines().stream(), variants, "turbine_steam/up_still");
    }

    private static void addTransformers(Map<ResourceLocation, String> files) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            for (boolean active : new boolean[] {false, true}) {
                for (boolean counterclockwise : new boolean[] {false, true}) {
                    // Its two ends show gears that turn in opposite directions. They swap when it is turned the other way.
                    Sides sides = new Sides("transformer_rotation/" + (active ? "colored_active/" : "colored/"),
                            counterclockwise ? "front" : "back", counterclockwise ? "back" : "front");
                    ResourceLocation model = addModel(files, "transformer_rotation/" + facing.getName()
                                    + (active ? "_active" : "") + (counterclockwise ? "_counterclockwise" : ""),
                            "transformer_rotation/colored/side",
                            List.of(WHOLE_BLOCK.element(side -> sides.textureOn(side, facing), true, false)));
                    variants.add(key(facing) + "," + active(active) + ","
                            + RotationTransformerBlock.COUNTERCLOCKWISE.getName() + "=" + counterclockwise, variant(model));
                }
            }
        }
        addBlocks(files, GTRotation.transformers().stream(), variants, "transformer_rotation/up");
    }

    private static void addEngines(Map<ResourceLocation, String> files) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            // Only its sides have something above the colour.
            ModelBox fourSides = new ModelBox(0, 0, 0, 16, 16, 16, Stream.of(Direction.values())
                    .filter(side -> side.getAxis() != facing.getAxis()).collect(Collectors.toSet()));
            for (boolean active : new boolean[] {false, true}) {
                String state = active ? "_active" : "";
                Sides colored = new Sides("engine_rotation/colored" + state + "/", "front", "back");
                ResourceLocation model = addModel(files, "engine_rotation/" + facing.getName() + state,
                        "engine_rotation/colored/side", List.of(
                                WHOLE_BLOCK.element(side -> colored.textureOn(side, facing), true, false),
                                fourSides.element(side -> texture("engine_rotation/overlay" + state + "/side"), false, false)));
                variants.add(key(facing) + "," + active(active), variant(model));
            }
        }
        addBlocks(files, GTRotation.rotationEngines().stream(), variants, "engine_rotation/up");
    }

    /** A wheel, and a short piece of axle between it and the block that it hangs on. */
    private static void addCrank(Map<ResourceLocation, String> files) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            Direction front = facing.getOpposite();
            for (boolean active : new boolean[] {false, true}) {
                String picture = active ? "frontspin" : "front";
                Function<Direction, String> colored = side -> texture(side == front ? "crank/colored/" + picture
                        : !active ? "axle/end" : side == facing ? "axle/end_counterclockwise" : "axle/end_clockwise");
                Function<Direction, String> overlay = side -> texture("crank/overlay/" + picture);
                ResourceLocation model = addModel(files, "crank/" + facing.getName() + (active ? "_active" : ""), "axle/end", List.of(
                        boxOn(facing, 0, 1, 5, ModelBox.ALL).element(colored, true, false),
                        boxOn(facing, 0, 1, 5, Set.of(front)).element(overlay, false, false),
                        boxOn(facing, 1, 3, 2, ModelBox.ALL).element(colored, true, false),
                        boxOn(facing, 1, 3, 2, Set.of(front)).element(overlay, false, false)));
                variants.add(key(facing) + "," + active(active), variant(model));
            }
        }
        addBlocks(files, Stream.of(GTRotation.crank()), variants, "crank/north");
    }

    /**
     * A box in the middle of a side.
     *
     * @param start   how far it is away from that side
     * @param end     how far it reaches into the block
     * @param margin  what is left free around it
     * @param visible the sides that are drawn
     */
    private static ModelBox boxOn(Direction side, int start, int end, int margin, Set<Direction> visible) {
        int[] from = {margin, margin, margin};
        int[] to = {16 - margin, 16 - margin, 16 - margin};
        int axis = side.getAxis().ordinal();
        boolean isUpper = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        from[axis] = isUpper ? 16 - end : start;
        to[axis] = isUpper ? 16 - start : end;
        return new ModelBox(from[0], from[1], from[2], to[0], to[1], to[2], visible);
    }

    private static void addAxles(Map<ResourceLocation, String> files) {
        for (AxleSize size : AxleSize.values()) {
            JsonObject model = drawsItself("axle", "axle/", AXLE_TEXTURES, "end");
            model.addProperty("diameter", size.diameter());
            GeneratedPack.addJson(files, axleModel(size).withPrefix("models/"), model);
        }
        GTRotation.axles().forEach(axle -> addWithOneModel(files, axle, axleModel(axle.get().type().size())));
    }

    private static ResourceLocation axleModel(AxleSize size) {
        return GregTech.id(FOLDER + "axle/" + size.name().toLowerCase(Locale.ROOT));
    }

    private static void addGearboxes(Map<ResourceLocation, String> files) {
        ResourceLocation model = GregTech.id(FOLDER + "gearbox");
        GeneratedPack.addJson(files, model.withPrefix("models/"), drawsItself("gearbox", "gearbox/", GEARBOX_TEXTURES, "box"));
        GTRotation.gearboxes().forEach(gearbox -> addWithOneModel(files, gearbox, model));
    }

    private static JsonObject drawsItself(String loader, String folder, List<String> textureNames, String particle) {
        JsonObject textures = new JsonObject();
        textureNames.forEach(name -> textures.addProperty(name, texture(folder + name)));
        textures.addProperty("particle", "#" + particle);
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("loader", GregTech.id(loader).toString());
        model.addProperty("render_type", "minecraft:cutout");
        model.add("textures", textures);
        return model;
    }

    private static void addWithOneModel(Map<ResourceLocation, String> files, DeferredBlock<?> block, ResourceLocation model) {
        JsonObject variants = new JsonObject();
        variants.add("", variant(model));
        CrucibleAssets.addBlock(files, block, variants, model);
    }

    private static void addBlocks(Map<ResourceLocation, String> files, Stream<? extends DeferredBlock<?>> blocks, JsonObject variants, String item) {
        blocks.forEach(block -> CrucibleAssets.addBlock(files, block, variants, GregTech.id(FOLDER + item)));
    }

    /** The pictures of a block with a front: one there, one behind and one for the other sides. */
    private record Sides(String folder, String front, String back) {
        String textureOn(Direction side, Direction facing) {
            return texture(folder + (side == facing ? front : side == facing.getOpposite() ? back : "side"));
        }

        Sides in(String otherFolder) {
            return new Sides(otherFolder, front, back);
        }
    }

    /** Elements name their textures directly. This turns those names into variables, which is what the game expects. */
    private static ResourceLocation addModel(Map<ResourceLocation, String> files, String name, String particle, List<JsonObject> elements) {
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", texture(particle));
        JsonArray all = new JsonArray();
        for (JsonObject element : elements) {
            element.getAsJsonObject("faces").asMap().values().forEach(face -> {
                String texture = face.getAsJsonObject().get("texture").getAsString();
                String variable = texture.substring(texture.indexOf(FOLDER) + FOLDER.length()).replace('/', '_');
                textures.addProperty(variable, texture);
                face.getAsJsonObject().addProperty("texture", "#" + variable);
            });
            all.add(element);
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        model.add("textures", textures);
        model.add("elements", all);
        ResourceLocation id = GregTech.id(FOLDER + name);
        GeneratedPack.addJson(files, id.withPrefix("models/"), model);
        return id;
    }

    private static String texture(String path) {
        return GregTech.id(FOLDER + path).toString();
    }

    private static String key(Direction facing) {
        return ConverterBlock.FACING.getName() + "=" + facing.getName();
    }

    private static String active(boolean active) {
        return RotationConverterBlock.ACTIVE.getName() + "=" + active;
    }

    private static JsonObject variant(ResourceLocation model) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        return variant;
    }
}
