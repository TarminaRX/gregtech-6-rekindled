package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A whole fusion reactor in the world, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class FusionReactorTest {
    private static final int REACTOR = 17198;
    private static final int VERSATILE = 18200;
    private static final int LOGIC = 18201;
    private static final int CONTROL = 18202;
    private static final Set<Integer> PROCESSORS = Set.of(VERSATILE, LOGIC, CONTROL);

    private static final long DEUTERIUM_LIGHT = 95_682_560;
    private static final int DEUTERIUM_TICKS = 730;
    private static final int TRITIUM_LIGHT = 148_111_360;
    private static final long POWER = 8_192;
    private static final long STRONGEST_LIGHT = 16_384;

    private static void test(MinecraftServer server, Consumer<MultiblockSite> test) {
        SpecialSite.on(server, new BlockPos(-14, -4, -14), new BlockPos(14, 4, 14), test);
    }

    private static BlockPos mainOf(MultiblockSite site, Direction front) {
        return site.center().relative(front, 2);
    }

    /** With 3 versatile, 12 logic and 12 control processors in its middle, which is the centre of the site. */
    private static FusionReactorBlockEntity build(MultiblockSite site, Direction front) {
        BlockPos pos = mainOf(site, front);
        var reactor = site.build(REACTOR, pos, front, FusionReactorBlockEntity.class);
        assertFalse(reactor.formation().isFormed(), "Versatile processors alone do not do");
        List<BlockPos> processors = processors(front, pos);
        assertEquals(27, processors.size());
        for (int i = 3; i < 27; i++) site.put(processors.get(i), i < 15 ? LOGIC : CONTROL);
        assertTrue(reactor.formation().check());
        return reactor;
    }

    private static List<BlockPos> processors(Direction front, BlockPos main) {
        List<BlockPos> processors = new ArrayList<>();
        MultiblockSite.forEachPart(REACTOR, main, front, (pos, part) -> {
            if (part.numbers().equals(PROCESSORS)) processors.add(pos.immutable());
        });
        return processors;
    }

    private static void insertTag(MultiblockSite site, FusionReactorBlockEntity reactor, int number) {
        ItemStack tag = GTSelectorTags.all().get(number).toStack();
        assertTrue(site.items(wall(site), Direction.UP).insertItem(0, tag, false).isEmpty());
        assertFalse(reactor.inventory().getStackInSlot(0).isEmpty());
    }

    /** Above the ring, where fluids and items go. */
    private static BlockPos wall(MultiblockSite site) {
        return site.center().offset(9, 1, 1);
    }

    private static BlockPos glass(MultiblockSite site) {
        return site.center().offset(9, 0, 1);
    }

    private static long light(MultiblockSite site, long size, long packets) {
        return site.energy(glass(site), Direction.EAST).insert(EnergyType.LIGHT, size, packets, false);
    }

    private static ElectricConverterBlockEntity heater(MultiblockSite site, Direction side) {
        BlockPos pos = site.center().relative(side, 10);
        var heater = site.site().place(pos, "heater/electric/iv", ElectricConverterBlockEntity.class);
        // Its front gives heat, so electricity comes in through the back.
        site.level().setBlockAndUpdate(pos, heater.getBlockState().setValue(BlockStateProperties.FACING, side));
        return heater;
    }

    private static int amountOf(MultiblockSite site, String fluid) {
        IFluidHandler tanks = site.fluids(wall(site), Direction.UP);
        int amount = 0;
        for (int tank = 2; tank < tanks.getTanks(); tank++) {
            FluidStack content = tanks.getFluidInTank(tank);
            if (content.is(GTFluids.get(fluid))) amount += content.getAmount();
        }
        return amount;
    }

    @Test
    void needsTheRightProcessorsAndEveryKindOfPart(MinecraftServer server) {
        test(server, site -> {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                var reactor = build(site, front);
                BlockPos main = reactor.getBlockPos();
                MultiblockSite.forEachPart(REACTOR, main, front, (pos, part) -> {
                    assertEquals(main, site.part(pos).target());
                    assertEquals(part.role(), site.part(pos).role());
                    assertEquals(part.design(), site.state(pos).getValue(MultiblockPartBlock.DESIGN));
                });
                List<BlockPos> processors = processors(front, main);
                site.put(processors.get(20), LOGIC);
                assertFalse(reactor.formation().check(), "11 control processors");
                site.put(processors.get(20), CONTROL);
                assertTrue(reactor.formation().check());
                // One of each kind: a wall, a coil inside of the ring and an arm.
                for (BlockPos pos : List.of(wall(site), site.center().offset(8, 0, 0), site.center().relative(front.getOpposite(), 4))) {
                    int number = site.part(pos).number();
                    site.level().removeBlock(pos, false);
                    assertFalse(reactor.formation().isFormed());
                    site.put(pos, number);
                    assertTrue(reactor.formation().check());
                }
                site.level().removeBlock(main, false);
                assertNull(site.part(wall(site)).target());
            }
        });
    }

    @Test
    void partsLetThroughWhatTheyShould(MinecraftServer server) {
        test(server, site -> {
            build(site, Direction.NORTH);
            assertNull(site.fluids(glass(site), Direction.EAST));
            assertNull(site.items(glass(site), Direction.EAST));
            assertTrue(site.energy(glass(site), Direction.EAST).takes(EnergyType.LIGHT));
            assertFalse(site.energy(glass(site), Direction.EAST).takes(EnergyType.ELECTRICITY));
            assertNull(site.energy(wall(site), Direction.UP));
            assertNotNull(site.fluids(wall(site), Direction.UP));
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var output = site.energy(site.center().relative(side, 9), side);
                assertTrue(output.takes(EnergyType.ELECTRICITY));
                assertFalse(output.takes(EnergyType.LIGHT));
                assertEquals(0, output.insert(EnergyType.LIGHT, 100, 1, false));
            }
        });
    }

    @Test
    void lightStartsItAndThenItGivesElectricity(MinecraftServer server) {
        test(server, site -> {
            for (Direction front : List.of(Direction.SOUTH, Direction.EAST)) {
                var reactor = build(site, front);
                var north = heater(site, Direction.NORTH);
                var west = heater(site, Direction.WEST);
                insertTag(site, reactor, 1);
                assertEquals(4_000, site.fill(wall(site), Direction.UP, "deuterium", 10_000), "Twice what the largest recipe needs");
                site.site().tick(1, reactor);
                assertEquals(DEUTERIUM_LIGHT, reactor.fusion().missingLight());
                assertEquals(2_000, site.fluids(wall(site), Direction.UP).getFluidInTank(0).getAmount(), "The first batch is in");
                site.site().tick(100, reactor);
                assertEquals(MachineActivity.RUNNING, reactor.activity());
                assertEquals(0, reactor.process().state().progress());
                assertEquals(5, site.state(glass(site)).getValue(MultiblockPartBlock.DESIGN));
                assertEquals(0, north.process().energy());

                assertEquals(3, light(site, STRONGEST_LIGHT + 1, 3), "Too strong, so it is lost");
                assertEquals(DEUTERIUM_LIGHT, reactor.fusion().missingLight());
                // A machine that is loaded again still knows what it waits for.
                reactor = (FusionReactorBlockEntity) site.reload(reactor.getBlockPos());
                long packets = DEUTERIUM_LIGHT / STRONGEST_LIGHT;
                assertEquals(packets - 1, light(site, STRONGEST_LIGHT, packets - 1));
                site.site().tick(5, reactor);
                assertEquals(MachineActivity.RUNNING, reactor.activity());
                assertEquals(1, light(site, STRONGEST_LIGHT, 1));
                assertEquals(0, light(site, STRONGEST_LIGHT, 1), "That was enough");

                for (int tick = 1; tick < DEUTERIUM_TICKS; tick++) {
                    site.site().tick(1, reactor);
                    assertEquals(tick, reactor.process().state().progress());
                    assertEquals(POWER, north.process().energy(), "North comes first");
                    assertEquals(0, west.process().energy());
                    site.site().tick(1, north);
                }
                assertEquals(6, site.state(glass(site)).getValue(MultiblockPartBlock.DESIGN));
                assertEquals(2, site.state(site.center().east(9)).getValue(MultiblockPartBlock.DESIGN));
                assertEquals(0, amountOf(site, "tritium"));
                site.site().tick(1, reactor, north);
                assertEquals(500, amountOf(site, "tritium"));
                assertEquals(500, amountOf(site, "helium3"));

                // The same again needs no light. Without the first heater, the second one gets it all.
                site.level().removeBlock(north.getBlockPos(), false);
                site.site().tick(1, reactor);
                assertEquals(1, reactor.process().state().progress());
                assertEquals(POWER, west.process().energy());
                assertEquals(MachineActivity.ACTIVE, reactor.activity());
                site.site().tick(DEUTERIUM_TICKS - 1, reactor);
                assertEquals(1_000, amountOf(site, "tritium"));

                // It was at rest, so the next one needs light again.
                site.site().tick(1, reactor);
                assertEquals(MachineActivity.RUNNING, reactor.activity());
                assertEquals(5, site.state(glass(site)).getValue(MultiblockPartBlock.DESIGN));
                site.fill(wall(site), Direction.UP, "deuterium", 2_000);
                site.site().tick(1, reactor);
                assertEquals(DEUTERIUM_LIGHT, reactor.fusion().missingLight());
                site.level().removeBlock(reactor.getBlockPos(), false);
                site.level().removeBlock(west.getBlockPos(), false);
            }
        });
    }

    @Test
    void aBrokenReactorGoesOnLaterAndAnotherRecipeNeedsNewLight(MinecraftServer server) {
        test(server, site -> {
            var reactor = build(site, Direction.WEST);
            insertTag(site, reactor, 1);
            site.fill(wall(site), Direction.UP, "deuterium", 2_000);
            site.fill(wall(site), Direction.UP, "tritium", 2_000);
            site.site().tick(1, reactor);
            long firstLight = reactor.fusion().missingLight();
            assertTrue(Set.of(DEUTERIUM_LIGHT, (long) TRITIUM_LIGHT).contains(firstLight));
            light(site, 8_192, Math.ceilDiv(firstLight, 8_192));
            site.site().tick(50, reactor);
            assertEquals(50, reactor.process().state().progress());

            BlockPos hole = site.center().offset(0, 2, 7);
            int number = site.part(hole).number();
            site.level().removeBlock(hole, false);
            site.site().tick(100, reactor);
            assertEquals(MachineActivity.INACTIVE, reactor.activity());
            assertNull(site.energy(glass(site), Direction.EAST));
            assertEquals(50, reactor.process().state().progress());
            site.put(hole, number);
            site.site().tick(1, reactor);
            assertEquals(51, reactor.process().state().progress(), "Without new light");

            while (reactor.process().hasJob()) site.site().tick(1, reactor);
            site.site().tick(1, reactor);
            assertEquals(DEUTERIUM_LIGHT + TRITIUM_LIGHT - firstLight, reactor.fusion().missingLight());
            assertEquals(0, reactor.process().state().progress());
        });
    }

    @Test
    void realLasersReachIt(MinecraftServer server) {
        test(server, site -> {
            var reactor = build(site, Direction.NORTH);
            insertTag(site, reactor, 1);
            site.fluids(wall(site), Direction.UP).fill(MultiblockSite.fluid("deuterium", 2_000), FluidAction.EXECUTE);
            site.site().tick(1, reactor);
            BlockPos pos = glass(site).east();
            var laser = site.site().place(pos, "laser/electric/iv", ElectricConverterBlockEntity.class);
            site.level().setBlockAndUpdate(pos, laser.getBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
            assertEquals(1, site.energy(pos, Direction.EAST).insert(EnergyType.ELECTRICITY, 8_192, 1, false));
            site.site().tick(1, laser, reactor);
            assertEquals(DEUTERIUM_LIGHT - 4_096, reactor.fusion().missingLight());
        });
    }
}
