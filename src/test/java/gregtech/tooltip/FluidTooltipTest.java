package gregtech.tooltip;

import gregtech.GregTech;
import gregtech.fluid.FluidDefinition;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialOrigins;
import gregtech.recipe.Growth;
import gregtech.registry.GTFluids;
import gregtech.tooltip.OriginalTooltips.Tooltip;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The fluid display says what the original's said, with F3+H on, for a bucket and for the fluid as such. */
@ExtendWith(EphemeralTestServerProvider.class)
class FluidTooltipTest {
    @Test
    void fluidsSayWhatTheOriginalSaid(MinecraftServer server) {
        List<String> differences = new ArrayList<>();
        int same = 0, missing = 0;
        for (Tooltip original : OriginalTooltips.all()) {
            if (!original.kind().equals("fluid")) continue;
            FluidDefinition definition = GTFluids.definition(original.name());
            boolean materialMissing = MaterialOrigins.worthOf(original.name())
                    .filter(worth -> MaterialCatalog.get().find(worth.material()).isEmpty()).isPresent();
            if (definition == null || materialMissing) {
                missing++;
                continue;
            }
            Fluid fluid = GTFluids.get(original.name());
            List<String> actual = FluidTooltip.lines(fluid, definition, original.amount(), true).stream().map(Legacy::of).toList();
            if (actual.equals(original.lines())) same++;
            else differences.add(original.name() + " " + original.amount() + "\n  original: " + original.lines() + "\n  port:     " + actual);
        }
        GregTech.LOGGER.info("Fluid tooltips: {} same, {} differ, {} not in the port", same, differences.size(), missing);
        assertEquals(List.of(), differences.stream().limit(20).toList(), differences.size() + " differ");
        Growth.atLeast(1_366, same, "fluid tooltips like the original's");
    }
}
