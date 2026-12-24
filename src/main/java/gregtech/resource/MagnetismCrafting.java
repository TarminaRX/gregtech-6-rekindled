package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.PolarizerRecipes;
import gregtech.registry.GTMachines;
import gregtech.registry.GTMaterialItems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Creates the recipes of magnets and of machines that run on magnetism. */
final class MagnetismCrafting {
    /** What the original calls "itemRedstone", as form and material. */
    private static final List<List<String>> REDSTONE = List.of(
            List.of("dust", "Redstone"), List.of("gem", "Redstone"), List.of("gemFlawless", "Redstone"), List.of("plateGem", "Redstone"),
            List.of("oreRaw", "Redstone"), List.of("dust", "Redstonia"), List.of("gem", "Redstonia"), List.of("plateGem", "Redstonia"));

    private MagnetismCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addTiers(files, "polarizer", "TwT", "PMP", "TdT");
        addTiers(files, "magnetic_separator", "TwT", "TdT", "PMP");
        // The first magnets are made by hand. Without them there would be no dynamo, and without a dynamo no polarizer.
        addMagnet(files, "stick", 4);
        addMagnet(files, "stickLong", 8);
    }

    private static void addTiers(Map<ResourceLocation, String> files, String machine, String... pattern) {
        for (DeferredBlock<BasicMachineBlock> tier : GTMachines.basicMachines(machine)) {
            String material = tier.get().definition().parameters().getString("gt.material");
            ShapedRecipe.add(files, tier.getId(), new ShapedRecipe(pattern)
                    .with('T', part("screw", material)).with('P', part("plate", material)).with('M', part("casingMachine", material))
                    .makes(tier.getId(), 1));
        }
    }

    private static void addMagnet(Map<ResourceLocation, String> files, String formName, int redstone) {
        MaterialForm form = MaterialCatalog.get().form(formName);
        JsonArray rods = new JsonArray();
        for (Material iron : PolarizerRecipes.anyIron()) rods.add(item(form, iron));
        JsonArray dusts = new JsonArray();
        for (List<String> kind : REDSTONE) dusts.add(item(MaterialCatalog.get().form(kind.getFirst()), MaterialCatalog.get().material(kind.getLast())));

        JsonElement[] ingredients = Collections.nCopies(redstone + 1, dusts).toArray(JsonElement[]::new);
        ingredients[0] = rods;
        ResourceLocation magnet = GTMaterialItems.find(form, MaterialCatalog.get().material("IronMagnetic")).orElseThrow().getId();
        ShapedRecipe.add(files, magnet.withSuffix("_from_redstone"), ShapedRecipe.shapeless(magnet, 1, ingredients));
    }

    private static JsonObject item(MaterialForm form, Material material) {
        return ShapedRecipe.materialItem(form, material)
                .orElseThrow(() -> new IllegalStateException("There is no " + form.name() + " of " + material.name()));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
