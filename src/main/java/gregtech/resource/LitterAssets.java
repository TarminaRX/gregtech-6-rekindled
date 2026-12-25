package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.block.litter.LayingDown;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Set;

/** Creates the models, names and tags of rocks and sticks on the ground, and what a magnifying glass says about them. */
final class LitterAssets {
    /** Sticks of these are no plain wood in the original. */
    private static final Set<String> SPECIAL_WOODS = Set.of("WoodTreated", "WoodPolished", "PetrifiedWood", "Livingwood", "Dreamwood",
            "Greatwood", "Silverwood", "Shimmerwood", "Ironwood", "Steeleaf", "Fireleaf", "Marshmallow");

    private static final Map<String, String> MESSAGES = Map.ofEntries(
            Map.entry("rock", "This is definitely a Rock"),
            Map.entry("rack", "This is definitely a Rack"),
            Map.entry("end", "There is definitely an End"),
            Map.entry("flint", "It's a Flint"),
            Map.entry("flintstones", "Flintstones, meet the Flintstones, they're the modern Stone Age family"),
            Map.entry("meteorite", "Looks like it fell from the Sky!"),
            Map.entry("debris", "Looks quite old and broken"),
            Map.entry("wood", "Looks like a nice piece of Wood"),
            Map.entry("glowing", "Glows a little"),
            Map.entry("consists_of", "This Rock consists out of %s"),
            Map.entry("bearing", "This Rock is bearing %s"));

    private LitterAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        MESSAGES.forEach((key, text) -> names.addProperty("message.gregtech.rock." + key, text));
        names.addProperty("tooltip.gregtech.indicates_occurrence", "Indicates occurence of %s");
        GTPlacedRocks.all().forEach(block -> {
            ResourceLocation id = block.getId();
            boolean isRock = id.getPath().endsWith("rock");
            names.addProperty(Util.makeDescriptionId("block", id), isRock ? "Rock" : "Stick");
            GeneratedPack.addJson(files, id.withPrefix("blockstates/"), JsonParser.parseString("""
                    { "variants": { "": { "model": "%s" } } }""".formatted(id.withPrefix("block/"))).getAsJsonObject());
            GeneratedPack.addJson(files, id.withPrefix("models/block/"), JsonParser.parseString("""
                    { "loader": "gregtech:litter", "render_type": "minecraft:solid", "textures": { "particle": "%s", "snow": "minecraft:block/snow" } }"""
                    .formatted(isRock ? "minecraft:block/stone" : "minecraft:block/oak_log")).getAsJsonObject());
        });
        GeneratedPack.addEnglishNames(files, names);
    }

    static void addTagsTo(Map<ResourceLocation, String> files) {
        JsonArray sticks = new JsonArray();
        for (Material material : MaterialCatalog.get().materials()) {
            if (!material.hasTag(MaterialTags.WOOD) || SPECIAL_WOODS.contains(material.name())) continue;
            ItemStack stick = MaterialItemLookup.stack("stick", material, 1);
            if (!stick.isEmpty()) sticks.add(BuiltInRegistries.ITEM.getKey(stick.getItem()).toString());
        }
        TagFiles.add(files, "tags/item/", LayingDown.STICKS.location(), sticks);
    }
}
