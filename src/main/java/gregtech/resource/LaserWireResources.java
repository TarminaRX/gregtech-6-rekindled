package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTLaserWire;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;

/** Creates the model, name, drop, tags and recipe of laser wire. It draws itself like a pipe, and nothing colours it. */
final class LaserWireResources {
    /** What the original calls "itemRedstone", as form and material. */
    private static final List<List<String>> REDSTONE = List.of(
            List.of("dust", "Redstone"), List.of("gem", "Redstone"), List.of("gemFlawless", "Redstone"), List.of("plateGem", "Redstone"),
            List.of("oreRaw", "Redstone"), List.of("dust", "Redstonia"), List.of("gem", "Redstonia"), List.of("plateGem", "Redstonia"));

    private LaserWireResources() {}

    static void addAssetsTo(Map<ResourceLocation, String> files) {
        ResourceLocation id = GTLaserWire.WIRE.getId();
        ResourceLocation model = id.withPrefix("block/");
        GeneratedPack.addJson(files, model.withPrefix("models/"), JsonParser.parseString("""
                {
                  "parent": "minecraft:block/block",
                  "loader": "gregtech:pipe",
                  "render_type": "minecraft:solid",
                  "diameter": %d,
                  "glowing": false,
                  "textures": {"side": "%s", "open_end": "#side", "particle": "#side"}
                }""".formatted(GTLaserWire.WIRE.get().diameter(), GregTech.id("block/machine/laser_fiber_wire"))).getAsJsonObject());
        JsonObject variants = JsonParser.parseString("""
                {"": {"model": "%s"}}""".formatted(model)).getAsJsonObject();
        CrucibleAssets.addBlock(files, GTLaserWire.WIRE, variants, model);
        JsonObject names = new JsonObject();
        names.addProperty(GTLaserWire.WIRE.get().getDescriptionId(), GTLaserWire.WIRE.get().definition().displayName());
        GeneratedPack.addEnglishNames(files, names);
    }

    /** Has to run after the other tags were created, because it adds to them. */
    static void addDataTo(Map<ResourceLocation, String> files) {
        ResourceLocation id = GTLaserWire.WIRE.getId();
        GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), CasingData.dropsItself(id));
        addToTag(files, GregTech.id("machines/mined_with_wire_cutter"), id);
        ToolLevels.tagOf(GTLaserWire.WIRE.get().definition().harvestLevel()).ifPresent(level -> addToTag(files, level.location(), id));
        addCraftingTo(files);
    }

    private static void addToTag(Map<ResourceLocation, String> files, ResourceLocation tag, ResourceLocation block) {
        JsonArray blocks = new JsonArray();
        blocks.add(block.toString());
        TagFiles.add(files, "tags/block/", tag, blocks);
    }

    static void addCraftingTo(Map<ResourceLocation, String> files) {
        MaterialCatalog catalog = MaterialCatalog.get();
        JsonArray redstone = new JsonArray();
        for (List<String> kind : REDSTONE) {
            ShapedRecipe.materialItem(catalog.form(kind.getFirst()), catalog.material(kind.getLast())).ifPresent(redstone::add);
        }
        ResourceLocation id = GTLaserWire.WIRE.getId();
        ShapedRecipe.add(files, id, new ShapedRecipe("PGR", "DxD", "RGP").with('P', ShapedRecipe.tag(MaterialItemTags.tagOf(catalog.form("plate"), "Silver")))
                .with('G', ShapedRecipe.tag(Tags.Items.GLASS_BLOCKS_COLORLESS.location())).with('R', redstone)
                .with('D', ShapedRecipe.tag(MaterialItemTags.tagOf(catalog.form("gem"), "AnyDiamond"))).makesExactly(id, 1));
    }
}
