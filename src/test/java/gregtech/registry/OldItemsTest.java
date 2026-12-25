package gregtech.registry;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.recipe.ReferenceRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(EphemeralTestServerProvider.class)
class OldItemsTest {
    private static final List<String> MAPS = List.of("smelter", "melter", "extruder", "drying", "roaster", "distillery",
            "fermenter", "crystallisationcrucible", "laminator", "steamcracking", "catalyticcracking");

    @Test
    void knowsEveryVanillaItemInTheRecipes(MinecraftServer server) {
        Set<String> unknown = new TreeSet<>();
        for (String map : MAPS) {
            for (JsonElement recipe : ReferenceRecipes.read("recipes/gt.recipe." + map + ".json.gz").getAsJsonObject().getAsJsonArray("recipes")) {
                for (String side : List.of("inputs", "outputs")) check(recipe.getAsJsonObject().getAsJsonArray(side), unknown);
            }
        }
        // Only blocks that no longer have an item: double slabs, and a furnace while it burns.
        unknown.removeIf(name -> name.startsWith("minecraft:double_stone_slab:"));
        assertEquals(Set.of("minecraft:lit_furnace:" + OldItems.ANY_META), unknown);
    }

    private static void check(JsonArray stacks, Set<String> unknown) {
        for (JsonElement element : stacks) {
            if (element.isJsonNull()) continue;
            JsonObject stack = element.getAsJsonObject();
            String name = stack.get("item").getAsString();
            int meta = stack.get("meta").getAsInt();
            if (name.startsWith("minecraft:") && OldItems.find(name, meta).isEmpty()) unknown.add(name + ":" + meta);
        }
    }

    @Test
    void newNamesStandForTheSameThings(MinecraftServer server) {
        assertEquals(Set.of(Items.MELON), OldItems.find("minecraft:melon_block", OldItems.ANY_META));
        assertEquals(Set.of(Items.MELON_SLICE), OldItems.find("minecraft:melon", OldItems.ANY_META));
        assertEquals(Set.of(Items.COCOA_BEANS), OldItems.find("minecraft:dye", 3));
        assertEquals(Set.of(GTFood.food(0).get()), OldItems.find("gregtech:gt.multiitem.food", 0));
    }
}
