package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.hopper.HopperKind;
import gregtech.machine.pipeline.PipelineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.pipe.item.ItemPipeType;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Creates the models, English names and texts of item pipes, hoppers, long distance pipelines and pumps. */
final class TransportAssets {
    private static final int BLOCK = 16;
    private static final String TEXTS = """
            {
              "itemGroup.gregtech.item_pipes": "Item Pipes",
              "itemGroup.gregtech.hoppers": "Hoppers",
              "itemGroup.gregtech.long_distance_transport": "Long Distance Transport",
              "itemGroup.gregtech.pumps": "Pumps",
              "tooltip.gregtech.item_pipe.step_size": "Stepsize: %s",
              "tooltip.gregtech.item_pipe.bandwidth": "Bandwidth: %s",
              "tooltip.gregtech.item_pipe.input_side": "Use Monkey Wrench to set Input Side",
              "tooltip.gregtech.item_pipe.output_side": "Use Monkey Wrench to set Output Side",
              "message.gregtech.item_pipe.between_pipes": "Will not work between two Item Pipes!",
              "message.gregtech.item_pipe.input_on": "Accepting from selected Side enabled",
              "message.gregtech.item_pipe.input_off": "Accepting from selected Side disabled",
              "message.gregtech.item_pipe.output_on": "Emitting to selected Side enabled",
              "message.gregtech.item_pipe.output_off": "Emitting to selected Side disabled",
              "tooltip.gregtech.hopper.slots": "Slot Count: %s",
              "tooltip.gregtech.hopper.slot_size": "Slot Size: %s",
              "tooltip.gregtech.hopper.stack_size": "Specified Stacksize: %s",
              "tooltip.gregtech.hopper.exact": "Exact Insertion Mode",
              "tooltip.gregtech.hopper.screwdriver": "Use Screwdriver to toggle Modes",
              "tooltip.gregtech.hopper.monkey_wrench": "Use Monkey Wrench to toggle Modes",
              "tooltip.gregtech.hopper.magnifying_glass": "Use Magnifying Glass to see Details",
              "tooltip.gregtech.hopper.soft_hammer": "Use Soft Hammer to Reset",
              "tooltip.gregtech.hopper.wrench": "Use Wrench to set Facing",
              "message.gregtech.hopper.any_amount": "Emits up to 64 Items",
              "message.gregtech.hopper.one_stack": "Emits up to 1 Stack",
              "message.gregtech.hopper.exact_amount": "Emits exact Stacksize of: %s",
              "message.gregtech.hopper.divisible_amount": "Emits divisible Stacksize of: %s",
              "message.gregtech.hopper.largest_stack": "Max Stacksize: %s",
              "message.gregtech.pipeline.is_target": "Is the Target",
              "message.gregtech.pipeline.sender": "Sender is at: X: %s Y: %s Z: %s",
              "message.gregtech.pipeline.has_target": "Has Target",
              "message.gregtech.pipeline.no_target": "Has no loaded Target",
              "message.gregtech.pipeline.target": "Target should be around: X: %s Y: %s Z: %s",
              "tooltip.gregtech.pump.clears": "Usable to clear large Bodies of Fluid",
              "tooltip.gregtech.pump.input": "Energy IN: %s RU/t (%s to %s, Back)",
              "tooltip.gregtech.pump.not_infinite": "Not suitable for making infinite Fluid Sources!",
              "tooltip.gregtech.pump.use_drain": "Use a Drain Cover for that instead!"
            }""";

    private TransportAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = JsonParser.parseString(TEXTS).getAsJsonObject();
        GTItemPipes.pipes().forEach(pipe -> addName(names, pipe, pipe.get().type().definition()));
        GTHoppers.hoppers().forEach(hopper -> addName(names, hopper, hopper.get().definition()));
        GTPipelines.machines().forEach(block -> addName(names, block, block.get().definition()));
        GTPipelines.pipelines().forEach(pipeline -> names.addProperty(Util.makeDescriptionId("block", pipeline.getId()), nameOf(pipeline.get())));
        GeneratedPack.addEnglishNames(files, names);

        GTItemPipes.pipes().forEach(pipe -> addItemPipe(files, pipe.getId(), pipe.get().type()));
        for (HopperKind kind : HopperKind.values()) {
            for (boolean glows : new boolean[] {false, true}) addHoppers(files, kind, glows);
        }
        addEnd(files, GTPipelines.itemEnd(), "pipeline_item");
        addEnd(files, GTPipelines.fluidEnd(), "pipeline_fluid");
        addPumps(files);
        GTPipelines.pipelines().forEach(pipeline -> addPipeline(files, pipeline));
    }

    private static void addName(JsonObject names, DeferredBlock<?> block, MachineDefinition definition) {
        names.addProperty(Util.makeDescriptionId("block", block.getId()), definition.displayName());
    }

    private static String nameOf(PipelineBlock pipeline) {
        return pipeline.isForItems() ? "Long Distance Item Pipeline" : "Long Distance Fluid Pipeline (" + pipeline.maxTemperature() + " K)";
    }

    // Item pipes

    /** Pipes of the same size and texture set share a model. Those with rings show them above it. */
    private static void addItemPipe(Map<ResourceLocation, String> files, ResourceLocation id, ItemPipeType type) {
        String set = ResourceNames.toSnakeCase(type.material().blockTextureSet());
        boolean glows = type.material().hasTag(MaterialTags.GLOWING);
        String end = "block/material/" + set + "/" + ResourceNames.toSnakeCase(type.size().texture());
        JsonObject pipe = pipe(type, "minecraft:solid", glows, GregTech.id("block/material/" + set + "/pipe_side").toString(), GregTech.id(end).toString());
        ResourceLocation model = GregTech.id("block/item_pipe/" + set + "_" + id.getPath().substring(id.getPath().lastIndexOf('/') + 1) + (glows ? "_glowing" : ""));
        GeneratedPack.addJson(files, model.withPrefix("models/"), type.restrictive() ? withRings(type, pipe) : pipe);
        JsonObject variants = new JsonObject();
        variants.add("", RotationAssets.variant(model));
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        GeneratedPack.addJson(files, id.withPrefix("blockstates/"), state);
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), parent(model));
    }

    private static JsonObject pipe(ItemPipeType type, String renderType, boolean glows, String side, String end) {
        return JsonParser.parseString("""
                {
                  "parent": "minecraft:block/block",
                  "loader": "gregtech:pipe",
                  "render_type": "%s",
                  "diameter": %d,
                  "glowing": %b,
                  "textures": {"side": "%s", "open_end": "%s", "particle": "#side"}
                }""".formatted(renderType, type.size().diameter(), glows, side, end)).getAsJsonObject();
    }

    /** The rings are the insulation of another pipe in the same place, because that has a colour of its own. */
    private static JsonObject withRings(ItemPipeType type, JsonObject pipe) {
        String ring = RotationAssets.texture("pipe/restrictor");
        JsonObject rings = pipe(type, "minecraft:cutout", false, ring, ring);
        rings.addProperty("insulated", true);
        rings.getAsJsonObject("textures").addProperty("insulation", ring);
        JsonObject children = new JsonObject();
        children.add("pipe", pipe);
        children.add("rings", rings);
        JsonObject textures = new JsonObject();
        textures.add("particle", pipe.getAsJsonObject("textures").get("side"));
        JsonObject model = parent(ResourceLocation.withDefaultNamespace("block/block"));
        model.addProperty("loader", "neoforge:composite");
        model.add("textures", textures);
        model.add("children", children);
        return model;
    }

    private static JsonObject parent(ResourceLocation model) {
        JsonObject parent = new JsonObject();
        parent.addProperty("parent", model.toString());
        return parent;
    }

    // Blocks with a front

    private static void addHoppers(Map<ResourceLocation, String> files, HopperKind kind, boolean glows) {
        String suffix = glows ? "_glowing" : "";
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            List<JsonObject> boxes = new ArrayList<>();
            for (ModelBox box : hopper(facing)) {
                boxes.add(box.element(side -> RotationAssets.texture(kind.path() + "/colored/"
                        + (side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : "side")), true, glows));
            }
            variants.add(RotationAssets.key(facing), RotationAssets.variant(RotationAssets.addModel(
                    files, kind.path() + "/" + facing.getName() + suffix, kind.path() + "/colored/side", boxes)));
        }
        RotationAssets.addBlocks(files, GTHoppers.hoppers(kind).stream().filter(hopper -> glows == glows(hopper.get().definition())),
                variants, kind.path() + "/down" + suffix);
    }

    /** A wide rim, a narrower body, and a spout to where it points unless that is up. */
    static List<ModelBox> hopper(Direction facing) {
        Set<Direction> allButTop = EnumSet.complementOf(EnumSet.of(Direction.UP));
        List<ModelBox> boxes = new ArrayList<>(List.of(
                new ModelBox(0, 10, 0, 16, 16, 16, ModelBox.ALL), new ModelBox(4, 4, 4, 12, 10, 12, allButTop)));
        switch (facing) {
            case UP -> {}
            case DOWN -> boxes.add(new ModelBox(6, 0, 6, 10, 4, 10, ModelBox.ALL));
            case NORTH -> boxes.add(new ModelBox(6, 4, 0, 10, 8, 4, ModelBox.ALL));
            case SOUTH -> boxes.add(new ModelBox(6, 4, 12, 10, 8, 16, ModelBox.ALL));
            case WEST -> boxes.add(new ModelBox(0, 4, 6, 4, 8, 10, ModelBox.ALL));
            case EAST -> boxes.add(new ModelBox(12, 4, 6, 16, 8, 10, ModelBox.ALL));
        }
        return boxes;
    }

    private static boolean glows(MachineDefinition definition) {
        String name = definition.parameters().getString("gt.material");
        return MaterialCatalog.get().materials().stream().anyMatch(material -> material.name().equals(name) && material.hasTag(MaterialTags.GLOWING));
    }

    private static void addEnd(Map<ResourceLocation, String> files, DeferredBlock<?> end, String folder) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            variants.add(RotationAssets.key(facing), RotationAssets.variant(addMachine(files, folder, facing, "overlay")));
        }
        RotationAssets.addBlocks(files, Stream.of(end), variants, folder + "/up_overlay");
    }

    private static void addPumps(Map<ResourceLocation, String> files) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.values()) {
            for (boolean active : new boolean[] {false, true}) {
                variants.add(RotationAssets.key(facing) + "," + RotationAssets.active(active), RotationAssets.variant(
                        addMachine(files, "pump", facing, active ? "overlay_active" : "overlay")));
            }
        }
        RotationAssets.addBlocks(files, GTPipelines.pumps().stream(), variants, "pump/up_overlay");
    }

    /** A whole block with a layer in the colour of its material, and another one above it. */
    private static ResourceLocation addMachine(Map<ResourceLocation, String> files, String folder, Direction facing, String overlay) {
        RotationAssets.Sides colored = new RotationAssets.Sides(folder + "/colored/", "front", "back");
        ModelBox whole = new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, ModelBox.ALL);
        return RotationAssets.addModel(files, folder + "/" + facing.getName() + "_" + overlay, folder + "/colored/side", List.of(
                whole.element(side -> colored.textureOn(side, facing), true, false),
                whole.element(side -> colored.in(folder + "/" + overlay + "/").textureOn(side, facing), false, false)));
    }

    private static void addPipeline(Map<ResourceLocation, String> files, DeferredBlock<PipelineBlock> pipeline) {
        String name = pipeline.get().isForItems() ? "long_distance_item" : "long_distance_fluid";
        ResourceLocation model = GregTech.id("block/machine/pipe/" + name);
        JsonObject textures = new JsonObject();
        textures.addProperty("all", RotationAssets.texture("pipe/" + name));
        JsonObject cube = parent(ResourceLocation.withDefaultNamespace("block/cube_all"));
        cube.add("textures", textures);
        GeneratedPack.addJson(files, model.withPrefix("models/"), cube);
        JsonObject variants = new JsonObject();
        variants.add("", RotationAssets.variant(model));
        CrucibleAssets.addBlock(files, pipeline, variants, model);
    }
}
