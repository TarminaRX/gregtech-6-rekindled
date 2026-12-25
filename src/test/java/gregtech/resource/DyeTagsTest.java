package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(EphemeralTestServerProvider.class)
class DyeTagsTest {
    @Test
    void theSameMaterialsAreDyesAsInTheOriginal(MinecraftServer server) {
        for (DyeColor color : DyeColor.values()) {
            String name = "dye" + color.getName().replace("_", "");
            Set<Item> expected = new HashSet<>();
            for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz", entry -> entry.get("name").getAsString().equalsIgnoreCase(name))) {
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).map(item -> item.getAsJsonObject())
                        .filter(item -> item.get("item").getAsString().startsWith("gregtech:gt.meta."))
                        .forEach(item -> expected.add(MaterialItemLookup.stack(item.get("prefix").getAsString(),
                                MaterialCatalog.get().material(item.get("material").getAsString()), 1).getItem()));
            }
            // Bottles of dye, and whatever else has come since.
            for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz", entry -> entry.get("name").getAsString().equalsIgnoreCase(name))) {
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).map(item -> item.getAsJsonObject())
                        .filter(item -> item.get("item").getAsString().startsWith("gregtech:") && !item.get("item").getAsString().startsWith("gregtech:gt.meta."))
                        .forEach(item -> expected.addAll(OldItems.find(item.get("item").getAsString(), item.get("meta").getAsInt())));
            }
            Set<Item> actual = new HashSet<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(color.getTag()).forEach(item -> {
                if (item.getKey().location().getNamespace().equals("gregtech")) actual.add(item.value());
            });
            assertEquals(expected, actual, name);
        }
    }
}
