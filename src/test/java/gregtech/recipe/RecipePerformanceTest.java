package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTSelectorTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines look for recipes in many ticks, so finding one must not depend on how many there are. Limits are generous. */
@ExtendWith(EphemeralTestServerProvider.class)
class RecipePerformanceTest {
    private static final int ROUNDS = 5;
    private static final long NANOSECONDS_PER_SEARCH = 20_000;
    private static final long MILLISECONDS_PER_FILE = 2_000;

    @Test
    void searchingIsFast(MinecraftServer server) {
        List<ItemStack> items = BuiltInRegistries.ITEM.stream().map(item -> new ItemStack(item, 64)).toList();
        for (RecipeMap map : List.of(CrusherRecipes.CRUSHER, SifterRecipes.SIFTER, SqueezerRecipes.SQUEEZER,
                CompressorRecipes.COMPRESSOR, PressRecipes.PRESS)) {
            // A press with a selector tag in it has the most recipes to choose from.
            ItemStack other = new ItemStack(GTSelectorTags.all().get(1).get());
            int slots = map.settings().inputSlots();
            long best = Long.MAX_VALUE;
            for (int round = 0; round < ROUNDS; round++) {
                long start = System.nanoTime();
                for (ItemStack item : items) {
                    List<ItemStack> inputs = slots == 1 ? List.of(item) : List.of(item, other, ItemStack.EMPTY);
                    map.find(null, new MachineInputs(inputs, List.of()));
                }
                best = Math.min(best, (System.nanoTime() - start) / items.size());
            }
            assertTrue(best < NANOSECONDS_PER_SEARCH, map.name() + " takes " + best + " ns");
        }
    }

    @Test
    void readingAtStartupIsFast(MinecraftServer server) {
        for (String map : List.of("compressor", "crusher", "press", "sifter", "squeezer")) {
            ExportedRecipes recipes = ExportedRecipes.of("gt.recipe." + map);
            long start = System.nanoTime();
            recipes.prepare();
            long milliseconds = (System.nanoTime() - start) / 1_000_000;
            assertTrue(milliseconds < MILLISECONDS_PER_FILE, map + " takes " + milliseconds + " ms");
        }
    }
}
