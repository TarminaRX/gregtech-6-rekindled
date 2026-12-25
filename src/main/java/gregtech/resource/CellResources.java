package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.tank.cell.CellItem;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTCells;
import gregtech.registry.GTDataComponents;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** Creates models, names, drops and tags of capsule cells. Extruders make them, and there is no other recipe. {@code gregtech.client} adds the fluid. */
final class CellResources {
    /** Two flat boxes make the round body, and the third is what looks out at the top and the bottom. */
    private static final List<ModelBox> SHAPE = List.of(new ModelBox(5, 1, 6, 11, 11, 10, ModelBox.ALL),
            new ModelBox(6, 1, 5, 10, 11, 11, ModelBox.ALL), new ModelBox(6, 0, 6, 10, 12, 10, ModelBox.ALL));
    private static final String TEXTURES = "block/machine/cell/";
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{"function": "minecraft:copy_components", "source": "block_entity", "include": ["%s"]}]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private CellResources() {}

    static void addAssetsTo(Map<ResourceLocation, String> files) {
        ResourceLocation normal = GregTech.id("block/cell");
        ResourceLocation glowing = GregTech.id("block/glowing_cell");
        GeneratedPack.addJson(files, normal.withPrefix("models/"), model(false));
        GeneratedPack.addJson(files, glowing.withPrefix("models/"), model(true));
        JsonObject names = new JsonObject();
        GTCells.byId().values().forEach(cell -> {
            ResourceLocation model = cell.get().material().hasTag(MaterialTags.GLOWING) ? glowing : normal;
            JsonObject variant = new JsonObject();
            variant.addProperty("model", model.toString());
            JsonObject variants = new JsonObject();
            variants.add("", variant);
            CrucibleAssets.addBlock(files, cell, variants, model);
            names.addProperty(cell.get().getDescriptionId(), cell.get().definition().displayName());
        });
        GeneratedPack.addEnglishNames(files, names);
    }

    /** The dark inside shows through a window in each side, as long as there is no fluid. */
    private static JsonObject model(boolean glows) {
        JsonArray elements = new JsonArray();
        for (ModelBox box : SHAPE) {
            ModelBox sides = new ModelBox(box.fromX(), box.fromY(), box.fromZ(), box.toX(), box.toY(), box.toZ(),
                    EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST));
            elements.add(sides.element(side -> "#insides", true, glows));
            elements.add(box.element(side -> side == Direction.UP ? "#top" : side == Direction.DOWN ? "#bottom" : "#sides", true, glows));
        }
        JsonObject textures = new JsonObject();
        for (String part : List.of("bottom", "top", "sides", "insides")) textures.addProperty(part, GregTech.id(TEXTURES + part).toString());
        textures.addProperty("particle", "#top");
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** Has to run after the other tags were created, because it adds to them. */
    static void addDataTo(Map<ResourceLocation, String> files) {
        JsonArray minedWithAxe = new JsonArray();
        JsonArray minedWithPickaxe = new JsonArray();
        GTCells.byId().values().forEach(cell -> {
            (cell.get().definition().harvestTool().equals("axe") ? minedWithAxe : minedWithPickaxe).add(cell.getId().toString());
            GeneratedPack.addJson(files, cell.getId().withPrefix("loot_table/blocks/"),
                    JsonParser.parseString(LOOT_TABLE.formatted(cell.getId(), GTDataComponents.STORED_FLUID.getId())).getAsJsonObject());
        });
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_AXE.location().withPrefix("tags/block/"), minedWithAxe);
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_PICKAXE.location().withPrefix("tags/block/"), minedWithPickaxe);
        MaterialItemTags.addForm(files, MaterialCatalog.get().form(CellItem.FORM), GTCells.byMaterial());
    }
}
