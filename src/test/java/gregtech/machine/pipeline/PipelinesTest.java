package gregtech.machine.pipeline;

import gregtech.TestPlayers;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPipelines;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Long distance pipelines and pumps in a world. */
@ExtendWith(EphemeralTestServerProvider.class)
class PipelinesTest {
    private static void set(TestSite site, BlockPos pos, Block block) {
        site.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Seven blocks from west to east: an end, five blocks of pipeline, and the other end, both pointing west. */
    private static BlockPos build(TestSite site, boolean isForItems, int kind) {
        BlockPos start = site.center().west(3);
        Block end = (isForItems ? GTPipelines.itemEnd() : GTPipelines.fluidEnd()).get();
        for (BlockPos pos : new BlockPos[] {start, start.east(6)}) {
            site.level.setBlock(pos, end.defaultBlockState().setValue(PipelineEndBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
            // The game does this at the start of its next tick, which the test server does not have.
            site.level.getBlockEntity(pos).onLoad();
        }
        for (int i = 1; i < 6; i++) set(site, start.east(i), GTPipelines.pipelines().get(kind).get());
        return start;
    }

    @Test
    void itemsComeOutBehindTheOtherEnd(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos start = build(site, true, 0);
            BlockPos goal = start.east(7);
            set(site, goal, Blocks.CHEST);
            ChestBlockEntity chest = (ChestBlockEntity) site.level.getBlockEntity(goal);
            IItemHandler slots = site.level.getCapability(Capabilities.ItemHandler.BLOCK, start, Direction.UP);
            assertEquals(27, slots.getSlots());
            assertTrue(slots.insertItem(5, new ItemStack(Items.APPLE, 9), false).isEmpty());
            assertEquals(9, chest.getItem(5).getCount());
            assertTrue(slots.extractItem(5, 1, false).isEmpty(), "Nothing comes back");
            IItemHandler back = site.level.getCapability(Capabilities.ItemHandler.BLOCK, start.east(6), Direction.UP);
            assertEquals(0, back.getSlots(), "The target cannot send");

            set(site, start.east(3), Blocks.AIR);
            assertEquals(0, slots.getSlots(), "Cut in the middle");
            assertEquals(4, slots.insertItem(0, new ItemStack(Items.APPLE, 4), false).getCount());
            set(site, start.east(3), GTPipelines.pipelines().getFirst().get());
            assertEquals(27, slots.getSlots());
            ((ItemPipelineEndBlockEntity) site.level.getBlockEntity(start)).switchOn(false);
            assertEquals(0, slots.getSlots());
        });
    }

    @Test
    void aSoftHammerFindsAnEndThatCameLater(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos start = build(site, true, 0);
            var state = site.level.getBlockState(start.east(6));
            set(site, start.east(6), Blocks.AIR);
            set(site, start.east(7), Blocks.CHEST);
            IItemHandler slots = site.level.getCapability(Capabilities.ItemHandler.BLOCK, start, Direction.UP);
            assertEquals(0, slots.getSlots());
            site.level.setBlock(start.east(6), state, Block.UPDATE_CLIENTS);
            assertEquals(0, slots.getSlots());
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.SOFT_HAMMER.get().create(ToolMaterials.of("Rubber", "Steel")));
            player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(start), Direction.UP, start, false));
            assertEquals(27, slots.getSlots());
        });
    }

    @Test
    void fluidsMustNotBeTooHot(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos start = build(site, false, 1);
            assertEquals(1943, GTPipelines.pipelines().get(1).get().maxTemperature());
            site.place(start.east(7), "drum/stainless_steel", BlockEntity.class);
            IFluidHandler tanks = site.level.getCapability(Capabilities.FluidHandler.BLOCK, start, Direction.UP);
            assertEquals(1000, tanks.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE));
            IFluidHandler drum = site.level.getCapability(Capabilities.FluidHandler.BLOCK, start.east(7), Direction.UP);
            assertEquals(1000, drum.getFluidInTank(0).getAmount());
            assertEquals(0, tanks.fill(new FluidStack(GTFluids.get("molten.tungsten"), 1000), FluidAction.SIMULATE));
            assertTrue(tanks.drain(1000, FluidAction.EXECUTE).isEmpty());
        });
    }

    @Test
    void itemsAndFluidsNeedTheirOwnPipelines(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos start = build(site, true, 1);
            set(site, start.east(7), Blocks.CHEST);
            assertEquals(0, site.level.getCapability(Capabilities.ItemHandler.BLOCK, start, Direction.UP).getSlots());
        });
    }

    @Test
    void aPumpEmptiesAPool(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos middle = site.center();
            // A pool of glass, five blocks wide and two deep, with a plant and a wet stair in it.
            BlockPos.betweenClosed(middle.offset(-3, -3, -3), middle.offset(3, -1, 3)).forEach(pos -> set(site, pos, Blocks.GLASS));
            BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, -1, 2)).forEach(pos -> set(site, pos, Blocks.WATER));
            set(site, middle.offset(2, -2, 2), Blocks.SEAGRASS);
            site.level.setBlock(middle.offset(-2, -2, 2), Blocks.OAK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.WATERLOGGED, true), Block.UPDATE_CLIENTS);
            // It only looks for more above, so it has to stand at the bottom.
            BlockPos bottom = middle.below(3);
            PumpBlockEntity pump = site.place(bottom, "pump/bronze", PumpBlockEntity.class);
            site.level.setBlock(bottom, pump.getBlockState().setValue(PumpBlock.FACING, Direction.UP), Block.UPDATE_CLIENTS);
            site.place(bottom.east(), "drum/stainless_steel", BlockEntity.class);
            IFluidHandler drum = site.level.getCapability(Capabilities.FluidHandler.BLOCK, bottom.east(), Direction.WEST);

            assertNull(site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, bottom, Direction.EAST));
            EnergyReceiver shaft = site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, bottom, Direction.DOWN);
            assertTrue(shaft.takes(EnergyType.ROTATION));
            for (int i = 0; i < 300; i++) {
                shaft.insert(EnergyType.ROTATION, 32, 1000, false);
                site.tick(1, pump);
            }
            int left = 0;
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, -1, 2))) {
                if (!site.level.getFluidState(pos).isEmpty()) left++;
            }
            assertEquals(0, left);
            assertEquals(50_000, drum.getFluidInTank(0).getAmount() + pump.getFluidInTank(0).getAmount());
            assertTrue(site.level.getBlockState(middle.offset(-2, -2, 2)).is(Blocks.OAK_STAIRS));
            assertTrue(site.level.getBlockState(middle.offset(-3, -2, 0)).is(Blocks.GLASS));
            assertFalse(pump.fill(new FluidStack(Fluids.WATER, 1), FluidAction.SIMULATE) > 0);
        });
    }
}
