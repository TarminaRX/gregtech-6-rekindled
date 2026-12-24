package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.mortar.MortarType;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTClayware;
import gregtech.registry.GTMortars;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the drops, recipes and mining tag of the mortars. */
final class MortarData {
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": "%s"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private MortarData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonArray blocks = new JsonArray();
        for (MortarType type : MortarType.values()) {
            ResourceLocation id = GTMortars.get(type).getId();
            blocks.add(id.toString());
            GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"),
                    JsonParser.parseString(LOOT_TABLE.formatted(id)).getAsJsonObject());
            ShapedRecipe.add(files, id, new ShapedRecipe("P", "B")
                    .with('P', pestle(type))
                    .with('B', ShapedRecipe.item(GTClayware.CERAMIC_BOWL.getId()))
                    .makes(id, 1));
        }
        // The files in data/*/tags/block connect this to the tools.
        GeneratedPack.addToTag(files, GregTech.id("tags/block/mortars"), blocks);
    }

    /** The groups "any iron or steel" and so on are files in {@code data/c/tags/item}. */
    private static JsonObject pestle(MortarType type) {
        return switch (type) {
            case STEEL -> part("ingot", "AnyIronOrSteel");
            case NETHERITE -> part("ingot", "Netherite");
            case SAPPHIRE -> part("gem", "AnySapphire");
            case DIAMOND -> part("gem", "AnyDiamond");
            case AMETHYST -> part("gem", "AnyAmethyst");
        };
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
