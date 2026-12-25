package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.energy.EnergyType;
import gregtech.machine.GTItemAbilities;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.multiblock.tank.LargeTankBlockEntity;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a plunger empties, how much at once, and what that costs. */
@ExtendWith(EphemeralTestServerProvider.class)
class PlungerTest {
    private static ItemStack plunger() {
        return GTTools.PLUNGER.get().create(ToolMaterials.of("Steel", "Steel"));
    }

    private static boolean use(TestSite site, ItemStack plunger) {
        ServerPlayer player = TestPlayers.holding(site.level, plunger);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit) == InteractionResult.SUCCESS;
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    @Test
    void hasTheNumbersOfTheOriginal(MinecraftServer server) {
        ItemStack plunger = plunger();
        // A quarter of what steel has otherwise.
        assertEquals(512 * 100 / 4, ToolWear.maximum(plunger));
        assertTrue(plunger.canPerformAction(GTItemAbilities.PLUNGE));
        assertTrue(plunger.isCorrectToolForDrops(Blocks.DRAGON_EGG.defaultBlockState()));
        assertFalse(plunger.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()));
        assertEquals(1.25F, ToolTypes.PLUNGER.attackDamage());
    }

    @Test
    void emptiesAPipeAtOnce(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (String name : new String[] {"fluid_pipe/medium/bronze", "fluid_pipe/quadruple/bronze", "fluid_pipe/huge/bronze"}) {
                FluidPipeBlockEntity pipe = site.place(site.center(), name, FluidPipeBlockEntity.class);
                int first = pipe.access(null).fill(fluid("water", 100_000), FluidAction.EXECUTE);
                int second = pipe.type().size().tanks() > 1 ? pipe.access(null).fill(fluid("steam", 500), FluidAction.EXECUTE) : 0;
                ItemStack plunger = plunger();
                assertTrue(use(site, plunger));
                for (int tank = 0; tank < pipe.type().size().tanks(); tank++) assertTrue(pipe.contentOf(tank).isEmpty());
                // Ten thousand litres are as much work as turning a machine.
                assertEquals(Math.ceilDiv(first + second, 100), ToolWear.current(plunger));
                assertFalse(use(site, plunger), "Nothing left");
            }
        });
    }

    @Test
    void emptiesDrumsByTheBucket(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze", BlockEntity.class);
            IFluidHandler tank = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.UP);
            tank.fill(fluid("water", 1500), FluidAction.EXECUTE);
            ItemStack plunger = plunger();
            assertTrue(use(site, plunger));
            assertEquals(10, ToolWear.current(plunger));
            assertEquals(500, tank.getFluidInTank(0).getAmount());
            assertTrue(use(site, plunger()));
            assertTrue(tank.getFluidInTank(0).isEmpty());
            assertFalse(use(site, plunger()));
            assertFalse(drum.isRemoved());
        });
    }

    /** Results go first, so that a machine that is stuck can go on. */
    @Test
    void emptiesMachinesResultsFirst(MinecraftServer server) {
        TestSite.on(server, site -> {
            String mixer = BuiltInRegistries.BLOCK.keySet().stream().map(id -> id.getPath()).filter(path -> path.startsWith("mixer/")).sorted().findFirst().orElseThrow();
            BasicMachineBlockEntity machine = site.place(site.center(), mixer, BasicMachineBlockEntity.class);
            IFluidHandler tanks = machine.fittingFluids(Direction.UP);
            assertEquals(1000, tanks.fill(fluid("water", 1000), FluidAction.EXECUTE));
            var tag = machine.saveWithoutMetadata(server.registryAccess());
            assertTrue(use(site, plunger()));
            assertTrue(tanks.getFluidInTank(tanks.getTanks() - 1).isEmpty());
            assertFalse(use(site, plunger()));
            assertFalse(tag.isEmpty());
        });
    }

    @Test
    void emptiesLargeTanksAndThoseOfOthers(MinecraftServer server) {
        TestSite.on(server, site -> {
            String name = BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof gregtech.machine.multiblock.tank.LargeTankBlock)
                    .map(block -> BuiltInRegistries.BLOCK.getKey(block).getPath()).findFirst().orElseThrow();
            LargeTankBlockEntity tank = site.place(site.center(), name, LargeTankBlockEntity.class);
            tank.partFluids(site.center(), null).fill(fluid("water", 2500), FluidAction.EXECUTE);
            assertTrue(use(site, plunger()));
            assertEquals(1500, tank.contents().getAmount());

            // Cauldrons of vanilla only give whole buckets.
            site.level.setBlockAndUpdate(site.center(), Blocks.AIR.defaultBlockState());
            assertFalse(use(site, plunger()));
        });
    }
}
