package gregtech.cover;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The only source of air, and with it of everything that comes out of a cryo distillation tower. */
@ExtendWith(EphemeralTestServerProvider.class)
class VentTest {
    private static final String VENT = "cover/vent";
    private static final String DRUM = "drum/stainless_steel";
    /** The time of the first breath on each side, in the order down, up, north, south, west, east. */
    private static final int[] TIMES = {30, 90, 150, 210, 270, 330};

    @Test
    void aDrumBreathesOnceIn18Seconds(MinecraftServer server) {
        for (Direction side : Direction.values()) {
            CoverSite.on(server, site -> {
                BlockEntity drum = site.place(site.center(), "drum/tungsten");
                assertTrue(site.click(site.center(), side, CoverSite.item(VENT)).isEmpty());
                int capacity = site.tank(site.center(), null).getTankCapacity(0);
                int breath = Math.min(256_000, capacity);
                site.tick(0, TIMES[side.ordinal()]);
                assertTrue(site.content(site.center()).isEmpty());
                site.tick(TIMES[side.ordinal()], 1);
                assertTrue(site.content(site.center()).is(CoverSite.fluid("air", 1).getFluid()));
                assertEquals(breath, site.content(site.center()).getAmount());
                site.tick(TIMES[side.ordinal()] + 1, 359);
                assertEquals(breath, site.content(site.center()).getAmount(), "Not a tick too early");
                site.tick(TIMES[side.ordinal()] + 360, 1);
                assertEquals(Math.min(capacity, 2 * breath), site.content(site.center()).getAmount());
                assertFalse(drum.isRemoved());
            });
        }
    }

    @Test
    void itNeedsRoomInFront(MinecraftServer server) {
        CoverSite.on(server, site -> {
            Covers.install(site.place(site.center(), DRUM), Direction.UP, CoverSite.item(VENT));
            for (Block block : List.of(Blocks.STONE, Blocks.WATER, Blocks.OAK_LEAVES)) {
                site.site().level.setBlockAndUpdate(site.center().above(), block.defaultBlockState());
                site.tick(0, 360);
                assertTrue(site.content(site.center()).isEmpty(), block.toString());
            }
            site.site().level.setBlockAndUpdate(site.center().above(), Blocks.AIR.defaultBlockState());
            site.tick(0, 360);
            assertFalse(site.content(site.center()).isEmpty());
        });
    }

    @Test
    void itOnlyFitsWhereThereIsATank(MinecraftServer server) {
        CoverSite.on(server, site -> {
            assertFalse(Covers.canInstall(site.place(site.center(), "axle/small/bronze"), Direction.UP, CoverSite.item(VENT)));
            assertFalse(Covers.canInstall(site.place(site.center(), "barrel/wooden"), Direction.UP, CoverSite.item(VENT)), "Only takes plates");
            assertTrue(Covers.canInstall(site.place(site.center(), "fluid_pipe/medium/bronze"), Direction.UP, CoverSite.item(VENT)));
            // The tools of a drum still work through it.
            site.place(site.center(), DRUM);
            site.click(site.center(), Direction.UP, CoverSite.item(VENT));
            site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.WRENCH.get()));
            assertEquals(1, site.messages().size());
        });
    }

    /** Its tank only takes air because a recipe wants it, and the cover is on a side where pipes cannot be. */
    @Test
    void aRoasterBurnsSulfurInIt(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity roaster = (BasicMachineBlockEntity) site.place(site.center(), "roaster/steel");
            assertTrue(site.click(site.center(), Direction.NORTH, CoverSite.item(VENT)).isEmpty());
            roaster.inventory().setStackInSlot(0, CoverSite.item("dust/sulfur"));
            run(site, roaster, 0, 150);
            assertEquals(0, site.content(site.center()).getAmount());
            run(site, roaster, 150, 1);
            assertTrue(site.content(site.center()).getAmount() > 0 || roaster.process().hasJob());
            for (int ticks = 151; ticks < 1500; ticks++) run(site, roaster, ticks, 1);
            assertTrue(roaster.inventory().getStackInSlot(0).isEmpty());
            IFluidHandler tanks = site.tank(site.center(), null);
            assertTrue(tanks.getFluidInTank(tanks.getTanks() - 1).is(CoverSite.fluid("sulfurdioxide", 1).getFluid()));
        });
    }

    private static void run(CoverSite site, BasicMachineBlockEntity roaster, int from, int ticks) {
        for (int time = from; time < from + ticks; time++) {
            site.tick(time, 1);
            roaster.energyReceiver(Direction.DOWN).insert(EnergyType.HEAT, 32, 1, false);
            site.site().tick(1, roaster);
        }
    }

    /** The way into a cryo distillation tower: from a vent on a drum or on the pipe itself to whatever takes the fluid. */
    @Test
    void airGoesOnThroughPipes(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockPos pipe = site.center().east();
            site.place(pipe, "fluid_pipe/medium/bronze");
            BlockEntity target = site.place(pipe.east(), DRUM);
            site.site().level.setBlockAndUpdate(pipe, ConnectorBlock.withConnection(site.site().level.getBlockState(pipe), Direction.EAST, true));
            BlockEntity block = site.site().level.getBlockEntity(pipe);
            ((FluidPipeBlockEntity) block).onLoad();
            assertTrue(Covers.install(block, Direction.UP, CoverSite.item(VENT)));
            site.tick(90, 1);
            int inPipe = site.content(pipe).getAmount();
            assertTrue(inPipe > 0);
            for (int ticks = 0; ticks < 40; ticks++) FluidPipeTicker.tick(site.site().level);
            assertTrue(site.content(target.getBlockPos()).is(CoverSite.fluid("air", 1).getFluid()));
            assertEquals(inPipe, site.content(pipe).getAmount() + site.content(target.getBlockPos()).getAmount());
        });
    }
}
