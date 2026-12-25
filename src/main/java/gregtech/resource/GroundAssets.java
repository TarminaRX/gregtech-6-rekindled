package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.block.ground.DyedGrassBlock;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.registry.GTFluids;
import gregtech.registry.GTGround;
import gregtech.registry.GTGround.Ground;
import gregtech.registry.GTWorldFluids;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and English names of the ground, of the fluids in it, and of their springs. */
final class GroundAssets {
    private GroundAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTGround.all().forEach(ground -> addGround(files, names, ground));
        GTGround.balls().values().forEach(ball -> {
            ResourceLocation id = ball.item().getId();
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("item/")));
            names.addProperty(Util.makeDescriptionId("item", id), ball.name());
            if (!ball.tooltip().isEmpty()) names.addProperty(Util.makeDescriptionId("item", id) + ".tooltip", ball.tooltip());
        });
        names.addProperty(DyedGrassBlock.TOOLTIP, "Does not spread, get eaten, change color nor need light");
        for (WorldFluidKind kind : WorldFluidKind.values()) addFluid(files, names, kind);
        GTWorldFluids.springs().forEach((fluid, block) -> addSpring(files, names, fluid, block.getId()));
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addGround(Map<ResourceLocation, String> files, JsonObject names, Ground ground) {
        ResourceLocation id = ground.block().getId();
        String texture = id.withPrefix("block/").toString();
        names.addProperty(Util.makeDescriptionId("block", id), ground.name());
        addBlock(files, id, ground.kind() != GTGround.Kind.GRASS ? """
                { "parent": "minecraft:block/cube_all", "textures": { "all": "%s" } }""".formatted(texture) : """
                { "parent": "minecraft:block/cube_bottom_top", "textures": { "top": "%1$s_top", "side": "%1$s_side", "bottom": "minecraft:block/dirt" } }"""
                .formatted(texture));
    }

    /** The game draws fluids itself, and only wants to know what their particles look like. */
    private static void addFluid(Map<ResourceLocation, String> files, JsonObject names, WorldFluidKind kind) {
        ResourceLocation id = GTWorldFluids.block(kind).getId();
        String picture = kind.isWaterlike() ? "minecraft:block/water_still" : FluidAssets.textureOf(kind.fluidName()).toString();
        names.addProperty(Util.makeDescriptionId("block", id), GTFluids.definition(kind.fluidName()).displayName());
        addJson(files, id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(id.withPrefix("block/")));
        addJson(files, id.withPrefix("models/block/"), """
                { "textures": { "particle": "%s" } }""".formatted(picture));
    }

    /** The fluid shines through holes in the bedrock. */
    private static void addSpring(Map<ResourceLocation, String> files, JsonObject names, String fluid, ResourceLocation id) {
        String picture = fluid.equals("lava") ? "minecraft:block/lava_still" : FluidAssets.textureOf(fluid).toString();
        names.addProperty(Util.makeDescriptionId("block", id), "Fluid Spring");
        addBlock(files, id, """
                {
                    "parent": "minecraft:block/block",
                    "render_type": "minecraft:cutout",
                    "textures": { "particle": "gregtech:block/fluid_spring", "fluid": "%s", "rock": "gregtech:block/fluid_spring" },
                    "elements": [%s, %s]
                }""".formatted(picture, cube("#fluid"), cube("#rock")));
    }

    private static String cube(String texture) {
        StringBuilder faces = new StringBuilder();
        for (String side : new String[] {"down", "up", "north", "south", "west", "east"}) {
            if (!faces.isEmpty()) faces.append(", ");
            faces.append("\"%1$s\": { \"texture\": \"%2$s\", \"cullface\": \"%1$s\" }".formatted(side, texture));
        }
        return "{ \"from\": [0, 0, 0], \"to\": [16, 16, 16], \"faces\": { " + faces + " } }";
    }

    private static void addBlock(Map<ResourceLocation, String> files, ResourceLocation id, String model) {
        String location = id.withPrefix("block/").toString();
        addJson(files, id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(location));
        addJson(files, id.withPrefix("models/item/"), """
                { "parent": "%s" }""".formatted(location));
        addJson(files, id.withPrefix("models/block/"), model);
    }

    private static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
