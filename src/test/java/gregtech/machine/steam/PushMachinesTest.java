package gregtech.machine.steam;

import gregtech.GregTech;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The machines that take the strokes of a steam engine, together with a real one of bronze. */
@ExtendWith(EphemeralTestServerProvider.class)
class PushMachinesTest {
    /** From cold to the end of a job. Most of it is for heating up. */
    private static final int PATIENCE = 2000;
    private static final int HOT = 23_000;

    @Test
    void thereAreFourTiersOfEach(MinecraftServer server) {
        for (String machine : List.of("crusher", "sifter", "squeezer", "compressor", "press")) {
            assertEquals(List.of("bronze", "steel", "titanium", "tungstensteel"), GTMachines.basicMachines(machine).stream()
                    .map(tier -> tier.getId().getPath().replace(machine + "/", "")).toList());
            assertEquals(List.of(32L, 128L, 512L, 2048L), GTMachines.basicMachines(machine).stream()
                    .map(tier -> tier.get().processSettings().limits().recommended()).toList());
            assertEquals(List.of(4, 8, 16, 32), GTMachines.basicMachines(machine).stream()
                    .map(tier -> tier.get().processSettings().parallelRuns()).toList());
        }
    }

    /** Nine plates of copper need 16 * 144 = 2304 energy, and come out when the piston moves back for the first time after that. */
    @Test
    void everyStrokeOfAHotEngineCounts(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity compressor = machine(site, "compressor/bronze", material("plate", "Copper", 9));
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            engine.process().load(0, 23_999, EngineProcess.HOTTEST, 0, true, false);

            long delivered = 0;
            boolean pushedBefore = false;
            int ticks = 0;
            while (true) {
                long before = engine.process().energy();
                site.tick(1, engine);
                long strength = before - engine.process().energy();
                boolean pushes = engine.process().stroke() < 2;
                assertTrue(strength >= 21 && strength <= 24, "A hot engine, but the stroke had " + strength);
                // What comes after the last bit that was needed is wasted.
                if (delivered <= 2304) delivered += strength;
                site.tick(1, compressor);
                ticks++;
                if (delivered >= 2304 && pushedBefore && !pushes) break;
                assertEquals(delivered, compressor.process().state().progress(), "after " + ticks + " ticks");
                assertTrue(compressor.inventory().getStackInSlot(1).isEmpty());
                pushedBefore = pushes;
            }
            assertEquals(106, ticks);
            assertTrue(ItemStack.matches(material("plateDense", "Copper", 1), compressor.inventory().getStackInSlot(1)));
            assertTrue(compressor.inventory().getStackInSlot(0).isEmpty());
        });
    }

    @Test
    void steamCrushesOre(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity crusher = machine(site, "crusher/bronze", material("oreRaw", "Iron", 1));
            runOnSteam(site, crusher, Direction.SOUTH);
            // A hammer gives one pile of these.
            assertTrue(ItemStack.matches(material("crushed", "Hematite", 3), crusher.inventory().getStackInSlot(1)));
            assertTrue(ItemStack.matches(material("crushed", "Hematite", 3), crusher.inventory().getStackInSlot(2)));
        });
    }

    @Test
    void steamSiftsGravelOre(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity sifter = machine(site, "sifter/bronze", new ItemStack(
                    BuiltInRegistries.ITEM.get(GregTech.id("ore/gravel/copper"))));
            runOnSteam(site, sifter, Direction.SOUTH);
            assertTrue(ItemStack.matches(material("crushedPurified", "Copper", 1), sifter.inventory().getStackInSlot(1)));
            assertTrue(ItemStack.matches(material("crushedPurified", "Copper", 1), sifter.inventory().getStackInSlot(2)));
        });
    }

    @Test
    void steamSqueezesOilOutOfSeeds(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity squeezer = machine(site, "squeezer/bronze", new ItemStack(Items.MELON_SEEDS, 5));
            runOnSteam(site, squeezer, Direction.UP);
            FluidStack oil = squeezer.fluidAccess(Direction.DOWN).getFluidInTank(0);
            assertTrue(oil.is(GTFluids.get("seedoil")));
            assertEquals(4 * 30, oil.getAmount(), "Four at a time");
            assertEquals(1, squeezer.inventory().getStackInSlot(0).getCount());
        });
    }

    @Test
    void aMoldStaysInThePress(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity press = machine(site, "press/bronze", GTTechnology.get(10896).toStack());
            press.inventory().setStackInSlot(1, material("dustTiny", "Gunpowder", 1));
            press.inventory().setStackInSlot(2, material("plateTiny", "Brass", 1));
            runOnSteam(site, press, Direction.UP);
            assertTrue(ItemStack.matches(material("bulletGtSmall", "Empty", 1), press.inventory().getStackInSlot(3)));
            assertTrue(ItemStack.matches(GTTechnology.get(10896).toStack(), press.inventory().getStackInSlot(0)));
            assertTrue(press.inventory().getStackInSlot(1).isEmpty() && press.inventory().getStackInSlot(2).isEmpty());
        });
    }

    /** Runs a cold engine on steam until the machine has done something. */
    private static void runOnSteam(TestSite site, BasicMachineBlockEntity machine, Direction side) {
        SteamEngineBlockEntity engine = engine(site, side);
        BlockPos pos = engine.getBlockPos();
        for (int tick = 0; tick < PATIENCE && !isDone(machine); tick++) {
            // Too much would overheat it.
            if (engine.process().energy() < HOT) site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side).fill(new FluidStack(GTFluids.get("steam"), 400), FluidAction.EXECUTE);
            site.tick(1, engine, machine);
        }
        assertTrue(isDone(machine), "Nothing came out");
    }

    private static boolean isDone(BasicMachineBlockEntity machine) {
        for (int i = 0; i < machine.inventory().outputSlots(); i++) {
            if (!machine.inventory().getStackInSlot(machine.inventory().outputSlot(i)).isEmpty()) return true;
        }
        IFluidHandler tank = machine.fluidAccess(Direction.DOWN);
        return tank != null && !tank.getFluidInTank(0).isEmpty();
    }

    /** A machine with its front to the north. Blocks around it keep it from giving its results to anything. */
    private static BasicMachineBlockEntity machine(TestSite site, String name, ItemStack input) {
        for (Direction output : List.of(Direction.DOWN, Direction.WEST)) {
            site.level.setBlockAndUpdate(site.center().relative(output), Blocks.STONE.defaultBlockState());
        }
        BasicMachineBlockEntity machine = site.place(site.center(), name, BasicMachineBlockEntity.class);
        machine.inventory().setStackInSlot(0, input);
        return machine;
    }

    /** An engine next to the machine that pushes against it. */
    private static SteamEngineBlockEntity engine(TestSite site, Direction side) {
        SteamEngineBlockEntity engine = site.place(site.center().relative(side), "engine/steam/bronze", SteamEngineBlockEntity.class);
        site.level.setBlockAndUpdate(engine.getBlockPos(),
                engine.getBlockState().setValue(SteamEngineBlock.FACING, side.getOpposite()));
        return (SteamEngineBlockEntity) site.level.getBlockEntity(engine.getBlockPos());
    }

    private static ItemStack material(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
