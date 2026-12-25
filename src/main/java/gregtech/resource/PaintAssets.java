package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.registry.GTPaint;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/** Creates the models and names of cans of paint. Paint itself has no pictures, see {@code PaintRendering}. */
final class PaintAssets {
    private PaintAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTPaint.cans().values().forEach(can -> addModel(files, can.getId()));
        for (DyeColor color : DyeColor.values()) {
            String name = Arrays.stream(color.getName().split("_")).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).collect(Collectors.joining(" "));
            addNames(names, GTPaint.can(color).getDescriptionId(), "Spray Paint (" + name + ")", "Can Color things in " + name);
        }
        addNames(names, Util.makeDescriptionId("item", GTPaint.REMOVER.getId()), "Paint Removal Spray", "Can Decolor things");
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addNames(JsonObject names, String key, String name, String tooltip) {
        names.addProperty(key, name);
        names.addProperty(key + ".tooltip", tooltip);
    }

    /** A used can looks different. */
    private static void addModel(Map<ResourceLocation, String> files, ResourceLocation id) {
        ResourceLocation used = id.withPath(path -> "item/" + path + "_used");
        GeneratedPack.addJson(files, used.withPrefix("models/"), GeneratedPack.flatItemModel(used));
        JsonObject model = GeneratedPack.flatItemModel(id.withPrefix("item/"));
        model.add("overrides", JsonParser.parseString("""
                [{ "predicate": { "gregtech:used": 1 }, "model": "%s" }]""".formatted(used)));
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), model);
    }
}
