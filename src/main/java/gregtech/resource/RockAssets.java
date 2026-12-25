package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSlabs;
import gregtech.registry.GTStoneGenerators;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;

/** Creates the block states, models and English names of the rocks, and of what generates them. */
final class RockAssets {
    private RockAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        englishNames.addProperty(GTRocks.TAB_TITLE, "Rocks");
        GTRocks.rocks().forEach((rock, shapes) -> shapes.forEach((shape, block) ->
                addBlock(files, englishNames, block, shape.englishName(rock.englishName()))));
        GTRocks.rockOres().forEach((type, block) -> addBlock(files, englishNames, block, type.englishName()));
        TreeAssets slabs = new TreeAssets(files);
        GTSlabs.rocks().forEach((rock, shapes) -> shapes.forEach((shape, slab) -> slabs.addSlab(slab.getId(),
                GregTech.id("block/" + rock.blockPath(shape)).toString(), shape.englishName(rock.englishName()) + " Slab")));
        slabs.finish();

        addModule(files, englishNames, GTStoneGenerators.STONE, "Stone", "Generates Stone for Recipes, also known as a Cobble Generator");
        addModule(files, englishNames, GTStoneGenerators.BASALT, "Basalt", "Generates Basalt for Recipes");
        addModule(files, englishNames, GTStoneGenerators.BLACKSTONE, "Blackstone", "Generates Blackstone for Recipes");
        englishNames.addProperty("tooltip.gregtech.rock.mushrooms", "Mushrooms can spread to this rough Stone");
        englishNames.addProperty("tooltip.gregtech.rock.no_mushrooms", "Mushrooms cant spread to smooth Stones!");
        englishNames.addProperty("tooltip.gregtech.rock.bone_meal", "Use Bonemeal or similar to spread the Moss");
        englishNames.addProperty("tooltip.gregtech.rock.slippery", "Slippery when near an Abyss (Ideal for Mob Farms)");
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    private static void addModule(
            Map<ResourceLocation, String> files, JsonObject englishNames, DeferredItem<?> module, String rock, String tooltip) {
        ResourceLocation id = module.getId();
        String key = Util.makeDescriptionId("item", id);
        englishNames.addProperty(key, rock + " Generator Module");
        englishNames.addProperty(key + ".tooltip", tooltip);
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("item/")));
    }

    private static void addBlock(
            Map<ResourceLocation, String> files, JsonObject englishNames, DeferredBlock<?> block, String englishName) {
        ResourceLocation id = block.getId();
        String model = id.withPrefix("block/").toString();
        englishNames.addProperty(Util.makeDescriptionId("block", id), englishName);
        addJson(files, id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(model));
        addJson(files, id.withPrefix("models/item/"), """
                { "parent": "%s" }""".formatted(model));
        addJson(files, id.withPrefix("models/block/"), """
                { "parent": "minecraft:block/cube_all", "textures": { "all": "%s" } }""".formatted(model));
    }

    private static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
