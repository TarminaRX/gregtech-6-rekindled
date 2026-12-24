package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines that run on magnetism, next to an electric magnet. */
@ExtendWith(EphemeralTestServerProvider.class)
class MagnetismTest {
    private static final String MAGNET = "magnet/electric/lv";
    private static final String POLARIZER = "polarizer/galvanized_steel";
    private static final String SEPARATOR = "magnetic_separator/galvanized_steel";
    /** A rod is half a unit of 144 ticks, at the 16 MU that the magnet makes of 32 EU. */
    private static final int ROD_TICKS = 72;
    private static final int ORE_TICKS = 144;

    /** The magnet has a pole in front and another one behind, and a machine takes either. */
    @Test
    void bothPolesOfAMagnetDriveAPolarizer(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var magnet = site.machine(pos, MAGNET, Direction.UP, ElectricConverterBlockEntity.class);
            var above = machine(site, pos.above(), POLARIZER);
            var below = machine(site, pos.below(), POLARIZER);
            for (var polarizer : List.of(above, below)) polarizer.inventory().setStackInSlot(0, stack("stick", "Iron", 2));

            for (int tick = 1; tick <= 2 * ROD_TICKS; tick++) {
                assertEquals(1, site.insert(pos, Direction.NORTH, EnergyType.ELECTRICITY, 32, 1));
                site.tick(magnet, above, below);
                for (var polarizer : List.of(above, below)) {
                    assertEquals(MachineActivity.ACTIVE, polarizer.activity());
                    assertEquals(tick / ROD_TICKS, output(polarizer, 0).getCount(), "after " + tick + " ticks");
                }
            }
            assertTrue(output(above, 0).is(stack("stick", "IronMagnetic", 1).getItem()));
            assertTrue(above.inventory().getStackInSlot(0).isEmpty());
        });
    }

    @Test
    void twiceTheVoltageTakesHalfTheTime(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var magnet = site.machine(pos, MAGNET, Direction.UP, ElectricConverterBlockEntity.class);
            var polarizer = machine(site, pos.above(), POLARIZER);
            polarizer.inventory().setStackInSlot(0, stack("stick", "Steel", 1));
            for (int tick = 1; tick <= ROD_TICKS / 2; tick++) {
                assertTrue(output(polarizer, 0).isEmpty());
                site.insert(pos, Direction.NORTH, EnergyType.ELECTRICITY, 64, 1);
                site.tick(magnet, polarizer);
            }
            assertTrue(ItemStack.matches(stack("stick", "SteelMagnetic", 1), output(polarizer, 0)));
        });
    }

    /** Magnetism has to come from above or below, or only from above, and nowhere else. */
    @Test
    void onlySomeSidesTakeMagnetism(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            assertSides(site, POLARIZER, List.of(Direction.UP, Direction.DOWN));
            assertSides(site, SEPARATOR, List.of(Direction.UP));

            machine(site, pos, POLARIZER);
            assertEquals(0, site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 32, 1), "It has to become magnetism first");
        });
    }

    private static void assertSides(ElectricSite site, String machine, List<Direction> expected) {
        machine(site, site.center(), machine);
        for (Direction side : Direction.values()) {
            if (expected.contains(side)) assertNotNull(site.receiver(site.center(), side), machine + " " + side);
            else assertNull(site.receiver(site.center(), side), machine + " " + side);
        }
    }

    @Test
    void aMagnetDrivesASeparator(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            // Once with each pole.
            for (Direction facing : List.of(Direction.DOWN, Direction.UP)) {
                var separator = machine(site, pos, SEPARATOR);
                var magnet = site.machine(pos.above(), MAGNET, facing, ElectricConverterBlockEntity.class);
                separator.inventory().setStackInSlot(0, stack("crushedPurified", "Magnetite", 1));
                for (int tick = 1; tick <= ORE_TICKS; tick++) {
                    assertTrue(output(separator, 0).isEmpty(), "after " + tick + " ticks");
                    site.insert(pos.above(), Direction.NORTH, EnergyType.ELECTRICITY, 32, 1);
                    site.tick(magnet, separator);
                }
                assertTrue(ItemStack.matches(stack("crushedCentrifuged", "Magnetite", 1), output(separator, 0)));
                site.site().level.removeBlock(pos, false);
                site.site().level.removeBlock(pos.above(), false);
            }
        });
    }

    /** As in the original, a machine without power forgets how far it was. */
    @Test
    void withoutCurrentNothingHappens(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var magnet = site.machine(pos, MAGNET, Direction.UP, ElectricConverterBlockEntity.class);
            var polarizer = machine(site, pos.above(), POLARIZER);
            polarizer.inventory().setStackInSlot(0, stack("stick", "Iron", 1));
            // Half of what the magnet is made for gives too little for the polarizer.
            for (int tick = 0; tick < 2 * ROD_TICKS; tick++) {
                site.insert(pos, Direction.NORTH, EnergyType.ELECTRICITY, 16, 1);
                site.tick(magnet, polarizer);
            }
            assertEquals(MachineActivity.INACTIVE, polarizer.activity());
            assertTrue(output(polarizer, 0).isEmpty());
        });
    }

    /** The dynamo is one that handmade magnets are enough for. From here on, electricity makes the magnets. */
    @Test
    void aDynamoPowersTheFirstPolarizer(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var dynamo = site.machine(pos.west(), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            var magnet = site.machine(pos, MAGNET, Direction.UP, ElectricConverterBlockEntity.class);
            var polarizer = machine(site, pos.above(), POLARIZER);
            polarizer.inventory().setStackInSlot(0, stack("stickLong", "Iron", 1));
            // 64 RU become 44 EU, and those become 22 MU.
            int ticks = 0;
            while (output(polarizer, 0).isEmpty()) {
                assertTrue(ticks++ < ORE_TICKS, "Nothing came out");
                assertEquals(1, site.insert(pos.west(), Direction.WEST, EnergyType.ROTATION, 64, 1));
                site.tick(dynamo, magnet, polarizer);
            }
            assertTrue(ItemStack.matches(stack("stickLong", "IronMagnetic", 1), output(polarizer, 0)));
            assertEquals(Math.ceilDiv(16 * 144, 22), ticks);
        });
    }

    /** Pipes and hoppers put things in on one side, and only what can be magnetised. */
    @Test
    void automationKnowsWhatCanBeMagnetised(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var polarizer = machine(site, site.center(), POLARIZER);
            // Its front is to the north, so its left is in the east.
            var input = polarizer.automationAccess(Direction.EAST);
            assertNotNull(input);
            assertFalse(input.insertItem(0, stack("dust", "Iron", 1), false).isEmpty());
            assertFalse(input.insertItem(0, stack("stick", "Copper", 1), false).isEmpty());
            assertTrue(input.insertItem(0, stack("plate", "Iron", 1), false).isEmpty());
            assertNull(polarizer.automationAccess(Direction.SOUTH));
        });
    }

    /** With a wall to its right. It would throw out there what it has made if there was space. */
    private static BasicMachineBlockEntity machine(ElectricSite site, BlockPos pos, String id) {
        site.site().level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
        return site.site().place(pos, id, BasicMachineBlockEntity.class);
    }

    private static ItemStack output(BasicMachineBlockEntity machine, int number) {
        return machine.inventory().getStackInSlot(machine.inventory().outputSlot(number));
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
