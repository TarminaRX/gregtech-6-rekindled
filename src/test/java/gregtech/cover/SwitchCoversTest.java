package gregtech.cover;

import com.mojang.authlib.GameProfile;
import gregtech.TestPlayers;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTCovers;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers that switch machines, other covers and pipes, and the crafting table. */
@ExtendWith(EphemeralTestServerProvider.class)
class SwitchCoversTest {
    private static final String DRUM = "drum/stainless_steel";

    /** Stands in for a machine, and says what its covers wanted. */
    private static final class Machine extends BlockEntity implements Switchable, MachineStatus, Adjustable {
        private boolean on = true;
        private boolean couldWork;
        private boolean works;
        private boolean succeeded;
        private final List<Integer> settings = new ArrayList<>();

        private Machine(BlockPos pos, BlockState state) {
            super(GTTanks.BARREL_ENTITY.get(), pos, state);
        }

        @Override
        public boolean isSwitchedOn() {
            return on;
        }

        @Override
        public void switchOn(boolean on) {
            this.on = on;
        }

        @Override
        public boolean couldWork() {
            return couldWork;
        }

        @Override
        public boolean isWorking() {
            return works;
        }

        @Override
        public boolean hasSucceeded() {
            return succeeded;
        }

        @Override
        public void adjust(int setting) {
            settings.add(setting);
        }
    }

    private static Machine machine(CoverSite site) {
        BlockState state = site.place(site.center(), DRUM).getBlockState();
        Machine machine = new Machine(site.center(), state);
        site.site().level.setBlockEntity(machine);
        return machine;
    }

    private static void power(CoverSite site, Direction side, boolean on) {
        site.site().level.setBlockAndUpdate(site.center().relative(side), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
    }

    @Test
    void redstoneSwitchesAMachine(MinecraftServer server) {
        CoverSite.on(server, site -> {
            assertFalse(Covers.canInstall(site.place(site.center(), DRUM), Direction.EAST, CoverSite.item("cover/redstone_switch")));
            Machine machine = machine(site);
            site.click(site.center(), Direction.EAST, CoverSite.item("cover/redstone_switch"));
            assertFalse(machine.on, "Off without a signal");
            power(site, Direction.EAST, true);
            assertTrue(machine.on, "And back on at once");
            power(site, Direction.WEST, true);
            power(site, Direction.EAST, false);
            assertFalse(machine.on, "Only its own side counts");
            site.click(site.center(), Direction.EAST, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertTrue(machine.on, "Turned around");
            power(site, Direction.EAST, true);
            assertFalse(machine.on);
            Covers.of(machine).remove(Direction.EAST);
            assertTrue(machine.on);
        });
    }

    @Test
    void theOthersLetAMachineFinish(MinecraftServer server) {
        CoverSite.on(server, site -> {
            Machine machine = machine(site);
            Covers.install(machine, Direction.UP, CoverSite.item("cover/auto_redstone_switch"));
            site.tick(0, 1);
            assertFalse(machine.on);
            machine.works = true;
            site.tick(1, 1);
            assertTrue(machine.on);
            machine.succeeded = true;
            site.tick(2, 1);
            assertFalse(machine.on);

            Covers.of(machine).remove(Direction.UP);
            Covers.install(machine, Direction.UP, CoverSite.item("cover/auto_switch"));
            machine.works = false;
            site.tick(3, 1);
            assertFalse(machine.on);
            machine.couldWork = true;
            site.tick(4, 1);
            assertTrue(machine.on);
        });
    }

    @Test
    void selectorTagsAdjustABlock(MinecraftServer server) {
        CoverSite.on(server, site -> {
            Machine machine = machine(site);
            assertFalse(Covers.canInstall(machine, Direction.UP, CoverSite.item("selector_tag/16")));
            assertTrue(Covers.install(machine, Direction.UP, CoverSite.item("selector_tag/7")));
            site.tick(0, 1);
            Covers.of(machine).remove(Direction.UP);
            assertEquals(List.of(7, 7, 0), machine.settings);
        });
    }

    @Test
    void aControllerStopsTheOtherCovers(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), DRUM);
            Covers.install(drum, Direction.UP, CoverSite.item("cover/vent"));
            site.click(site.center(), Direction.EAST, CoverSite.item("cover/cover_controller"));
            site.tick(0, 360);
            assertTrue(site.content(site.center()).isEmpty());
            power(site, Direction.EAST, true);
            site.tick(0, 360);
            assertFalse(site.content(site.center()).isEmpty());

            // Without a signal it leaves them stopped when it goes, as in the original.
            power(site, Direction.EAST, false);
            Covers.of(drum).remove(Direction.EAST);
            assertTrue(Covers.of(drum).isStopped());
        });
    }

    /** Its edges are the covers next to it, which are hard to reach on a block that is walled in. */
    @Test
    void theEdgesOfAControllerReachOtherCovers(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), DRUM);
            Covers.install(drum, Direction.EAST, CoverSite.item("cover/cover_controller"));
            Covers.install(drum, Direction.UP, CoverSite.item("component/pump/lv"));
            ServerPlayer player = site.player(CoverSite.tool(GTTools.SCREWDRIVER.get()));
            site.click(site.center(), Direction.EAST, new Vec3(1, 0.9, 0.5), player);
            assertEquals(1, Covers.at(drum, Direction.UP).design());
            assertEquals(0, Covers.at(drum, Direction.EAST).value());
            site.click(site.center(), Direction.EAST, new Vec3(1, 0.5, 0.5), player);
            assertEquals(1, Covers.at(drum, Direction.EAST).value());
            assertEquals(2 * 10, ToolWear.current(player.getMainHandItem()), "A tenth of a normal use each");
        });
    }

    @Test
    void aShutterClosesPipesAndTanks(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockPos pos = site.center();
            BlockEntity pipe = site.place(pos, "fluid_pipe/medium/bronze");
            assertTrue(((ConnectorBlock) pipe.getBlockState().getBlock()).connect(site.site().level, pos, Direction.WEST));
            Covers.install(pipe, Direction.WEST, CoverSite.item("cover/shutter"));
            assertTrue(isOpen(site, Direction.WEST));
            Covers.install(pipe, Direction.EAST, CoverSite.item("cover/cover_controller"));
            assertFalse(isOpen(site, Direction.WEST));
            power(site, Direction.EAST, true);
            assertTrue(isOpen(site, Direction.WEST));
            site.click(pos, Direction.WEST, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertFalse(isOpen(site, Direction.WEST), "Inverted");

            BlockEntity drum = site.place(pos.above(3), DRUM);
            Covers.install(drum, Direction.UP, CoverSite.item("cover/shutter"));
            assertEquals(100, site.tank(pos.above(3), Direction.UP).fill(CoverSite.fluid("water", 100), FluidAction.SIMULATE));
            Covers.of(drum).setStopped(true);
            assertEquals(0, site.tank(pos.above(3), Direction.UP).fill(CoverSite.fluid("water", 100), FluidAction.SIMULATE));
        });
    }

    private static boolean isOpen(CoverSite site, Direction side) {
        return ConnectorBlock.isConnected(site.site().level.getBlockState(site.center()), side);
    }

    /** None of the covers so far does this, but it is there for the next ones. */
    @Test
    void aCoverCanKeepEnergyOut(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity box = site.place(site.center(), "roaster/steel");
            EnergyReceiver before = energy(site);
            assertEquals(1, before.insert(EnergyType.HEAT, 32, 1, true));
            boolean[] isOpen = {false};
            assertTrue(Covers.install(box, Direction.DOWN, CoverSite.item("plate/bronze"), new PanelCover(List.of(List.of()), false, false) {
                @Override
                protected boolean guards() {
                    return true;
                }

                @Override
                protected boolean blocksEnergy(CoverSide side) {
                    return !isOpen[0];
                }
            }));
            EnergyReceiver guarded = energy(site);
            assertEquals(0, guarded.insert(EnergyType.HEAT, 32, 1, true));
            isOpen[0] = true;
            assertEquals(1, guarded.insert(EnergyType.HEAT, 32, 1, true));
        });
    }

    private static EnergyReceiver energy(CoverSite site) {
        return site.site().level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.DOWN);
    }

    @Test
    void theCraftingTableOpens(MinecraftServer server) {
        CoverSite.on(server, site -> {
            site.place(site.center(), DRUM);
            site.click(site.center(), Direction.UP, CoverSite.item("cover/crafting"));
            List<AbstractContainerMenu> opened = new ArrayList<>();
            // Fake players do not open anything by themselves.
            ServerPlayer player = TestPlayers.leavingLater(new FakePlayer(site.site().level, new GameProfile(UUID.randomUUID(), "crafter")) {
                @Override
                public OptionalInt openMenu(MenuProvider provider) {
                    opened.add(provider.createMenu(1, getInventory(), this));
                    return OptionalInt.of(1);
                }
            });
            assertTrue(site.click(site.center(), Direction.UP, CoverSite.MIDDLE, player).consumesAction());
            CraftingMenu menu = assertInstanceOf(CraftingMenu.class, opened.getFirst());
            assertTrue(menu.stillValid(player));
        });
    }

    @Test
    void allPicturesExist(MinecraftServer server) {
        List<String> covers = new ArrayList<>(List.of("blank", "crafting", "auto_switch", "redstone_switch", "auto_redstone_switch", "drain", "vent",
                "item_filter", "fluid_filter", "cover_controller", "shutter").stream().map("cover/"::concat).toList());
        covers.addAll(List.of("component/pump/lv", "component/conveyor/lv", "component/robot_arm/lv", "selector_tag/0", "selector_tag/15"));
        for (String name : covers) {
            Cover cover = GTCovers.find(CoverSite.item(name));
            for (int design = 0; design < 6; design++) {
                cover.surface(design).forEach(CoverSystemTest::assertPicture);
                cover.holder(design).forEach(CoverSystemTest::assertPicture);
                for (Cover.Face face : Cover.Face.values()) cover.plate(design, face).forEach(CoverSystemTest::assertPicture);
            }
        }
    }
}
