package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.electric.Activity;
import gregtech.machine.electric.BatteryBlock;
import gregtech.machine.electric.BatteryItem;
import gregtech.machine.electric.BatteryLook;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricMotorBlock;
import gregtech.machine.electric.ElectricTransformerBlock;
import gregtech.machine.electric.SolarPanelBlock;
import gregtech.machine.rotation.TurbineMotion;
import gregtech.registry.GTElectric;
import gregtech.resource.RotationAssets.Sides;
import gregtech.resource.SteamMachineAssets.Face;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Creates the models and English names of everything electric but wires.
 *
 * <p>Like the original, every direction has a model of its own instead of being turned, which would turn its textures as
 * well. All of them have a layer with the colour of their material and one above it that shows what they do.
 */
final class ElectricAssets {
    private static final int BLOCK = SteamMachineAssets.BLOCK_SIZE;
    /** How far the bar of a battery sticks out, so that it can be seen. */
    private static final float BAR_DISTANCE = 0.032F;

    private ElectricAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTElectric.machines().forEach(block -> englishNames.addProperty(
                Util.makeDescriptionId("block", block.getId()), block.get().definition().displayName()));
        GTElectric.batteries().forEach(battery -> englishNames.addProperty(
                Util.makeDescriptionId("block", battery.getId()), battery.get().type().definition().displayName()));
        englishNames.addProperty("itemGroup.gregtech.quantum_energizers", "Quantum Energizers");
        GeneratedPack.addEnglishNames(files, englishNames);

        for (ConverterKind kind : ConverterKind.ELECTRIC) {
            addConverters(files, kind, kind == ConverterKind.QUANTUM_ENERGIZER ? kind.path() : kind.path() + "_electric", GTElectric.converters(kind).stream());
        }
        addEngines(files, "engine_electric", GTElectric.engines().stream());
        addBatteryBoxes(files, "battery_box", GTElectric.batteryBoxes().filter(box -> box.get().slots() == 4));
        addBatteryBoxes(files, "battery_box_large", GTElectric.batteryBoxes().filter(box -> box.get().slots() == 16));
        addSolarPanels(files);
        GTElectric.batteries().map(battery -> battery.get().type().look()).distinct().forEach(look -> addBatteryModels(files, look));
        GTElectric.batteries().forEach(battery -> addBattery(files, battery));
    }

    /** @param folder where their pictures are */
    static void addConverters(Map<ResourceLocation, String> files, ConverterKind kind, String folder, Stream<? extends DeferredBlock<?>> blocks) {
        // The others only show something where the energy comes out.
        Predicate<Integer> hasPicture = switch (kind) {
            case DYNAMO, TRANSFORMER, QUANTUM_ENERGIZER, LASER_ABSORBER,
                 FLUX_DYNAMO, FLUX_MOTOR, FLUX_HEATER, FLUX_COOLER, FLUX_MAGNET, FLUX_LASER -> place -> true;
            case MOTOR, HEATER, LASER -> place -> place == 0;
            case COOLER, MAGNET -> place -> place < 2;
        };
        Map<String, String> overlays = switch (kind) {
            case MOTOR, FLUX_MOTOR -> Arrays.stream(TurbineMotion.values()).collect(Collectors.toMap(
                    motion -> ElectricMotorBlock.MOTION.getName() + "=" + motion.getSerializedName(), ElectricAssets::overlayOf));
            case TRANSFORMER -> activityOverlays();
            default -> Map.of(RotationAssets.active(false), "overlay", RotationAssets.active(true), "overlay_active");
        };
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            Set<Direction> pictured = sides(side -> hasPicture.test(side == facing ? 0 : side == facing.getOpposite() ? 1 : 2));
            Sides colored = new Sides(folder + "/colored/", "front", "back");
            overlays.forEach((state, overlay) -> variants.add(RotationAssets.key(facing) + "," + state, RotationAssets.variant(
                    addMachine(files, folder, facing, overlay, side -> colored.textureOn(side, facing), pictured,
                            side -> colored.in(folder + "/" + overlay + "/").textureOn(side, facing)))));
        }
        RotationAssets.addBlocks(files, blocks, variants, folder + "/up_overlay");
    }

    private static String overlayOf(TurbineMotion motion) {
        return switch (motion) {
            case STILL -> "overlay";
            case CLOCKWISE_SLOW -> "overlay_active_rs";
            case CLOCKWISE_FAST -> "overlay_active_rf";
            case COUNTERCLOCKWISE_SLOW -> "overlay_active_ls";
            case COUNTERCLOCKWISE_FAST -> "overlay_active_lf";
        };
    }

    static Map<String, String> activityOverlays() {
        return Arrays.stream(Activity.values()).collect(Collectors.toMap(
                activity -> ElectricTransformerBlock.ACTIVITY.getName() + "=" + activity.getSerializedName(), activity -> switch (activity) {
                    case NONE -> "overlay";
                    case SOMETIMES -> "overlay_blinking";
                    case ALWAYS -> "overlay_active";
                }));
    }

    /** A whole block with a coloured layer, and another one above it on some of its sides. */
    static ResourceLocation addMachine(Map<ResourceLocation, String> files, String folder, Direction facing, String overlay,
                                               Function<Direction, String> colored, Set<Direction> pictured, Function<Direction, String> picture) {
        return RotationAssets.addModel(files, folder + "/" + facing.getName() + "_" + overlay, folder + "/colored/side", List.of(
                RotationAssets.WHOLE_BLOCK.element(colored, true, false),
                new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, pictured).element(picture, false, false)));
    }

    private static Set<Direction> sides(Predicate<Direction> filter) {
        return Stream.of(Direction.values()).filter(filter).collect(Collectors.toSet());
    }

    static void addBatteryBoxes(Map<ResourceLocation, String> files, String folder, Stream<? extends DeferredBlock<?>> boxes) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            Sides colored = new Sides(folder + "/colored/", "front", "side");
            activityOverlays().forEach((state, overlay) -> variants.add(RotationAssets.key(facing) + "," + state, RotationAssets.variant(
                    addMachine(files, folder, facing, overlay, side -> colored.textureOn(side, facing), ModelBox.ALL,
                            side -> colored.in(folder + "/" + overlay + "/").textureOn(side, facing)))));
        }
        RotationAssets.addBlocks(files, boxes, variants, folder + "/up_overlay");
    }

    private static void addSolarPanels(Map<ResourceLocation, String> files) {
        JsonObject variants = new JsonObject();
        for (Direction facing : SolarPanelBlock.FACING.getPossibleValues()) {
            Function<Direction, String> name = side -> side == Direction.UP ? "top"
                    : (side == Direction.DOWN ? "bottom" : "side") + (side == facing ? "_facing" : "");
            for (boolean active : new boolean[] {false, true}) {
                String overlay = active ? "overlay_active" : "overlay";
                variants.add(RotationAssets.key(facing) + "," + RotationAssets.active(active), RotationAssets.variant(addMachine(
                        files, "solar_panel", facing, overlay,
                        side -> RotationAssets.texture("solar_panel/colored/" + name.apply(side)),
                        sides(side -> !name.apply(side).equals("bottom")),
                        side -> RotationAssets.texture("solar_panel/" + overlay + "/" + name.apply(side)))));
            }
        }
        RotationAssets.addBlocks(files, GTElectric.solarPanels().stream(), variants, "solar_panel/down_overlay");
    }

    /** Built like a steam engine, but without the pipes. The client colours its core by how strong it is set. */
    static void addEngines(Map<ResourceLocation, String> files, String folder, Stream<? extends DeferredBlock<?>> engines) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            variants.add(RotationAssets.key(facing), RotationAssets.variant(RotationAssets.addModel(
                    files, folder + "/" + facing.getName(), folder + "/colored/side", engine(folder, facing))));
        }
        RotationAssets.addBlocks(files, engines, variants, folder + "/up");
    }

    private static List<JsonObject> engine(String folder, Direction facing) {
        Axis axis = facing.getAxis();
        Direction back = facing.getOpposite();
        Function<Direction, Face> plate = side -> colored(folder, side == facing ? "front" : side == back ? "back" : "side");
        List<JsonObject> boxes = new ArrayList<>();
        boxes.add(SteamMachineAssets.box(axis, 1, 1, 15, 15, side -> side.getAxis() == axis ? null : colored(folder, "cage")));
        boxes.add(SteamMachineAssets.box(axis, 1, 1, 15, 15, side -> side.getAxis() == axis ? null : overlay(folder, "cage")));
        boxes.add(SteamMachineAssets.box(axis, 0, 0, SteamMachineAssets.PLATE, BLOCK, plate));
        boxes.add(SteamMachineAssets.box(axis, BLOCK - SteamMachineAssets.PLATE, 0, BLOCK, BLOCK, plate));
        boxes.add(SteamMachineAssets.box(axis, 0, 4, BLOCK, 12, side -> side == back ? null
                : new Face(engineTexture(folder, "colored/engine"), SteamMachineAssets.TEMPERATURE_TINT)));
        boxes.add(SteamMachineAssets.box(axis, 0, 3, BLOCK, 13, side -> side.getAxis() == axis ? null : overlay(folder, "engine_hull")));
        boxes.add(SteamMachineAssets.box(axis, 0, 0, BLOCK, BLOCK, side -> side == back ? overlay(folder, "back") : null));
        // That helper writes the names of variables. These are whole textures, for which RotationAssets makes the variables.
        boxes.forEach(box -> box.getAsJsonObject("faces").asMap().values().forEach(face -> face.getAsJsonObject().addProperty(
                "texture", face.getAsJsonObject().get("texture").getAsString().substring(1))));
        return boxes;
    }

    private static Face colored(String folder, String name) {
        return new Face(engineTexture(folder, "colored/" + name), SteamMachineAssets.MATERIAL_TINT);
    }

    private static Face overlay(String folder, String name) {
        return new Face(engineTexture(folder, "overlay/" + name), SteamMachineAssets.NO_TINT);
    }

    private static String engineTexture(String folder, String name) {
        return RotationAssets.texture(folder + "/" + name);
    }

    private static void addBattery(Map<ResourceLocation, String> files, DeferredItem<BatteryItem> battery) {
        BatteryLook look = battery.get().type().look();
        JsonObject variants = new JsonObject();
        for (int charge : BatteryBlock.CHARGE.getPossibleValues()) {
            variants.add(BatteryBlock.CHARGE.getName() + "=" + charge, RotationAssets.variant(batteryModel(look, Math.min(charge, look.steps()))));
        }
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, battery.getId().withPrefix("blockstates/"), blockState);

        JsonArray overrides = new JsonArray();
        for (int charge = 1; charge <= look.steps(); charge++) {
            JsonObject predicate = new JsonObject();
            // A little less than the exact value, because fractions are never quite exact.
            predicate.addProperty(GregTech.id("charge").toString(), (charge - 0.5F) / look.steps());
            JsonObject override = new JsonObject();
            override.add("predicate", predicate);
            override.addProperty("model", batteryModel(look, charge).toString());
            overrides.add(override);
        }
        JsonObject item = new JsonObject();
        item.addProperty("parent", batteryModel(look, 0).toString());
        item.add("overrides", overrides);
        GeneratedPack.addJson(files, battery.getId().withPrefix("models/item/"), item);
    }

    private static ResourceLocation batteryModel(BatteryLook look, int charge) {
        return GregTech.id("block/machine/battery/" + look.folder() + "/charge_" + charge);
    }

    /** One for every step of its bar, or of the glow of a crystal. */
    private static void addBatteryModels(Map<ResourceLocation, String> files, BatteryLook look) {
        for (int charge = 0; charge <= look.steps(); charge++) {
            JsonArray elements = new JsonArray();
            Map<Direction, String> body = new LinkedHashMap<>();
            for (Direction side : Direction.values()) body.put(side, side == Direction.DOWN ? "#bottom" : side == Direction.UP ? "#top" : "#sides");
            JsonObject box = batteryBox(look, 0, 0, look.height(), body, look.isCrystal());
            if (look.isCrystal()) {
                JsonObject light = new JsonObject();
                light.addProperty("block_light", look.light(charge));
                light.addProperty("sky_light", look.light(charge));
                box.add("neoforge_data", light);
            }
            elements.add(box);
            if (!look.isCrystal() && charge > 0) {
                Map<Direction, String> bar = Direction.Plane.HORIZONTAL.stream().collect(Collectors.toMap(Function.identity(), side -> "#bar"));
                elements.add(batteryBox(look, BAR_DISTANCE, 1, 1 + charge, bar, true));
            }
            JsonObject textures = new JsonObject();
            Stream.of("bottom", "top", "sides", "bar").filter(name -> !name.equals("bar") || !look.isCrystal()).forEach(name ->
                    textures.addProperty(name, RotationAssets.texture("battery/" + look.folder() + "/" + name)));
            textures.addProperty("particle", "#sides");
            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:block/block");
            model.addProperty("render_type", "minecraft:cutout");
            model.add("textures", textures);
            model.add("elements", elements);
            GeneratedPack.addJson(files, batteryModel(look, charge).withPrefix("models/"), model);
        }
    }

    private static JsonObject batteryBox(BatteryLook look, float distance, int bottom, int top, Map<Direction, String> textures, boolean isTinted) {
        JsonObject faces = new JsonObject();
        textures.forEach((side, texture) -> {
            JsonObject face = new JsonObject();
            face.addProperty("texture", texture);
            if (isTinted) face.addProperty("tintindex", 0);
            if (side == Direction.DOWN) face.addProperty("cullface", side.getName());
            faces.add(side.getName(), face);
        });
        JsonObject element = new JsonObject();
        element.add("from", array(look.margin() - distance, bottom, look.margin() - distance));
        element.add("to", array(BLOCK - look.margin() + distance, top, BLOCK - look.margin() + distance));
        element.add("faces", faces);
        return element;
    }

    private static JsonArray array(float... values) {
        JsonArray array = new JsonArray();
        for (float value : values) array.add(value);
        return array;
    }
}
