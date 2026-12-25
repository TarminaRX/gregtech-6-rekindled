package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.drink.Drinks;
import gregtech.drink.Drinks.Container;
import gregtech.registry.GTBottles;
import gregtech.registry.GTWoodenBuckets;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;

/** Creates the models and names of bottles and wooden buckets, and what tooltips say about drinks. */
final class DrinkAssets {
    private DrinkAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        for (Container bottle : Drinks.bottles()) {
            DeferredItem<?> item = GTBottles.byId().get(bottle.id());
            if (item == null) continue;
            addPicture(files, item);
            names.addProperty(item.get().getDescriptionId(), bottle.displayName());
            if (!bottle.tooltip().isEmpty()) names.addProperty(item.get().getDescriptionId() + ".tooltip", bottle.tooltip());
        }
        GTWoodenBuckets.byId().values().forEach(bucket -> {
            addPicture(files, bucket);
            names.addProperty(bucket.get().getDescriptionId(), bucket.get().bucket().displayName());
            names.addProperty("tooltip.gregtech.wooden_bucket." + GTWoodenBuckets.contentName(bucket.get().bucket()), bucket.get().bucket().tooltip());
        });
        Drinks.all().stream().filter(drink -> !drink.comment().isEmpty())
                .forEach(drink -> names.addProperty("tooltip.gregtech.drink." + drink.fluid(), drink.comment()));
        names.addProperty("itemGroup.gregtech.bottles", "GregTech: Bottles");
        names.addProperty("tooltip.gregtech.drink.food", "Food: %s - Saturation: %s");
        names.addProperty("tooltip.gregtech.drink.explosive", "smells like explosives");
        names.addProperty("tooltip.gregtech.drink.rotten", "smells rotten");
        names.addProperty("tooltip.gregtech.drink.cures_zombies", "Can be used to cure weakened Zombie Villagers");
        names.addProperty("tooltip.gregtech.drink.loot", "Rightclick this on a Block to loot");
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addPicture(Map<ResourceLocation, String> files, DeferredItem<?> item) {
        GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
    }
}
