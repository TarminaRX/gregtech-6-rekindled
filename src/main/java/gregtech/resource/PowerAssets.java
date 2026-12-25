package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.electric.Activity;
import gregtech.machine.electric.BatteryBoxBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.LongDistanceActivity;
import gregtech.machine.electric.LongDistanceTransformerBlock;
import gregtech.machine.electric.PowerCellBlock;
import gregtech.machine.electric.PowerCellItem;
import gregtech.machine.electric.PowerCellType;
import gregtech.machine.electric.PowerCellType.Shape;
import gregtech.machine.electric.ZpmDechargerBlock;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTPowerItems;
import gregtech.registry.GTPowerItems.LongDistanceWire;
import gregtech.resource.RotationAssets.Sides;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** Creates the models, English names and texts of flux machines and of everything that {@link GTPowerItems} registers. */
final class PowerAssets {
    private static final int BLOCK = 16;
    /** The client gives the ZPM in a decharger a colour of its own. */
    private static final int ZPM_LAYER = 1;
    private static final Set<Direction> ALL = ModelBox.ALL;
    private static final String TEXTS = """
            {
              "itemGroup.gregtech.laser_absorbers": "Laser Absorbers",
              "itemGroup.gregtech.crystal_chargers": "Crystal Chargers",
              "itemGroup.gregtech.portable_power_cells": "Portable Power Cells",
              "itemGroup.gregtech.zpm": "ZPM",
              "message.gregtech.engine.stopped": "Stopped",
              "tooltip.gregtech.electric.input.exact": "Energy IN: %s %s/t",
              "tooltip.gregtech.electric.efficiency_of": "Efficiency: %s%%",
              "tooltip.gregtech.electric.extenders": "Remember to use Universal Extenders if you need to literally cut Corners",
              "tooltip.gregtech.electric.accepts_flux": "Can accept Redstone Flux (RF) losslessly",
              "tooltip.gregtech.electric.emits_flux": "Can emit Redstone Flux (RF) losslessly",
              "tooltip.gregtech.electric.emits_flux.lossy": "Can emit Redstone Flux (RF) with a Loss of 50%%",
              "tooltip.gregtech.electric.selector.1": "Selector Covers can set the amount of emitted Packets",
              "tooltip.gregtech.electric.selector.2": "Mode 0 = Emit as much as possible, this is Default",
              "tooltip.gregtech.electric.selector.3": "Mode 1 - 15 = Emit up to 1 - 15 Packets if enough Energy Storages",
              "tooltip.gregtech.electric.zpm.artifact": "An Ancient Artifact of huge Power",
              "tooltip.gregtech.electric.zpm.capacity": "Capacity: %s%s",
              "tooltip.gregtech.long_distance_wire.amperage": "Amperage: UNLIMITED",
              "tooltip.gregtech.long_distance_wire.loss": "Loss: 0.125 EU/m"
            }""";

    private PowerAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = JsonParser.parseString(TEXTS).getAsJsonObject();
        Stream.concat(GTFluxMachines.machines(), GTPowerItems.machines()).forEach(block ->
                names.addProperty(Util.makeDescriptionId("block", block.getId()), block.get().definition().displayName()));
        GTPowerItems.cells().forEach(cell -> names.addProperty(Util.makeDescriptionId("block", cell.getId()), cell.get().type().definition().displayName()));
        GTPowerItems.longDistanceWires().forEach(wire -> names.addProperty(Util.makeDescriptionId("block", wire.block().getId()),
                "Long Distance Electric Wire (" + wire.block().get().voltageName() + ")"));
        GeneratedPack.addEnglishNames(files, names);

        for (ConverterKind kind : ConverterKind.FLUX) ElectricAssets.addConverters(files, kind, kind.path(), GTFluxMachines.converters(kind).stream());
        ElectricAssets.addConverters(files, ConverterKind.LASER_ABSORBER, "laser_absorber", GTPowerItems.laserAbsorbers().stream());
        ElectricAssets.addEngines(files, "flux_engine", GTFluxMachines.engines().stream());
        ElectricAssets.addBatteryBoxes(files, "crystal_charger", GTPowerItems.crystalChargers().stream());
        ElectricAssets.addBatteryBoxes(files, "large_crystal_charger", GTPowerItems.largeCrystalChargers().stream());
        GTPowerItems.dechargers().forEach(decharger -> addDecharger(files, decharger));
        addTransformers(files);
        for (Shape shape : Shape.values()) addCellModels(files, shape);
        GTPowerItems.cells().forEach(cell -> addCell(files, cell));
        GTPowerItems.longDistanceWires().forEach(wire -> addWire(files, wire));
    }

    /** Built like a battery box, but with a back of its own, in which the top of the ZPM can be seen. */
    private static void addDecharger(Map<ResourceLocation, String> files, DeferredBlock<BatteryBoxBlock> decharger) {
        String folder = decharger.getId().getPath();
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            Sides colored = new Sides(folder + "/colored/", "front", "back");
            for (Activity activity : Activity.values()) {
                String overlay = switch (activity) {
                    case NONE -> "overlay";
                    case SOMETIMES -> "overlay_blinking";
                    case ALWAYS -> "overlay_active";
                };
                for (boolean loaded : new boolean[] {false, true}) {
                    List<JsonObject> boxes = new ArrayList<>();
                    boxes.add(whole(ALL).element(side -> colored.textureOn(side, facing), true, false));
                    boxes.add(whole(Set.of(facing, facing.getOpposite())).element(
                            side -> colored.in(folder + "/" + overlay + "/").textureOn(side, facing), false, false));
                    if (loaded) boxes.add(zpm(facing.getOpposite(), activity != Activity.NONE));
                    variants.add(RotationAssets.key(facing) + "," + BatteryBoxBlock.ACTIVITY.getName() + "=" + activity.getSerializedName()
                            + "," + ZpmDechargerBlock.LOADED.getName() + "=" + loaded, RotationAssets.variant(RotationAssets.addModel(
                            files, folder + "/" + facing.getName() + "_" + overlay + (loaded ? "_loaded" : ""), folder + "/colored/side", boxes)));
                }
            }
        }
        RotationAssets.addBlocks(files, Stream.of(decharger), variants, folder + "/up_overlay");
    }

    private static JsonObject zpm(Direction side, boolean glows) {
        JsonObject element = whole(Set.of(side)).element(any -> RotationAssets.texture("zpm/top"), true, glows);
        element.getAsJsonObject("faces").asMap().values().forEach(face -> face.getAsJsonObject().addProperty("tintindex", ZPM_LAYER));
        return element;
    }

    private static ModelBox whole(Set<Direction> sides) {
        return new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, sides);
    }

    private static void addTransformers(Map<ResourceLocation, String> files) {
        String folder = "long_distance_transformer";
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            Sides colored = new Sides(folder + "/colored/", "front", "back");
            for (LongDistanceActivity activity : LongDistanceActivity.values()) {
                String overlay = switch (activity) {
                    case NONE -> "overlay";
                    case SOMETIMES -> "overlay_blinking";
                    case ALWAYS -> "overlay_active";
                    case UNLOADED -> "overlay_unloaded";
                };
                variants.add(RotationAssets.key(facing) + "," + LongDistanceTransformerBlock.ACTIVITY.getName() + "=" + activity.getSerializedName(),
                        RotationAssets.variant(ElectricAssets.addMachine(files, folder, facing, overlay, side -> colored.textureOn(side, facing), ALL,
                                side -> colored.in(folder + "/" + overlay + "/").textureOn(side, facing))));
            }
        }
        RotationAssets.addBlocks(files, GTPowerItems.longDistanceTransformers().stream(), variants, folder + "/up_overlay");
    }

    // Power cells

    private static ResourceLocation cellModel(Shape shape, int charge) {
        return GregTech.id("block/machine/" + shape.path() + "/charge_" + charge);
    }

    /** One for every step of its glow. */
    private static void addCellModels(Map<ResourceLocation, String> files, Shape shape) {
        String folder = shape.path() + "/";
        // The top and the bottom of a power cell are the same.
        String bottom = shape == Shape.POWER_CELL ? "top" : "bottom";
        Function<Direction, String> texture = side -> RotationAssets.texture(folder + (side == Direction.UP ? "top" : side == Direction.DOWN ? bottom : "sides"));
        List<ModelBox> boxes = switch (shape) {
            case POWER_CELL -> List.of(new ModelBox(6, 0, 6, 10, 16, 10, ALL));
            case ANEUTRONIC_FUSION_CELL -> List.of(new ModelBox(4, 0, 4, 12, 4, 12, ALL));
            case ZPM -> List.of(new ModelBox(5, 4, 5, 11, 12, 11, ALL), new ModelBox(4, 0, 4, 12, 4, 12, ALL));
        };
        for (int charge = 0; charge <= PowerCellType.STEPS; charge++) {
            List<JsonObject> elements = new ArrayList<>();
            for (ModelBox box : boxes) {
                JsonObject element = box.element(texture, true, true);
                // The original goes from half to full brightness.
                for (String light : List.of("block_light", "sky_light")) element.getAsJsonObject("neoforge_data").addProperty(light, 7 + (charge + 1) / 2);
                elements.add(element);
                if (shape == Shape.POWER_CELL) elements.add(box.element(side -> texture.apply(side) + "_overlay", false, false));
            }
            RotationAssets.addModel(files, folder + "charge_" + charge, folder + "sides", elements);
        }
    }

    private static void addCell(Map<ResourceLocation, String> files, DeferredItem<PowerCellItem> cell) {
        Shape shape = cell.get().type().shape();
        JsonObject variants = new JsonObject();
        JsonArray overrides = new JsonArray();
        for (int charge = 0; charge <= PowerCellType.STEPS; charge++) {
            variants.add(PowerCellBlock.CHARGE.getName() + "=" + charge, RotationAssets.variant(cellModel(shape, charge)));
            if (charge == 0) continue;
            JsonObject predicate = new JsonObject();
            // A little less than the exact value, because fractions are never quite exact.
            predicate.addProperty(GregTech.id("charge").toString(), (charge - 0.5F) / PowerCellType.STEPS);
            JsonObject override = new JsonObject();
            override.add("predicate", predicate);
            override.addProperty("model", cellModel(shape, charge).toString());
            overrides.add(override);
        }
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        GeneratedPack.addJson(files, cell.getId().withPrefix("blockstates/"), state);
        JsonObject item = new JsonObject();
        item.addProperty("parent", cellModel(shape, 0).toString());
        item.add("overrides", overrides);
        GeneratedPack.addJson(files, cell.getId().withPrefix("models/item/"), item);
    }

    private static void addWire(Map<ResourceLocation, String> files, LongDistanceWire wire) {
        String name = "long_distance_wire/" + wire.block().get().voltageName().toLowerCase(Locale.ROOT);
        ResourceLocation model = GregTech.id("block/machine/" + name);
        JsonObject textures = new JsonObject();
        textures.addProperty("all", RotationAssets.texture(name));
        JsonObject cube = new JsonObject();
        cube.addProperty("parent", "minecraft:block/cube_all");
        cube.add("textures", textures);
        GeneratedPack.addJson(files, model.withPrefix("models/"), cube);
        JsonObject variants = new JsonObject();
        variants.add("", RotationAssets.variant(model));
        CrucibleAssets.addBlock(files, wire.block(), variants, model);
    }
}
