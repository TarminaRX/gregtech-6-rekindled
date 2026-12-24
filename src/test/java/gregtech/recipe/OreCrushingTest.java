package gregtech.recipe;

import gregtech.recipe.ReferenceRecipes.Entry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The exporter could not list these recipes, so the expected values are worked out by hand from RecipeMapHammer. */
@ExtendWith(EphemeralTestServerProvider.class)
class OreCrushingTest {

    @Test
    void crushesRawOre(MinecraftServer server) {
        assertRecipe(server, "oreRaw", "Copper", new Entry("crushed", "Copper", 1), 32);
    }

    @Test
    void someOresGiveMoreAndBecomeTheirMineral(MinecraftServer server) {
        // Ore multiplier 3 and tool quality 2: 32 * 3 * (2 + 1) ticks.
        assertRecipe(server, "oreRaw", "Iron", new Entry("crushed", "Hematite", 3), 288);
        // Ore multiplier 2 and tool quality 3: 32 * 2 * (3 + 1) ticks.
        assertRecipe(server, "oreRaw", "Tungsten", new Entry("crushed", "Scheelite", 2), 256);
    }

    @Test
    void vanillaOresCountAsOurs(MinecraftServer server) {
        MachineRecipe recipe = find(server, new ItemStack(Items.IRON_ORE, 2)).orElseThrow();
        assertEquals(new Entry("crushed", "Hematite", 3), Entry.of(recipe.outputs().getFirst().item()));
    }

    @Test
    void ignoresEverythingThatIsNotOre(MinecraftServer server) {
        assertEquals(Optional.empty(), find(server, new Entry("crushed", "Copper", 1).toStack()));
        assertEquals(Optional.empty(), find(server, new Entry("ingot", "Copper", 1).toStack()));
        assertEquals(Optional.empty(), find(server, ItemStack.EMPTY));
    }

    private static void assertRecipe(MinecraftServer server, String form, String material, Entry output, long duration) {
        MachineRecipe recipe = find(server, new Entry(form, material, 7).toStack()).orElseThrow();
        assertEquals(List.of(new Entry(form, material, 1)), recipe.inputs().stream().map(input -> Entry.of(input.item())).toList());
        assertEquals(List.of(output), recipe.outputs().stream().map(result -> Entry.of(result.item())).toList());
        assertEquals(16, recipe.energyPerTick());
        assertEquals(duration, recipe.duration());
    }

    private static Optional<MachineRecipe> find(MinecraftServer server, ItemStack input) {
        return HammerRecipes.HAMMER.find(server.overworld(), List.of(input));
    }
}
