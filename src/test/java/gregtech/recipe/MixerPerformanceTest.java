package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** A mixer has more recipes, slots and tanks than any other machine. Limits are generous. */
@ExtendWith(EphemeralTestServerProvider.class)
class MixerPerformanceTest {
    private static final int SEARCHES = 5_000;
    private static final int ROUNDS = 5;
    /** Only counts the time of this thread, so that other work on the same computer matters less. */
    private static final ThreadMXBean CLOCK = ManagementFactory.getThreadMXBean();
    private static final long NANOSECONDS_PER_SEARCH = 50_000;
    private static final long MILLISECONDS_TO_READ = 3_000;

    @Test
    void searchingIsFast(MinecraftServer server) {
        List<FluidStack> tanks = fluids("water", "ic2distilledwater", "spectral_dew", "seedoil", "chlorine", "glue");
        measure("one dust", new MachineInputs(dusts("Concrete"), fluids("water")));
        measure("foam", new MachineInputs(dusts("Stone", "Sand", "Clay"), fluids("water")));
        measure("full, but for nothing", new MachineInputs(dusts("Iron", "Gold", "Tin", "Silver", "Lead", "Zinc"), tanks));
        measure("full of ingredients", new MachineInputs(dusts("Concrete", "Stone", "Sand", "Quartzite", "Clay", "Ashes"), tanks));
    }

    private static void measure(String what, MachineInputs inputs) {
        long first = time(inputs, false);
        long again = time(inputs, true);
        GregTech.LOGGER.info("Mixer, {}: {} ns, and {} ns with the recipe of last time", what, first, again);
        assertTrue(first < NANOSECONDS_PER_SEARCH, what + " takes " + first + " ns");
        assertTrue(again < NANOSECONDS_PER_SEARCH, what + " takes " + again + " ns");
    }

    private static long time(MachineInputs inputs, boolean remembers) {
        long best = Long.MAX_VALUE;
        for (int round = 0; round < ROUNDS; round++) {
            RecipeMemory memory = new RecipeMemory();
            long start = CLOCK.getCurrentThreadCpuTime();
            for (int i = 0; i < SEARCHES; i++) MixerRecipes.MIXER.find(null, inputs, remembers ? memory : new RecipeMemory());
            best = Math.min(best, (CLOCK.getCurrentThreadCpuTime() - start) / SEARCHES);
        }
        return best;
    }

    @Test
    void readingAtStartupIsFast(MinecraftServer server) {
        long start = System.nanoTime();
        ExportedRecipes rest = MixerRecipes.exported();
        rest.prepare();
        long milliseconds = (System.nanoTime() - start) / 1_000_000;
        GregTech.LOGGER.info("Reading the {} recipes of a mixer that follow no rule took {} ms", rest.recipes().size(), milliseconds);
        assertTrue(milliseconds < MILLISECONDS_TO_READ, milliseconds + " ms");
        assertTrue(new IndexedRecipes(rest.recipes()).longestSearch() <= 32);
        // As a list, foam and concrete would take ten times as long and 30 MB.
        assertTrue(rest.recipes().size() < 3_000);
    }

    private static List<ItemStack> dusts(String... materials) {
        return Stream.of(materials).map(material -> MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), 64)).toList();
    }

    private static List<FluidStack> fluids(String... names) {
        return Stream.of(names).map(name -> new FluidStack(GTFluids.get(name), 4000)).toList();
    }
}
