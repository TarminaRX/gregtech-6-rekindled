package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.wire.WireBlock;
import gregtech.wire.WireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines that take light, with real lasers above them. */
@ExtendWith(EphemeralTestServerProvider.class)
class LaserMachinesTest {
    private static final List<String> LIGHT_MACHINES = List.of("laser_engraver", "laser_welder");

    @Test
    void thereAreFiveTiersThatTakeLightFromAbove(MinecraftServer server) {
        ElectricSite.on(server, site -> LIGHT_MACHINES.forEach(machine -> {
            assertEquals(List.of(32L, 128L, 512L, 2048L, 8192L), GTMachines.basicMachines(machine).stream()
                    .map(tier -> tier.get().processSettings().limits().recommended()).toList());
            String id = GTMachines.basicMachines(machine).getFirst().getId().getPath();
            site.site().place(site.center(), id, BasicMachineBlockEntity.class);
            for (Direction side : Direction.values()) {
                if (side == Direction.UP) assertNotNull(site.receiver(site.center(), side));
                else assertNull(site.receiver(site.center(), side), machine + " " + side);
            }
            assertEquals(0, site.insert(site.center(), Direction.UP, EnergyType.ELECTRICITY, 32, 1), "Only light");
        }));
    }

    /** Two cables, a laser that points down, and an engraver with a chest to the right of its front. */
    @Test
    void aLaserEngravesCircuitWiring(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var laser = site.machine(pos.above(), "laser/electric/lv", Direction.DOWN, ElectricConverterBlockEntity.class);
            var engraver = site.site().place(pos, GTMachines.basicMachines("laser_engraver").getFirst().getId().getPath(), BasicMachineBlockEntity.class);
            site.site().level.setBlockAndUpdate(pos.west(), Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) site.site().level.getBlockEntity(pos.west());
            WireBlockEntity[] cables = site.row(pos.above().east(), Direction.EAST, 2, "cable_gt01/lead");
            BlockPos end = pos.above().east(2);

            Item ruby = stack("lens", "Ruby", 1).getItem();
            engraver.inventory().setStackInSlot(0, stack("foil", "Copper", 9));
            engraver.inventory().setStackInSlot(1, new ItemStack(ruby));
            Item wiring = BuiltInRegistries.ITEM.getOptional(GregTech.id("circuit_wiring/copper")).orElseThrow();

            // Cables have to make up for their loss: a laser that gets less than 32 V gives too little light for anything.
            for (int tick = 0; tick < 100; tick++) {
                assertEquals(1, site.insert(end, Direction.EAST, EnergyType.ELECTRICITY, 32, 1));
                site.tick(laser, engraver);
            }
            assertEquals(0, engraver.process().state().progress());
            assertEquals(0, engraver.process().state().storedEnergy());

            long voltage = 32 + cables.length * ((WireBlock) cables[0].getBlockState().getBlock()).type().loss();
            int firstDone = 0;
            int ticks = 0;
            while (chest.countItem(wiring) < 2) {
                assertTrue(ticks++ < 1_000, "Nothing is engraved: " + engraver.process().state() + ", " + laser.process().energy() + " EU");
                // One ampere of what it likes best. The laser makes 16 LU of 32 EU.
                site.insert(end, Direction.EAST, EnergyType.ELECTRICITY, voltage, 1);
                site.tick(laser, engraver);
                if (firstDone == 0 && chest.countItem(wiring) == 1) firstDone = ticks;
            }
            GregTech.LOGGER.info("The first wiring took {} ticks and both took {}", firstDone, ticks);
            // 16 LU for 64 ticks each.
            assertEquals(64, ticks - firstDone, 1);
            assertEquals(64, firstDone, 2);
            assertEquals(1, engraver.inventory().getStackInSlot(0).getCount(), "One foil is too little for another");
            assertTrue(engraver.inventory().getStackInSlot(1).is(ruby), "The lens stays");
        });
    }

    @Test
    void aLaserWeldsRods(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var laser = site.machine(pos.above(), "laser/electric/lv", Direction.DOWN, ElectricConverterBlockEntity.class);
            var welder = site.site().place(pos, GTMachines.basicMachines("laser_welder").getFirst().getId().getPath(), BasicMachineBlockEntity.class);
            site.site().level.setBlockAndUpdate(pos.west(), Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) site.site().level.getBlockEntity(pos.west());
            welder.inventory().setStackInSlot(0, stack("stick", "Tin", 2));
            welder.inventory().setStackInSlot(1, GTSelectorTags.all().get(2).toStack());
            Item rod = stack("stickLong", "Tin", 1).getItem();
            int ticks = 0;
            while (chest.countItem(rod) == 0) {
                assertTrue(ticks++ < 200, "Nothing is welded: " + welder.process().state());
                site.insert(laser.getBlockPos(), Direction.UP, EnergyType.ELECTRICITY, 32, 1);
                site.tick(laser, welder);
            }
            assertEquals(16, ticks, 2);
            assertTrue(welder.inventory().getStackInSlot(0).isEmpty());
        });
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
