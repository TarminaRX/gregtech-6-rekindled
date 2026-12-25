package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTBees;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;

import java.util.Map;

/** Creates the recipes of both bumbliaries. */
final class BeeCrafting {
    /** Nine kinds of buckets full of honey, every hundredth number. */
    private static final int FIRST_HONEY_BUCKET = 2008;
    private static final int LAST_HONEY_BUCKET = 2808;
    private static final int KINDS_OF_BUCKETS = 100;

    private BeeCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        ResourceLocation simple = GTBees.BUMBLIARY.getId();
        ShapedRecipe.add(files, simple, new ShapedRecipe("PPP", "PBP", "TdT").with('P', part("plate", "WoodTreated"))
                .with('B', ShapedRecipe.item(GTBees.HIVE.getId())).with('T', part("screw", MaterialGroup.IRON_OR_STEEL.originalName())).makesExactly(simple, 1));
        JsonArray honey = bucketsOfHoney();
        if (honey.isEmpty()) return;
        ResourceLocation advanced = GTBees.ADVANCED_BUMBLIARY.getId();
        ShapedRecipe.add(files, advanced, new ShapedRecipe("PRP", "HBH", "PCP").with('P', part("plate", "StainlessSteel"))
                .with('B', ShapedRecipe.item(simple)).with('C', ShapedRecipe.tag(Tags.Items.CHESTS_WOODEN.location()))
                .with('R', ShapedRecipe.tag(GTBees.CROSSBRED_COMBS.location())).with('H', honey).makesExactly(advanced, 1));
    }

    private static JsonArray bucketsOfHoney() {
        JsonArray buckets = new JsonArray();
        for (int number = FIRST_HONEY_BUCKET; number <= LAST_HONEY_BUCKET; number += KINDS_OF_BUCKETS) {
            OldItems.find(OldItems.SMALL_THINGS, number).forEach(bucket -> buckets.add(ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(bucket))));
        }
        return buckets;
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
