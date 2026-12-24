package gregtech.machine.basic;

import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.machine.processing.MachineProcess;
import gregtech.machine.processing.ProcessSettings;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A machine that runs on nothing but time: one unit each tick, for free. */
@ExtendWith(EphemeralTestServerProvider.class)
class BathTest {
    private static final int PLATE_TICKS = 144;
    private static final int ZINC_PER_PLATE = 16;

    /** Plates come from a chest on the left and zinc from a drum on top. The results go into a chest on the right. */
    @Test
    void galvanizesSteelWithoutAnyEnergy(MinecraftServer server) {
        TestSite.on(server, site -> {
            ChestBlockEntity source = chest(site, site.center().east());
            ChestBlockEntity target = chest(site, site.center().west());
            site.place(site.center().above(), "drum/stainless_steel", BarrelBlockEntity.class);
            IFluidHandler drum = tank(site, site.center().above(), null);
            assertEquals(100, drum.fill(fluid("molten.zinc", 100), FluidAction.EXECUTE));
            source.setItem(0, stack("plate", "Steel", 3));
            BasicMachineBlockEntity bath = site.place(site.center(), "bath", BasicMachineBlockEntity.class);
            for (Direction side : Direction.values()) {
                assertNull(site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), side), "Nothing can power it");
            }

            for (int tick = 1; tick <= 3 * PLATE_TICKS; tick++) {
                site.tick(1, bath);
                int started = (tick - 1) / PLATE_TICKS + 1;
                assertEquals(tick / PLATE_TICKS, target.getItem(0).getCount(), "Results after tick " + tick);
                assertEquals(3 - started, bath.inventory().getStackInSlot(0).getCount(), "Plates left after tick " + tick);
                assertEquals(100 - started * ZINC_PER_PLATE, bath.tanks().inputContents().getFirst().getAmount(), "Zinc left after tick " + tick);
                assertEquals(MachineActivity.ACTIVE, bath.activity());
            }
            assertTrue(ItemStack.matches(stack("plate", "SteelGalvanized", 3), target.getItem(0)));
            assertTrue(source.isEmpty());
            assertEquals(0, drum.getFluidInTank(0).getAmount());

            // It goes on waiting, and time that has passed meanwhile does not count.
            site.tick(100, bath);
            assertEquals(MachineActivity.RUNNING, bath.activity());
            bath.inventory().setStackInSlot(0, stack("plate", "Steel", 1));
            site.tick(PLATE_TICKS - 1, bath);
            assertEquals(3, target.getItem(0).getCount());
            site.tick(1, bath);
            assertEquals(4, target.getItem(0).getCount());
        });
    }

    /** Two things go in, two come out, and the water leaves as steam at the bottom. */
    @Test
    void washesOreWithFirestone(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center().below(), "drum/stainless_steel", BarrelBlockEntity.class);
            // Otherwise the results would drop out on the right.
            site.level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
            BasicMachineBlockEntity bath = site.place(site.center(), "bath", BasicMachineBlockEntity.class);
            assertEquals(100, tank(site, site.center(), Direction.UP).fill(fluid("water", 100), FluidAction.EXECUTE));
            bath.inventory().setStackInSlot(0, stack("dustTiny", "Firestone", 1));
            bath.inventory().setStackInSlot(1, stack("crushedTiny", "Chromite", 1));
            site.tick(15, bath);
            int firstOutput = bath.inventory().inputSlots();
            assertTrue(bath.inventory().getStackInSlot(firstOutput).isEmpty());
            assertEquals(0, bath.tanks().outputs().getFirst().getFluidAmount());
            site.tick(1, bath);
            assertTrue(ItemStack.matches(stack("crushedPurifiedTiny", "Chromite", 1), bath.inventory().getStackInSlot(firstOutput)));
            assertEquals(1, bath.inventory().getStackInSlot(firstOutput + 1).getCount());
            assertEquals(16_000, bath.tanks().outputs().getFirst().getFluidAmount());
            site.tick(1, bath);
            assertTrue(tank(site, site.center().below(), null).getFluidInTank(0).is(GTFluids.get("steam")));
        });
    }

    /** The original neither slows such machines down for doing several things at once nor lets them hurry. */
    @Test
    void timePassesAtTheSameSpeedForAll(MinecraftServer server) {
        ProcessSettings bath = GTMachines.basicMachines("bath").getFirst().get().processSettings();
        assertEquals(PLATE_TICKS, ticksFor(bath, 1, PLATE_TICKS));
        ProcessSettings generifier = GTMachines.basicMachines("generifier").getFirst().get().processSettings();
        assertEquals(100, generifier.parallelRuns());
        assertEquals(1, ticksFor(generifier, 100, 1));
        assertEquals(20, ticksFor(generifier, 100, 20));
    }

    private static int ticksFor(ProcessSettings settings, int expectedRuns, int duration) {
        MachineProcess process = new MachineProcess(settings);
        int runs = process.runsWithinPower(process.runsWithinBatchLimit(0, duration), 0);
        assertEquals(expectedRuns, runs);
        assertFalse(process.hasEnoughEnergy());
        process.start(0, duration, runs);
        int ticks = 0;
        while (!process.isJobDone()) {
            ticks++;
            process.passTime();
            assertTrue(process.hasEnoughEnergy());
            process.advance();
            process.drainBuffer();
            assertEquals(0, process.state().storedEnergy());
        }
        return ticks;
    }

    private static ChestBlockEntity chest(TestSite site, BlockPos pos) {
        site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.level.getBlockEntity(pos);
    }

    private static IFluidHandler tank(TestSite site, BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
