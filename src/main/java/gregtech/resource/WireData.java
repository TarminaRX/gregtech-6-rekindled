package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTWires;
import gregtech.registry.MaterialItemLookup;
import gregtech.wire.WireType;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Creates the drops, tags and recipes of wires and cables. */
final class WireData {
    private static final ResourceLocation MINED_WITH_WIRE_CUTTER = GregTech.id("machines/mined_with_wire_cutter");

    private WireData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        GTWires.byForm().forEach((form, wires) -> MaterialItemTags.addForm(files, form, wires));
        Map<ResourceLocation, JsonArray> blockTags = new HashMap<>();
        GTWires.wires().forEach(wire -> {
            WireType type = wire.get().type();
            if (!type.definition().harvestTool().equals("cutter")) {
                throw new IllegalStateException("No wire is picked up with " + type.definition().harvestTool());
            }
            GeneratedPack.addJson(files, wire.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(wire.getId()));
            addToTag(blockTags, MINED_WITH_WIRE_CUTTER, wire.getId());
            ToolLevels.tagOf(type.definition().harvestLevel()).ifPresent(level -> addToTag(blockTags, level.location(), wire.getId()));
        });
        blockTags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));
        // Superconductor exists in no other form, and nothing can be made of it.
        GTWires.byForm().get(wire(1)).keySet().stream()
                .filter(material -> MaterialItemLookup.find(form("plate"), material).isPresent())
                .forEach(material -> addRecipes(files, material));
    }

    /** Joining wires and taking them apart is up to {@link gregtech.recipe.pieces.PieceRules}. */
    private static void addRecipes(Map<ResourceLocation, String> files, Material material) {
        ResourceLocation single = id(wire(1), material);
        ShapedRecipe.add(files, single, new ShapedRecipe("Px").with('P', ingredient(form("plate"), material)).makes(single, 1));
        for (int size = 1; size <= 2; size++) {
            MaterialForm cable = form("cableGt%02d".formatted(size));
            if (GTWires.find(cable, material).isEmpty()) continue;
            ResourceLocation id = id(cable, material);
            ShapedRecipe.add(files, id, ShapedRecipe.shapeless(id, 1, ingredient(wire(size), material),
                    ShapedRecipe.tag(MaterialItemTags.tagOf(form("plate"), "AnyRubber"))));
        }
    }

    private static JsonObject ingredient(MaterialForm form, Material material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(form, material.name()));
    }

    private static ResourceLocation id(MaterialForm form, Material material) {
        return GregTech.id(ResourceNames.itemPath(form, material));
    }

    private static MaterialForm wire(int size) {
        return form("wireGt%02d".formatted(size));
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }

    private static void addToTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }
}
