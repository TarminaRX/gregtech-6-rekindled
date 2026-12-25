package gregtech.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class HammerRecipesTest {
    @Test
    void smashingMatchesTheOriginal(MinecraftServer server) {
        Set<Item> expectedInputs = new HashSet<>();
        int compared = 0;
        for (JsonObject recipe : ReferenceRecipes.fixed("hammer")) {
            JsonObject input = recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
            if (!input.get("item").getAsString().startsWith("minecraft:")) continue;
            compared++;
            ItemStack output = OriginalItems.stackFor(recipe.getAsJsonArray("outputs").get(0).getAsJsonObject()).orElseThrow();
            for (Item item : OriginalItems.itemsFor(input)) {
                MachineRecipe actual = HammerRecipes.HAMMER
                        .find(server.overworld(), List.of(new ItemStack(item, 3))).orElseThrow();
                assertTrue(ItemStack.matches(new ItemStack(item), actual.inputs().getFirst().item()));
                assertEquals(1, actual.outputs().size());
                assertTrue(ItemStack.matches(output, actual.outputs().getFirst().item()), recipe + " but was " + actual);
                assertEquals(recipe.getAsJsonArray("chances").get(0).getAsInt(), actual.outputs().getFirst().chance());
                assertEquals(recipe.get("eut").getAsLong(), actual.energyPerTick());
                assertEquals(recipe.get("duration").getAsLong(), actual.duration());
                expectedInputs.add(item);
            }
        }
        Growth.atLeast(34, compared, "hammer recipes");

        Set<Item> actualInputs = BuiltInRegistries.BLOCK.stream()
                .filter(block -> HammerRecipes.canSmash(block.defaultBlockState()))
                .map(Block::asItem)
                .collect(Collectors.toSet());
        assertEquals(expectedInputs, actualInputs);
    }

    @Test
    void theRestWaitsForItsItems(MinecraftServer server) {
        Map<String, Long> missing = ReferenceRecipes.fixed("hammer").stream()
                .map(recipe -> recipe.getAsJsonArray("inputs").get(0).getAsJsonObject().get("item").getAsString())
                .filter(item -> !item.startsWith("minecraft:"))
                .collect(Collectors.groupingBy(
                        item -> item.startsWith("gregtech:gt.stone.") ? "stones" : item, Collectors.counting()));
        // 17 stones with 16 variants each, and the modules that generate stone, basalt and blackstone.
        assertEquals(Map.of("stones", 17L * 16, "gregtech:gt.multiitem.randomtools", 3L), missing);
    }
}
