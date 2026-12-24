package gregtech.machine.basic;

import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Latex sets by itself: 16 of it become a nugget of rubber in 256 ticks. */
@ExtendWith(EphemeralTestServerProvider.class)
class CoagulatorTest {
    private static final int TICKS = 256;
    private static final int LATEX = 16;

    @Test
    void latexSetsWithoutAnyPower(MinecraftServer server) {
        TestSite.on(server, site -> {
            // It would drop the rubber into open air below.
            site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            BasicMachineBlockEntity coagulator = site.place(site.center(), "coagulator", BasicMachineBlockEntity.class);
            for (Direction side : Direction.values()) {
                assertNull(site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), side), "It takes nothing but time");
            }
            IFluidHandler top = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.UP);
            assertEquals(0, top.fill(new FluidStack(GTFluids.get("water"), LATEX), FluidAction.EXECUTE));
            assertEquals(2 * LATEX + 5, top.fill(new FluidStack(GTFluids.get("latex"), 2 * LATEX + 5), FluidAction.EXECUTE));

            // The first tick already counts, and takes the latex.
            site.tick(1, coagulator);
            assertEquals(MachineActivity.ACTIVE, coagulator.activity());
            assertEquals(LATEX + 5, latexIn(coagulator));
            site.tick(TICKS - 2, coagulator);
            assertEquals(0, rubberIn(coagulator));
            site.tick(1, coagulator);
            assertEquals(1, rubberIn(coagulator));

            // Then comes the next one, right away.
            site.tick(1, coagulator);
            assertEquals(5, latexIn(coagulator));
            site.tick(TICKS - 2, coagulator);
            assertEquals(1, rubberIn(coagulator));
            site.tick(1, coagulator);
            assertEquals(2, rubberIn(coagulator));

            // 5 are not enough for another one.
            site.tick(2 * TICKS, coagulator);
            assertEquals(2, rubberIn(coagulator));
            assertEquals(5, latexIn(coagulator));
        });
    }

    private static int latexIn(BasicMachineBlockEntity machine) {
        return machine.tanks().inputContents().getFirst().getAmount();
    }

    private static int rubberIn(BasicMachineBlockEntity machine) {
        ItemStack output = machine.inventory().getStackInSlot(0);
        ItemStack nugget = MaterialItemLookup.stack("nugget", MaterialCatalog.get().material("Rubber"), 1);
        assertTrue(output.isEmpty() || ItemStack.isSameItemSameComponents(nugget, output));
        return output.getCount();
    }
}
