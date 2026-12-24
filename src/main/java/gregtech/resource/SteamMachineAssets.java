package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.steam.BoilerProcess;
import gregtech.machine.steam.SteamBoilerBlock;
import gregtech.machine.steam.SteamEngineBlock;
import gregtech.registry.GTSteamMachines;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Creates the models of steam boilers and steam engines. All materials share them and differ only in tint.
 *
 * <p>Boilers have one for every position of the needle, and engines one for every direction.
 */
final class SteamMachineAssets {
    private static final int BLOCK_SIZE = 16;
    private static final int PLATE = 2;
    private static final int DEGREES_FROM_SOUTH_TO_NORTH = 180;

    /** Layers of the engine that the client colours. */
    private static final int MATERIAL_TINT = 0;
    private static final int TEMPERATURE_TINT = 1;
    private static final int NO_TINT = -1;

    private SteamMachineAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (int pressure = 0; pressure <= BoilerProcess.GAUGE_STEPS; pressure++) {
            GeneratedPack.addJson(files, boilerModel(pressure).withPrefix("models/"), boiler(pressure));
        }
        for (Direction facing : Direction.values()) {
            GeneratedPack.addJson(files, engineModel(facing).withPrefix("models/"), engine(facing));
        }

        JsonObject boilerStates = boilerStates();
        GTSteamMachines.boilers().forEach(boiler -> addBlock(files, boiler, boilerStates, boilerModel(0)));
        JsonObject engineStates = new JsonObject();
        for (Direction facing : Direction.values()) {
            engineStates.add(SteamEngineBlock.FACING.getName() + "=" + facing.getName(), with("model", engineModel(facing)));
        }
        GTSteamMachines.engines().forEach(engine -> addBlock(files, engine, engineStates, engineModel(Direction.UP)));
    }

    private static void addBlock(Map<ResourceLocation, String> files, DeferredBlock<?> block, JsonObject variants, ResourceLocation item) {
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState);
        GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), with("parent", item));
    }

    private static ResourceLocation boilerModel(int pressure) {
        return GregTech.id("block/machine/boiler_steam/pressure_" + pressure);
    }

    /** The rest is a file, because only the needle moves. */
    private static JsonObject boiler(int pressure) {
        JsonObject model = with("parent", GregTech.id("block/machine/boiler_steam"));
        model.add("textures", with("needle", GregTech.id("block/machine/barometer/%02d".formatted(pressure))));
        return model;
    }

    private static JsonObject boilerStates() {
        JsonObject variants = new JsonObject();
        for (Direction facing : SteamBoilerBlock.FACING.getPossibleValues()) {
            for (int pressure : SteamBoilerBlock.PRESSURE.getPossibleValues()) {
                JsonObject variant = with("model", boilerModel(pressure));
                variant.addProperty("y", ((int) facing.toYRot() + DEGREES_FROM_SOUTH_TO_NORTH) % 360);
                variant.addProperty("uvlock", true);
                variants.add(SteamBoilerBlock.FACING.getName() + "=" + facing.getName() + ","
                        + SteamBoilerBlock.PRESSURE.getName() + "=" + pressure, variant);
            }
        }
        return variants;
    }

    private static ResourceLocation engineModel(Direction facing) {
        return GregTech.id("block/machine/engine_steam/" + facing.getName());
    }

    /**
     * An engine between two plates, inside a cage and with a cross of pipes through it. Like the original, it is built
     * anew for every direction instead of being turned, which would turn its textures as well.
     */
    private static JsonObject engine(Direction facing) {
        Axis axis = facing.getAxis();
        JsonArray boxes = new JsonArray();
        boxes.add(box(axis, 1, 1, 15, 15, side -> side.getAxis() == axis ? null : new Face("cage", MATERIAL_TINT)));
        Function<Direction, Face> plate = side -> new Face(side == facing ? "front" : side == facing.getOpposite() ? "back" : "side", MATERIAL_TINT);
        boxes.add(box(axis, 0, 0, PLATE, BLOCK_SIZE, plate));
        boxes.add(box(axis, BLOCK_SIZE - PLATE, 0, BLOCK_SIZE, BLOCK_SIZE, plate));
        for (Axis pipe : List.of(Axis.X, Axis.Y, Axis.Z)) {
            if (pipe == axis) continue;
            boxes.add(box(pipe, 0, 6, BLOCK_SIZE, 10, side -> new Face(side.getAxis() == pipe ? "pipe_side" : "pipe", MATERIAL_TINT)));
        }
        boxes.add(box(axis, 0, 4, BLOCK_SIZE, 12, side -> side == facing.getOpposite() ? null : new Face("engine", TEMPERATURE_TINT)));
        boxes.add(box(axis, 0, 3, BLOCK_SIZE, 13, side -> side.getAxis() == axis ? null : new Face("engine_hull", MATERIAL_TINT)));
        // The opening for the steam. The other overlays of the original are completely transparent.
        boxes.add(box(axis, 0, 0, BLOCK_SIZE, BLOCK_SIZE, side -> side == facing.getOpposite() ? new Face("inlet", NO_TINT) : null));

        JsonObject textures = new JsonObject();
        for (String name : List.of("cage", "front", "back", "side", "pipe", "pipe_side", "engine", "engine_hull")) {
            textures.addProperty(name, GregTech.id("block/machine/engine_steam/colored/" + name).toString());
        }
        textures.addProperty("inlet", GregTech.id("block/machine/engine_steam/overlay/back").toString());
        textures.addProperty("particle", "#side");

        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        model.add("textures", textures);
        model.add("elements", boxes);
        return model;
    }

    private record Face(String texture, int tint) {}

    /**
     * @param axis  the direction it lies in
     * @param start where it begins along that direction
     * @param inset where it begins in the two other directions
     * @param end   where it ends along its direction
     * @param width where it ends in the two others
     * @param faces what is on each side, or null if that side is left out
     */
    private static JsonObject box(Axis axis, int start, int inset, int end, int width, Function<Direction, Face> faces) {
        JsonArray from = new JsonArray();
        JsonArray to = new JsonArray();
        for (Axis each : List.of(Axis.X, Axis.Y, Axis.Z)) {
            from.add(each == axis ? start : inset);
            to.add(each == axis ? end : width);
        }
        JsonObject sides = new JsonObject();
        for (Direction side : Direction.values()) {
            Face face = faces.apply(side);
            if (face == null) continue;
            JsonObject content = new JsonObject();
            content.addProperty("texture", "#" + face.texture);
            if (face.tint != NO_TINT) content.addProperty("tintindex", face.tint);
            if (touchesNeighbour(side, axis, start, inset, end, width)) content.addProperty("cullface", side.getName());
            sides.add(side.getName(), content);
        }
        JsonObject element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        element.add("faces", sides);
        return element;
    }

    private static boolean touchesNeighbour(Direction side, Axis axis, int start, int inset, int end, int width) {
        boolean along = side.getAxis() == axis;
        return side.getAxisDirection() == Direction.AxisDirection.NEGATIVE
                ? (along ? start : inset) == 0
                : (along ? end : width) == BLOCK_SIZE;
    }

    private static JsonObject with(String key, ResourceLocation value) {
        JsonObject object = new JsonObject();
        object.addProperty(key, value.toString());
        return object;
    }
}
