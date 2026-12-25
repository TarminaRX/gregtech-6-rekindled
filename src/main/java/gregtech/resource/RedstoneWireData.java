package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTRedstoneWires;
import gregtech.wire.redstone.RedstoneWireType;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the drops, tags and recipes of wires for redstone. */
final class RedstoneWireData {
    private RedstoneWireData() {}

    /** Has to run after the tags of electric wires were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        GTRedstoneWires.wires().forEach(wire -> {
            ResourceLocation id = wire.getId();
            RedstoneWireType type = wire.get().type();
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), CasingData.dropsItself(id));
            add(files, "tags/block/", GregTech.id("machines/mined_with_wire_cutter"), id.toString());
            ToolLevels.tagOf(type.definition().harvestLevel()).ifPresent(level -> add(files, "tags/block/", level.location(), id.toString()));
            ResourceLocation tag = MaterialItemTags.tagOf(type.form(), type.material().name());
            add(files, "tags/item/", tag, id.toString());
            add(files, "tags/item/", MaterialItemTags.tagOf(type.form()), "#" + tag);
            addRecipe(files, id, type);
        });
    }

    /** Machines have their own rules for wires. */
    private static void addRecipe(Map<ResourceLocation, String> files, ResourceLocation id, RedstoneWireType type) {
        ShapedRecipe.add(files, id, type.insulated()
                ? ShapedRecipe.shapeless(id, 1, ingredient("wireGt01", type.material().name()), ingredient("plate", "AnyRubber"))
                : new ShapedRecipe("Px").with('P', ingredient("plate", type.material().name())).makesExactly(id, 1));
    }

    private static JsonObject ingredient(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static void add(Map<ResourceLocation, String> files, String folder, ResourceLocation tag, String entry) {
        JsonArray entries = new JsonArray();
        entries.add(entry);
        GeneratedPack.addToTag(files, tag.withPrefix(folder), entries);
    }
}
