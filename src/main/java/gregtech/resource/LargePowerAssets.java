package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.multiblock.power.LargeBoilerBlock;
import gregtech.machine.multiblock.power.LargeConverterBlock;
import gregtech.machine.multiblock.power.LargeTurbineBlock;
import gregtech.machine.steam.BoilerProcess;
import gregtech.registry.LargePowerMachines;
import gregtech.resource.SteamMachineAssets.Face;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What large machines that make power show on top of the models of {@link MultiblockAssets}: the gauge of a boiler, and the
 * rotor of a turbine, which is three blocks wide.
 */
final class LargePowerAssets {
    static final Map<String, String> TEXTS = Map.ofEntries(
            text("boiler.converts", "Converts 1 L Water into %s L Steam using %s HU"),
            text("boiler.input", "Energy IN: %s HU/t (Heat Transmitters)"),
            text("boiler.heat_capacity", "Capacity: %s HU"),
            text("boiler.output", "Energy OUT: %s Steam/t (Pipe Holes)"),
            text("boiler.steam_capacity", "Capacity: %s Steam"),
            text("boiler.water", "Requires any Water. Use distilled Water for best efficiency!"),
            text("boiler.pressure", "Explodes when Steam Pressure is too high!"),
            text("boiler.heat", "Melts down when stored Heat is too much!"),
            text("boiler.chisel", "Use Chisel to decalcify"),
            text("output", "Energy OUT: %s %s/t (%s to %s)"),
            text("output.exact", "Energy OUT: %s %s/t"),
            text("exhaust", "Emits used Steam (Sides, 95%%)"),
            text("hot_fuels", "Hot Fuels"),
            text("funnel_and_tap", "No GUI. Use Tiny Funnels and Taps to interact!"),
            Map.entry("message.gregtech.multiblock.input", "Input: %s"),
            Map.entry("message.gregtech.multiblock.output", "Output: %s"));

    private static final String FOLDER = "block/machine/multiblock/";
    private static final int HALF_TURN = 180;
    /** As far as a model may reach beyond its block, which is one block in each direction. */
    private static final float ROTOR_START = -16;
    private static final float ROTOR_END = 32;
    /** A hundredth of a block. The original has a thousandth, which flickers from afar today. */
    private static final float ROTOR_DISTANCE = 0.16F;

    private LargePowerAssets() {}

    private static Map.Entry<String, String> text(String key, String english) {
        return Map.entry("tooltip.gregtech.multiblock.power." + key, english);
    }

    /** Has to run after {@link MultiblockAssets} has made the models of all main blocks. */
    static void addTo(Map<ResourceLocation, String> files) {
        for (int pressure : LargeBoilerBlock.PRESSURE.getPossibleValues()) {
            GeneratedPack.addJson(files, GregTech.id("models/" + boilerModel(pressure)), boiler(pressure));
        }
        LargePowerMachines.boilers().forEach(boiler -> {
            addStates(files, boiler, state -> boilerModel(state.getValue(LargeBoilerBlock.PRESSURE)));
            addItem(files, boiler, boilerModel(0));
        });
        LargePowerMachines.dynamos().forEach(dynamo -> addStates(files, dynamo, state -> modelOf(dynamo.get(), state)));
        for (var turbines : List.of(LargePowerMachines.steamTurbines(), LargePowerMachines.gasTurbines())) {
            turbines.forEach(turbine -> addTurbine(files, turbine));
        }
        addItem(files, LargePowerMachines.heatExchanger(), textureOf(LargePowerMachines.heatExchanger().get()) + "/bottom");
    }

    private static String textureOf(MachineBlock block) {
        return FOLDER + block.definition().parameters().getString("gt.texture");
    }

    /** The plain one, as {@link MultiblockAssets} calls it. */
    private static String modelOf(MachineBlock block, BlockState state) {
        return textureOf(block) + "/" + sideOf(state.getValue(block.facingProperty()));
    }

    /** The side of the model that shows the front. Machines that face horizontally are turned. */
    private static String sideOf(Direction facing) {
        return facing == Direction.UP ? "top" : facing == Direction.DOWN ? "bottom" : "front";
    }

    private static String boilerModel(int pressure) {
        return FOLDER + "largeboiler/pressure_" + pressure;
    }

    private static JsonObject boiler(int pressure) {
        JsonArray boxes = layers();
        boxes.add(cube(side -> side == Direction.NORTH ? new Face("gauge", SteamMachineAssets.NO_TINT) : null));
        boxes.add(cube(side -> side == Direction.NORTH ? new Face("needle", 1) : null));
        JsonObject model = model(FOLDER + "largeboiler/front", boxes);
        JsonObject textures = new JsonObject();
        textures.addProperty("gauge", GregTech.id("block/machine/barometer/base").toString());
        textures.addProperty("needle", GregTech.id("block/machine/barometer/%02d".formatted(Math.clamp(pressure, 0, BoilerProcess.GAUGE_STEPS))).toString());
        model.add("textures", textures);
        return model;
    }

    private static void addTurbine(Map<ResourceLocation, String> files, DeferredBlock<? extends LargeTurbineBlock> turbine) {
        for (Direction front : List.of(Direction.NORTH, Direction.UP, Direction.DOWN)) {
            for (boolean active : new boolean[] {false, true}) {
                String plain = textureOf(turbine.get()) + "/" + sideOf(front);
                GeneratedPack.addJson(files, GregTech.id("models/" + rotorModel(plain, active)), rotor(plain, front, active));
            }
        }
        addStates(files, turbine, state -> {
            String plain = modelOf(turbine.get(), state);
            return state.getValue(LargeTurbineBlock.FORMED) ? rotorModel(plain, state.getValue(LargeConverterBlock.ACTIVE)) : plain;
        });
    }

    private static String rotorModel(String plain, boolean active) {
        return plain + (active ? "_active" : "_formed");
    }

    private static JsonObject rotor(String plain, Direction front, boolean active) {
        JsonArray from = new JsonArray();
        JsonArray to = new JsonArray();
        boolean before = front.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        for (Axis axis : List.of(Axis.X, Axis.Y, Axis.Z)) {
            boolean across = axis != front.getAxis();
            from.add(across ? ROTOR_START : before ? -ROTOR_DISTANCE : SteamMachineAssets.BLOCK_SIZE);
            to.add(across ? ROTOR_END : before ? 0 : SteamMachineAssets.BLOCK_SIZE + ROTOR_DISTANCE);
        }
        JsonArray wholePicture = new JsonArray();
        for (int corner : new int[] {0, 0, SteamMachineAssets.BLOCK_SIZE, SteamMachineAssets.BLOCK_SIZE}) wholePicture.add(corner);
        JsonObject face = new JsonObject();
        face.addProperty("texture", "#rotor");
        face.add("uv", wholePicture);
        JsonObject faces = new JsonObject();
        faces.add(front.getName(), face);
        JsonObject element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        element.add("faces", faces);

        JsonArray boxes = layers();
        boxes.add(element);
        JsonObject model = model(plain, boxes);
        // Smooth light only works on faces that stay inside of their block.
        model.addProperty("ambientocclusion", false);
        JsonObject textures = new JsonObject();
        textures.addProperty("rotor", GregTech.id(FOLDER + (active ? "turbine_active" : "turbine")).toString());
        model.add("textures", textures);
        return model;
    }

    /** The boxes of layered_cube, which a model with boxes of its own does not inherit. */
    private static JsonArray layers() {
        JsonArray boxes = new JsonArray();
        boxes.add(cube(side -> new Face("colored_" + nameOf(side), SteamMachineAssets.MATERIAL_TINT)));
        boxes.add(cube(side -> new Face("overlay_" + nameOf(side), SteamMachineAssets.NO_TINT)));
        return boxes;
    }

    private static JsonObject cube(Function<Direction, Face> faces) {
        return SteamMachineAssets.box(Axis.Y, 0, 0, SteamMachineAssets.BLOCK_SIZE, SteamMachineAssets.BLOCK_SIZE, faces);
    }

    private static String nameOf(Direction side) {
        return switch (side) {
            case DOWN -> "bottom";
            case UP -> "top";
            case NORTH -> "front";
            case SOUTH -> "back";
            case WEST -> "right";
            case EAST -> "left";
        };
    }

    private static JsonObject model(String parent, JsonArray boxes) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", GregTech.id(parent).toString());
        model.add("elements", boxes);
        return model;
    }

    private static void addStates(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> block, Function<BlockState, String> modelOf) {
        JsonObject variants = new JsonObject();
        for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
            JsonObject variant = new JsonObject();
            variant.addProperty("model", GregTech.id(modelOf.apply(state)).toString());
            Direction facing = state.getValue(block.get().facingProperty());
            if (facing.getAxis().isHorizontal()) {
                variant.addProperty("y", ((int) facing.toYRot() + HALF_TURN) % 360);
                variant.addProperty("uvlock", true);
            }
            variants.add(variantName(state), variant);
        }
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState);
    }

    private static void addItem(Map<ResourceLocation, String> files, DeferredBlock<?> block, String model) {
        JsonObject item = new JsonObject();
        item.addProperty("parent", GregTech.id(model).toString());
        GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), item);
    }

    private static String variantName(BlockState state) {
        return state.getValues().entrySet().stream().map(entry -> entry.getKey().getName() + "="
                + entry.getValue().toString().toLowerCase(Locale.ROOT)).collect(Collectors.joining(","));
    }
}
