package gregtech.machine.tank.small;

import gregtech.TestPlayers;
import gregtech.fluid.FluidContainers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSmallTanks;
import gregtech.registry.GTTanks;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cups, jugs, thermos cans, gas cylinders and nozzles, in the hand and in the world. */
@ExtendWith(EphemeralTestServerProvider.class)
class SmallTanksTest {
    private static final int CUP = 32_739;
    private static final int JUG = 32_740;
    private static final int THERMOS = 32_737;
    private static final int TUNGSTEN_THERMOS = 32_113;
    private static final int CYLINDER = 32_055;
    private static final int NOZZLE = 32_746;
    private static final int CAP_NOZZLE = 32_058;

    private static ItemStack stack(int id) {
        return GTSmallTanks.byId().get(id).toStack();
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static ItemStack full(int id, String fluid, int amount) {
        return FluidContainers.fill(stack(id), fluid(fluid, amount)).orElseThrow().container();
    }

    private static boolean accepts(int id, String fluid) {
        return FluidContainers.fill(stack(id), fluid(fluid, 100)).isPresent();
    }

    @Test
    void allAreThereWithTheirLimits(MinecraftServer server) {
        assertEquals(8, GTSmallTanks.containers().size());
        assertEquals(12, GTSmallTanks.nozzles().size());
        GTSmallTanks.byId().forEach((id, block) -> assertEquals(List.of(block.asItem()), List.copyOf(OldItems.find(OldItems.MACHINES, id))));
        assertEquals(250, FluidContainers.contentsOf(full(CUP, "milk", 9000)).getAmount());
        assertEquals(2000, FluidContainers.contentsOf(full(JUG, "milk", 9000)).getAmount());
        assertEquals(4000, FluidContainers.contentsOf(full(THERMOS, "milk", 9000)).getAmount());
        assertEquals(8000, FluidContainers.contentsOf(full(CYLINDER, "helium", 9000)).getAmount());
        assertTrue(!accepts(CYLINDER, "water") && !accepts(THERMOS, "helium") && !accepts(JUG, "sulfuricacid"));
        // Temperature is what thermos cans of tungsten are for.
        assertTrue(!accepts(THERMOS, "lava") && accepts(TUNGSTEN_THERMOS, "lava"));
        assertEquals(1, full(CUP, "milk", 250).getMaxStackSize());
        assertEquals(16, stack(CUP).getMaxStackSize());
        assertTrue(ItemStack.matches(stack(CUP), FluidContainers.drain(full(CUP, "milk", 250), 250).orElseThrow()));
    }

    private static ItemStack click(TestSite site, BlockPos pos, Direction side, double height, ItemStack held, boolean sneaks) {
        ServerPlayer player = TestPlayers.holding(site.level, held);
        player.getFoodData().setFoodLevel(10);
        player.setShiftKeyDown(sneaks);
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(pos).add(0, height, 0), side, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem();
    }

    private static SmallContainerBlockEntity put(TestSite site, ItemStack stack) {
        site.level.setBlockAndUpdate(site.center(), Blocks.AIR.defaultBlockState());
        BlockPos ground = site.center().below();
        site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        assertTrue(click(site, ground, Direction.UP, 1, stack, true).isEmpty());
        return (SmallContainerBlockEntity) site.level.getBlockEntity(site.center());
    }

    @Test
    void theyWorkAsBlocks(MinecraftServer server) {
        TestSite.on(server, site -> {
            SmallContainerBlockEntity jug = put(site, full(JUG, "milk", 1000));
            assertEquals(1000, jug.fluid().getAmount());
            assertNull(site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.UP), "Pipes cannot reach it");
            click(site, site.center(), Direction.NORTH, 0.5, ItemStack.EMPTY, false);
            assertEquals(1000, jug.fluid().getAmount(), "One drinks from the top");
            click(site, site.center(), Direction.UP, 0.9, ItemStack.EMPTY, false);
            assertEquals(750, jug.fluid().getAmount());
            click(site, site.center(), Direction.UP, 0.9, new ItemStack(Items.STICK), false);
            assertEquals(500, jug.fluid().getAmount());
            ItemStack bottle = click(site, site.center(), Direction.UP, 0.9, new ItemStack(Items.GLASS_BOTTLE), false);
            assertEquals(250, FluidContainers.contentsOf(bottle).getAmount());
            assertEquals(250, jug.fluid().getAmount());
            assertTrue(click(site, site.center(), Direction.UP, 0.9, bottle, false).is(Items.GLASS_BOTTLE));
            assertEquals(500, jug.fluid().getAmount());
            List<ItemStack> drops = Block.getDrops(site.level.getBlockState(site.center()), site.level, site.center(), jug);
            assertEquals(500, FluidContainers.contentsOf(drops.getFirst()).getAmount());
            assertEquals(500, jug.plunge());
            assertTrue(jug.fluid().isEmpty());
        });
    }

    @Test
    void aGaugeLimitsWhatGoesIn(MinecraftServer server) {
        TestSite.on(server, site -> {
            SmallContainerBlockEntity cylinder = put(site, stack(CYLINDER));
            int[] changes = {-500, -100, -50, -10, 10, 50, 100, 500};
            for (int i = 0; i < changes.length; i++) {
                cylinder.setLimit(4000);
                click(site, site.center(), Direction.WEST, (2 * i + 1) / 16.0, ItemStack.EMPTY, false);
                assertEquals(4000 + changes[i], cylinder.limit());
                click(site, site.center(), Direction.WEST, (2 * i + 1) / 16.0, ItemStack.EMPTY, true);
                assertEquals(4000 + changes[i] + changes[i] / 10, cylinder.limit());
            }
            cylinder.setLimit(-5);
            assertEquals(1, cylinder.limit());
            cylinder.setLimit(3000);
            assertEquals(3000, cylinder.fill(fluid("helium", 5000)));
            assertEquals(0, cylinder.pourIn(fluid("helium", 100)));
            ItemStack drop = Block.getDrops(site.level.getBlockState(site.center()), site.level, site.center(), cylinder).getFirst();
            assertEquals(3000, SmallContainerItem.fluidAccess(drop).getTankCapacity(0));
        });
    }

    @Test
    void nozzlesMoveGasBetweenDrumsAndCylinders(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos nozzle = site.center();
            BlockPos drum = nozzle.north();
            site.level.setBlockAndUpdate(drum, GTTanks.barrels().stream().filter(block -> block.getId().getPath().equals("drum/stainless_steel")
                    || block.getId().getPath().equals("drum/stainless")).findFirst().orElseThrow().get().defaultBlockState());
            IFluidHandler tank = site.level.getCapability(Capabilities.FluidHandler.BLOCK, drum, Direction.SOUTH);
            assertNotNull(tank);
            assertEquals(9000, tank.fill(fluid("helium", 9000), FluidAction.EXECUTE));
            site.level.setBlockAndUpdate(nozzle, block(NOZZLE).defaultBlockState().setValue(NozzleBlock.FACING, Direction.NORTH));
            ItemStack cylinder = click(site, nozzle, Direction.SOUTH, 0.3, stack(CYLINDER), false);
            assertEquals(8000, FluidContainers.contentsOf(cylinder).getAmount());
            assertEquals(1000, tank.getFluidInTank(0).getAmount());

            site.level.setBlockAndUpdate(nozzle, block(CAP_NOZZLE).defaultBlockState().setValue(NozzleBlock.FACING, Direction.NORTH));
            cylinder = click(site, nozzle, Direction.SOUTH, 0.3, cylinder, false);
            assertTrue(FluidContainers.contentsOf(cylinder).isEmpty());
            assertEquals(9000, tank.getFluidInTank(0).getAmount());
            // Neither of them is for liquids.
            assertTrue(click(site, nozzle, Direction.SOUTH, 0.3, new ItemStack(Items.WATER_BUCKET), false).is(Items.WATER_BUCKET));
        });
    }

    private static Block block(int id) {
        return GTSmallTanks.byId().get(id).get();
    }

    @Test
    void aJugFillsCauldronsAndAFunnelFillsAThermosCan(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.CAULDRON.defaultBlockState());
            ItemStack jug = click(site, site.center(), Direction.UP, 1, full(JUG, "water", 700), false);
            assertEquals(2, site.level.getBlockState(site.center()).getValue(LayeredCauldronBlock.LEVEL));
            assertEquals(700 - 667, FluidContainers.contentsOf(jug).getAmount());
            SmallContainerBlockEntity thermos = put(site, stack(THERMOS));
            assertNull(thermos.fittingFluids(Direction.NORTH));
            assertEquals(1000, thermos.fittingFluids(Direction.UP).fill(fluid("milk", 1000), FluidAction.SIMULATE));
            assertTrue(thermos.fluid().isEmpty());
            assertEquals(4000, thermos.fittingFluids(Direction.UP).fill(fluid("milk", 5000), FluidAction.EXECUTE));
            assertEquals(4000, thermos.fluid().getAmount());
        });
    }
}
