package gregtech.cover;

import gregtech.registry.GTTools;
import gregtech.wire.redstone.RedstoneWireBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers that set a block to a number. A wire for redstone is one that also says what it is set to. */
@ExtendWith(EphemeralTestServerProvider.class)
class SelectorCoversTest {
    private static RedstoneWireBlockEntity wire(CoverSite site) {
        return (RedstoneWireBlockEntity) site.place(site.center(), "redstone_wire/red_alloy");
    }

    private static void press(CoverSite site, double x, double z) {
        site.click(site.center(), Direction.UP, new Vec3(x, 1, z), site.player(ItemStack.EMPTY));
    }

    @Test
    void redstoneSelects(MinecraftServer server) {
        CoverSite.on(server, site -> {
            assertFalse(Covers.canInstall(site.place(site.center(), "drum/bronze"), Direction.UP, CoverSite.item("cover/redstone_selector")));
            RedstoneWireBlockEntity wire = wire(site);
            assertTrue(Covers.install(wire, Direction.UP, CoverSite.item("cover/redstone_selector")));
            assertEquals(0, wire.setting());
            site.site().level.setBlockAndUpdate(site.center().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            assertEquals(15, wire.setting());
            assertEquals(15, Covers.at(wire, Direction.UP).design());
            Covers.of(wire).remove(Direction.UP);
            assertEquals(0, wire.setting());
        });
    }

    @Test
    void buttonsCountAndToggleBits(MinecraftServer server) {
        CoverSite.on(server, site -> {
            RedstoneWireBlockEntity wire = wire(site);
            wire.adjust(6);
            Covers.install(wire, Direction.UP, CoverSite.item("cover/manual_selector"));
            assertEquals(6, Covers.at(wire, Direction.UP).design(), "Shows what is there already");
            press(site, 0.85, 0.15);
            assertEquals(7, wire.setting());
            press(site, 0.15, 0.15);
            press(site, 0.15, 0.15);
            assertEquals(5, wire.setting());
            press(site, 0.2, 0.65);
            assertEquals(13, wire.setting());
            press(site, 0.8, 0.65);
            assertEquals(12, wire.setting());
            press(site, 0.5, 0.4);
            assertEquals(12, wire.setting(), "Between the buttons");
        });
    }

    @Test
    void aPanelHasAButtonForEachNumber(MinecraftServer server) {
        CoverSite.on(server, site -> {
            RedstoneWireBlockEntity wire = wire(site);
            Covers.install(wire, Direction.UP, CoverSite.item("cover/button_selector"));
            for (int number = 0; number < 16; number++) {
                press(site, (number % 4 + 0.5) / 4, (number / 4 + 0.5) / 4);
                assertEquals(number, wire.setting());
            }
            site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.CHISEL.get()));
            assertEquals(16 + 15, Covers.at(wire, Direction.UP).design());

            site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertEquals(List.of("Buttons will reset"), site.messages());
            press(site, 0.4, 0.1);
            for (int time = 0; time < 8; time++) CoverTicker.tickAfterBlocks(site.site().level, time);
            assertEquals(1, wire.setting());
            CoverTicker.tickAfterBlocks(site.site().level, 8);
            assertEquals(0, wire.setting());
            assertEquals(16, Covers.at(wire, Direction.UP).design());
        });
    }

    @Test
    void stoppedSelectorsDoNothing(MinecraftServer server) {
        CoverSite.on(server, site -> {
            RedstoneWireBlockEntity wire = wire(site);
            Covers.install(wire, Direction.UP, CoverSite.item("cover/button_selector"));
            Covers.install(wire, Direction.DOWN, CoverSite.item("cover/cover_controller"));
            press(site, 0.4, 0.1);
            assertEquals(0, wire.setting());
        });
    }
}
