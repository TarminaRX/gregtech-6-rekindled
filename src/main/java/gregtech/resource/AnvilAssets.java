package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.ResourceNames;
import gregtech.registry.GTAnvils;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates the block states and models of the anvils. They share one shape for each texture. */
public final class AnvilAssets {
    /** Corners of the parts of an anvil that faces north, in sixteenths of a block. Same as in the original. */
    private static final List<int[]> PARTS = List.of(
            new int[] {2, 0, 4, 14, 4, 12},
            new int[] {4, 4, 6, 12, 8, 10},
            new int[] {1, 8, 4, 15, 12, 12},
            new int[] {15, 8, 5, 16, 12, 11},
            new int[] {0, 9, 4, 1, 11, 12});

    private AnvilAssets() {}

    /** Where the texture for a material is, below {@code textures/} and without the file ending. */
    public static String texturePath(Material material) {
        return "block/material/" + ResourceNames.toSnakeCase(material.blockTextureSet()) + "/block_solid";
    }

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        GTAnvils.byType().forEach((type, block) -> {
            ResourceLocation model = GregTech.id("block/anvil/" + ResourceNames.toSnakeCase(type.material().blockTextureSet()));
            GeneratedPack.addJson(files, model.withPrefix("models/"), model(GregTech.id(texturePath(type.material()))));
            GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState(model));
            GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), childOf(model));
        });
        return files;
    }

    private static JsonObject childOf(ResourceLocation model) {
        JsonObject child = new JsonObject();
        child.addProperty("parent", model.toString());
        return child;
    }

    private static JsonObject blockState(ResourceLocation model) {
        JsonObject variants = new JsonObject();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            JsonObject variant = new JsonObject();
            variant.addProperty("model", model.toString());
            variant.addProperty("y", rotation(facing));
            variants.add("facing=" + facing.getName(), variant);
        }
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        return state;
    }

    /**
     * East and west look swapped, but the original really mirrors the anvil between the two axes: its thick end is
     * always on the side that {@code AnvilBlock} bends widely on.
     */
    private static int rotation(Direction facing) {
        return switch (facing) {
            case SOUTH -> 180;
            case EAST -> 270;
            case WEST -> 90;
            default -> 0;
        };
    }

    private static JsonObject model(ResourceLocation texture) {
        JsonObject textures = new JsonObject();
        textures.addProperty("all", texture.toString());
        textures.addProperty("particle", "#all");

        JsonArray elements = new JsonArray();
        PARTS.forEach(part -> elements.add(element(part)));

        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject element(int[] corners) {
        JsonObject faces = new JsonObject();
        for (Direction side : Direction.values()) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", "#all");
            face.addProperty("tintindex", 0);
            faces.add(side.getName(), face);
        }
        JsonObject element = new JsonObject();
        element.add("from", array(corners[0], corners[1], corners[2]));
        element.add("to", array(corners[3], corners[4], corners[5]));
        element.add("faces", faces);
        return element;
    }

    private static JsonArray array(int... values) {
        JsonArray array = new JsonArray();
        for (int value : values) array.add(value);
        return array;
    }
}
