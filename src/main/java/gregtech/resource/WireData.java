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
    private static final int GRID = 9;
    private static final int THICKEST = 16;
    /** Two of these are as thick as wires get. */
    private static final int THICKEST_PART = 8;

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

    private static void addRecipes(Map<ResourceLocation, String> files, Material material) {
        ResourceLocation single = id(wire(1), material);
        ShapedRecipe.add(files, single, new ShapedRecipe("Px").with('P', ingredient(form("plate"), material)).makes(single, 1));
        addBundles(files, material);
        // Taking a bundle apart always gives single wires. See docs/PARITY.md about the other ways of the original.
        for (int size = 2; size <= THICKEST; size++) {
            ShapedRecipe.add(files, single.withSuffix("_from_" + size + "x"),
                    ShapedRecipe.shapeless(single, size, ingredient(wire(size), material)));
        }
        for (int size = 1; size <= 2; size++) {
            MaterialForm cable = form("cableGt%02d".formatted(size));
            if (GTWires.find(cable, material).isEmpty()) continue;
            ResourceLocation id = id(cable, material);
            ShapedRecipe.add(files, id, ShapedRecipe.shapeless(id, 1, ingredient(wire(size), material),
                    ShapedRecipe.tag(MaterialItemTags.tagOf(form("plate"), "AnyRubber"))));
        }
    }

    /** From two to nine equal wires in the grid, if there is one that thick. */
    private static void addBundles(Map<ResourceLocation, String> files, Material material) {
        for (int part = 1; part <= THICKEST_PART; part++) {
            for (int count = 2; count <= GRID && part * count <= THICKEST; count++) {
                JsonObject[] parts = new JsonObject[count];
                for (int i = 0; i < count; i++) parts[i] = ingredient(wire(part), material);
                ResourceLocation bundle = id(wire(part * count), material);
                ShapedRecipe.add(files, bundle.withSuffix("_from_" + part + "x"), ShapedRecipe.shapeless(bundle, 1, parts));
            }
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
