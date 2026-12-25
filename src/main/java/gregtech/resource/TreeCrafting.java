package gregtech.resource;

import com.google.gson.JsonElement;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.registry.GTWoods;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Creates the recipes that turn the logs of our own trees into planks and sticks, and give them more bark. */
final class TreeCrafting {
    static final ResourceLocation OAK_STAIRS = ResourceLocation.withDefaultNamespace("oak_stairs");

    private TreeCrafting() {}

    static void addTo(Map<ResourceLocation, String> files, TreeBlocks tree) {
        PlankCrafting planks = PlankCrafting.of(files, GTWoods.planksOf(tree));
        addWood(files, planks, tree.log().getId(), tree.bark().getId(), tree.beam().getId());
        planks.addAll(OAK_STAIRS, tree.type().material());
    }

    static void addWood(Map<ResourceLocation, String> files, PlankCrafting planks, ResourceLocation log, ResourceLocation bark, ResourceLocation beam) {
        planks.addPlanksFrom(log, "log", 2, 4);
        planks.addPlanksFrom(bark, "bark_log", 2, 4);
        planks.addPlanksFrom(beam, "beam", 3, 5);
        planks.addSticksFrom(log, "log", 2);
        planks.addSticksFrom(bark, "bark_log", 2);
        planks.addSticksFrom(beam, "beam", 3);
        // One pile of bark is enough for up to four logs, a small one for one.
        for (int logs = 1; logs <= 4; logs++) addBark(files, log, bark, logs, "dust", logs + "_logs");
        addBark(files, log, bark, 1, "dustSmall", "small_dust");
    }

    private static void addBark(Map<ResourceLocation, String> files, ResourceLocation log, ResourceLocation bark, int logs, String dust, String name) {
        JsonElement[] ingredients = Stream.concat(
                Stream.of(ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(dust), "Bark"))),
                IntStream.range(0, logs).mapToObj(i -> ShapedRecipe.item(log))).toArray(JsonElement[]::new);
        ShapedRecipe.add(files, bark.withSuffix("_from_" + name), ShapedRecipe.shapeless(bark, logs, ingredients));
    }
}
