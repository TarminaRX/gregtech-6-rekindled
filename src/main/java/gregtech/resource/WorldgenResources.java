package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.config.GTConfig;
import gregtech.registry.GTFeatures;
import gregtech.worldgen.OreDimension;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.List;
import java.util.Map;

/** Adds the rocks and ores to the dimensions and takes out what they replace. */
final class WorldgenResources {
    /** Data packs can change this tag to get some of them back. */
    private static final ResourceLocation REMOVED_FEATURES = GregTech.id("replaced_vanilla_features");

    /**
     * The original stops coal, iron, gold, diamond, redstone, lapis and nether quartz, and its layers of rock replace
     * emeralds. Copper is new in vanilla and belongs to the same group. Ancient debris stays.
     */
    private static final List<ResourceKey<PlacedFeature>> VANILLA_ORES = List.of(
            OrePlacements.ORE_COAL_UPPER, OrePlacements.ORE_COAL_LOWER,
            OrePlacements.ORE_IRON_UPPER, OrePlacements.ORE_IRON_MIDDLE, OrePlacements.ORE_IRON_SMALL,
            OrePlacements.ORE_GOLD, OrePlacements.ORE_GOLD_LOWER, OrePlacements.ORE_GOLD_EXTRA,
            OrePlacements.ORE_GOLD_NETHER, OrePlacements.ORE_GOLD_DELTAS,
            OrePlacements.ORE_DIAMOND, OrePlacements.ORE_DIAMOND_MEDIUM,
            OrePlacements.ORE_DIAMOND_LARGE, OrePlacements.ORE_DIAMOND_BURIED,
            OrePlacements.ORE_REDSTONE, OrePlacements.ORE_REDSTONE_LOWER,
            OrePlacements.ORE_LAPIS, OrePlacements.ORE_LAPIS_BURIED,
            OrePlacements.ORE_QUARTZ_NETHER, OrePlacements.ORE_QUARTZ_DELTAS,
            OrePlacements.ORE_EMERALD, OrePlacements.ORE_COPPER, OrePlacements.ORE_COPPER_LARGE);

    /**
     * New since 1.7.10. They would take up about a quarter of the ground, and with it the ores of the layers. The
     * original has layers of these rocks instead.
     */
    private static final List<ResourceKey<PlacedFeature>> VANILLA_ROCKS = List.of(
            OrePlacements.ORE_GRANITE_UPPER, OrePlacements.ORE_GRANITE_LOWER,
            OrePlacements.ORE_DIORITE_UPPER, OrePlacements.ORE_DIORITE_LOWER,
            OrePlacements.ORE_ANDESITE_UPPER, OrePlacements.ORE_ANDESITE_LOWER);

    /** The original stops vanilla's lakes in the overworld. Of those, only the lava lakes are left today. */
    private static final List<ResourceKey<PlacedFeature>> VANILLA_LAKES = List.of(
            MiscOverworldPlacements.LAKE_LAVA_UNDERGROUND, MiscOverworldPlacements.LAKE_LAVA_SURFACE);

    private WorldgenResources() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (OreDimension dimension : OreDimension.values()) addOres(files, dimension);

        JsonArray removed = new JsonArray();
        if (GTConfig.Startup.DISABLE_VANILLA_ORES.get()) VANILLA_ORES.forEach(feature -> removed.add(feature.location().toString()));
        VANILLA_ROCKS.forEach(feature -> removed.add(feature.location().toString()));
        if (GTConfig.Startup.DISABLE_VANILLA_LAKES.get()) VANILLA_LAKES.forEach(feature -> removed.add(feature.location().toString()));
        TagFiles.add(files, "tags/worldgen/placed_feature/", REMOVED_FEATURES, removed);
        for (OreDimension dimension : List.of(OreDimension.OVERWORLD, OreDimension.NETHER)) {
            addJson(files, "neoforge/biome_modifier/remove_vanilla_features_" + dimension.getSerializedName(), """
                    {
                        "type": "neoforge:remove_features",
                        "biomes": "#minecraft:is_%s",
                        "features": "#%s"
                    }""".formatted(dimension.getSerializedName(), REMOVED_FEATURES));
        }
    }

    private static void addOres(Map<ResourceLocation, String> files, OreDimension dimension) {
        ResourceLocation id = GregTech.id("ores_" + dimension.getSerializedName());
        addJson(files, "worldgen/configured_feature/" + id.getPath(), """
                { "type": "%s", "config": { "dimension": "%s" } }"""
                .formatted(GTFeatures.ORES.getId(), dimension.getSerializedName()));
        // Without any placement rules it runs once in every chunk.
        addJson(files, "worldgen/placed_feature/" + id.getPath(), """
                { "feature": "%s", "placement": [] }""".formatted(id));
        // The last step, because vanilla features only accept vanilla stone.
        addJson(files, "neoforge/biome_modifier/add_" + id.getPath(), """
                {
                    "type": "neoforge:add_features",
                    "biomes": "#minecraft:is_%s",
                    "features": "%s",
                    "step": "top_layer_modification"
                }""".formatted(dimension.getSerializedName(), id));
    }

    private static void addJson(Map<ResourceLocation, String> files, String path, String json) {
        GeneratedPack.addJson(files, GregTech.id(path), JsonParser.parseString(json).getAsJsonObject());
    }
}
