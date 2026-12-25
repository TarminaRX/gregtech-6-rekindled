package gregtech.cover;

import gregtech.energy.EnergyType;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.storage.LockerBlockEntity;
import gregtech.registry.GTElectricTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers, pipes and lockers treat electric tools like hand tools and batteries. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricToolsElsewhereTest {
    private static ItemStack tool(String path, long capacity, long stored) {
        return GTElectricTools.get(path).create(ToolMaterials.of("Steel", "Orange"), capacity, stored);
    }

    @Test
    void screwdriversWorkOnCovers(MinecraftServer server) {
        CoverSite.on(server, site -> {
            var drum = site.place(site.center(), "drum/stainless_steel");
            assertTrue(Covers.install(drum, Direction.EAST, CoverSite.item("component/pump/lv")));
            int design = Covers.at(drum, Direction.EAST).design();
            site.click(site.center(), Direction.EAST, tool("screwdriver_lv", 1000, 0));
            assertEquals(design, Covers.at(drum, Direction.EAST).design());
            site.click(site.center(), Direction.EAST, tool("screwdriver_lv", 1000, 1000));
            assertTrue(design != Covers.at(drum, Direction.EAST).design());
        });
    }

    @Test
    void lockersKnowWhenATinyToolIsFull(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var locker = site.site().place(site.center(), "charging_locker/bronze", LockerBlockEntity.Charging.class);
            for (int slot = 0; slot < 4; slot++) locker.inventory().setStackInSlot(slot, tool("wrench_lv", 320, 0));
            assertFalse(locker.isWorking());
            for (int i = 0; i < 4; i++) site.insert(site.center(), Direction.UP, EnergyType.ELECTRICITY, 32, 64);
            assertTrue(locker.isWorking());
        });
    }

    @Test
    void wrenchesReachAllSidesOfAThinPipe(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            site.site().level.setBlockAndUpdate(site.center(), net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .get(gregtech.GregTech.id("fluid_pipe/small/bronze")).defaultBlockState());
            var full = Shapes.block().bounds();
            for (String path : new String[] {"wrench_lv", "screwdriver_lv"}) {
                var shape = site.state(site.center()).getShape(site.site().level, site.center(), CollisionContext.of(site.player(tool(path, 100, 100))));
                assertEquals(path.equals("wrench_lv"), shape.bounds().equals(full), path);
            }
        });
    }
}
