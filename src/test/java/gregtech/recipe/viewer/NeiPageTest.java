package gregtech.recipe.viewer;

import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeMapSettings;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Slots and text of a page against {@code NEI_RecipeMap}. */
@ExtendWith(EphemeralTestServerProvider.class)
class NeiPageTest {
    @Test
    void slotsAreWhereNeiPutThem(MinecraftServer server) {
        assertEquals(List.of(p(53, 25)), NeiLayout.itemInputs(settings(1, 1, 0, 0)));
        assertEquals(List.of(p(35, 25), p(53, 25)), NeiLayout.itemInputs(settings(2, 1, 0, 0)));
        assertEquals(List.of(p(53, 7)), NeiLayout.itemInputs(settings(1, 1, 7, 0)));
        assertEquals(List.of(p(35, 16), p(53, 16), p(35, 34), p(53, 34)), NeiLayout.itemInputs(settings(4, 1, 0, 0)));
        assertEquals(List.of(p(17, 7), p(35, 7), p(53, 7), p(35, 25), p(53, 25)), NeiLayout.itemInputs(settings(5, 1, 6, 0)));
        assertEquals(List.of(p(17, 7), p(35, 7), p(53, 7), p(17, 25), p(35, 25), p(53, 25), p(17, 43), p(35, 43), p(53, 43), p(35, 61), p(53, 61)),
                NeiLayout.itemInputs(settings(11, 1, 0, 0)));
        assertEquals(List.of(p(107, 16), p(125, 16), p(143, 16), p(107, 34), p(125, 34)), NeiLayout.itemOutputs(settings(1, 5, 0, 0)));
        assertEquals(12, NeiLayout.itemOutputs(settings(1, 12, 0, 0)).size());
        assertEquals(p(143, 61), NeiLayout.itemOutputs(settings(1, 12, 0, 0)).getLast());
        assertEquals(List.of(p(53, 63), p(35, 63), p(17, 63), p(53, 45)), NeiLayout.fluidInputs(settings(1, 1, 4, 0)));
        assertEquals(List.of(p(107, 63), p(125, 63), p(143, 63), p(107, 45)), NeiLayout.fluidOutputs(settings(1, 1, 0, 4)));
    }

    @Test
    void textIsNeis(MinecraftServer server) {
        ViewedMap compressor = ViewedMaps.named("gt.recipe.compressor").orElseThrow();
        assertEquals(List.of(new NeiText.Line(0, "Costs: 4096 GU"), new NeiText.Line(1, "Usage: 16 GU/t"), new NeiText.Line(2, "Tier: 16 GU"),
                new NeiText.Line(3, "Power: 1"), new NeiText.Line(4, "Time: 256 ticks")), NeiText.of(shown(compressor, 16, 256, 0)));
        ViewedMap burn = ViewedMaps.named("gt.recipe.fuels.burn").orElseThrow();
        // Fuels leave out the energy per tick.
        assertEquals(List.of(new NeiText.Line(0, "Gain: 24_000 GU"), new NeiText.Line(2, "Tier: 32 GU"), new NeiText.Line(3, "Power: 1"),
                new NeiText.Line(4, "Time: 750 ticks")), NeiText.of(shown(burn, -32, 750, 0)));
        ViewedMap fusion = ViewedMaps.named("gt.recipe.fusionreactor").orElseThrow();
        assertEquals(new NeiText.Line(5, "Start: 95_682_560 LU"), NeiText.of(shown(fusion, -8192, 730, 95_682_560)).getLast());
        assertEquals(new NeiText.Line(4, "Time: 30 mins"), NeiText.of(shown(compressor, 1, 36_000, 0)).getLast());
        assertEquals("-12_345", NeiText.number(-12_345));
        assertEquals("9999", NeiText.number(9999));
    }

    private static ShownRecipe shown(ViewedMap map, long perTick, long duration, long special) {
        return new ShownRecipe(map, new MachineRecipe(List.of(), List.of(), List.of(), List.of(), perTick, duration), special, List.of(), false);
    }

    private static NeiLayout.Position p(int x, int y) {
        return new NeiLayout.Position(x, y);
    }

    private static RecipeMapSettings settings(int inputs, int outputs, int fluidInputs, int fluidOutputs) {
        return new RecipeMapSettings("gt.recipe.test", "Test", inputs, outputs, fluidInputs, fluidOutputs, 0, 0, 0, "", 0, 1, Map.of());
    }
}
