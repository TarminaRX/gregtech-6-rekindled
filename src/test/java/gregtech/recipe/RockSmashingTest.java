package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Compares everything about rocks that a hammer and a chisel do. */
@ExtendWith(EphemeralTestServerProvider.class)
class RockSmashingTest {
    @Test
    void hammersSmashRocksLikeInTheOriginal(MinecraftServer server) {
        // Now all 309 are there.
        RecipeComparison comparison = RecipeComparison.of(HammerRecipes.HAMMER, RecipeComparison::shortName);
        assertEquals(309, comparison.assertSame());
        assertEquals(Map.of(), comparison.missing());

        Set<String> expected = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.fixed("hammer")) {
            JsonObject input = recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
            if (input.get("item").getAsString().startsWith("minecraft:")) continue;
            OldItems.find(input.get("item").getAsString(), input.get("meta").getAsInt()).forEach(item -> expected.add(item.toString()));
        }
        Set<String> actual = new HashSet<>();
        RockSmashing rocks = new RockSmashing();
        BuiltInRegistries.ITEM.stream().filter(item -> rocks.find(null, List.of(new ItemStack(item))).isPresent()).forEach(item -> actual.add(item.toString()));
        assertEquals(17 * 16 + 3, actual.size());
        assertEquals(expected, actual);
    }

    @Test
    void chiselsKnowBothRecipes(MinecraftServer server) {
        // "Any" stone of 1.7.10 was plain stone. Granite and the like came later, and have shapes of their own.
        assertEquals(2, ReferenceRecipes.fixed("chisel").size());
        assertEquals(List.of(Items.CHISELED_STONE_BRICKS, Items.CRACKED_STONE_BRICKS), Stream.of(Items.STONE, Items.STONE_BRICKS)
                .map(item -> ChiselRecipes.CHISEL.find(null, List.of(new ItemStack(item))).orElseThrow().outputs().getFirst().item().getItem()).toList());
        assertEquals(2, BuiltInRegistries.ITEM.stream().filter(item -> ChiselRecipes.CHISEL.find(null, List.of(new ItemStack(item))).isPresent()).count());
    }
}
