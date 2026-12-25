package gregtech.machine.multiblock.tank;

import gregtech.GregTech;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.tank.LargeTank;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTTools;
import gregtech.registry.LargeTanks;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Large tanks in the world. LargeSpecialMachinesTest compares their rules with the original's code. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargeTankTest {
    private static final int WOOD = 17001;
    private static final int SMALL_STEEL = 17002;
    private static final int LARGE_INVAR = 17047;

    @Test
    void allFormInEveryDirectionWithTheirPorts(MinecraftServer server) {
        assertEquals(25, LargeTanks.tanks().size());
        assertEquals("multiblock/small_tank/wood", GTMultiblocks.mains().get(WOOD).getId().getPath());
        assertEquals("multiblock/large_dense_tank/adamantium", GTMultiblocks.mains().get(17065).getId().getPath());
        MultiblockSite.on(server, site -> {
            for (var block : LargeTanks.tanks()) {
                int number = block.get().definition().id();
                for (Direction front : Direction.values()) {
                    site.clear();
                    LargeTankBlockEntity tank = build(site, number, front);
                    assertTrue(tank.formation().isFormed(), number + " " + front);
                }
                assertEquals(block.get().definition().parameters().getLong("gt.tankcap"), site.fluids(site.center(), Direction.UP).getTankCapacity(0));
            }
            assertEquals(2_048_000_000, ((LargeTankBlock) GTMultiblocks.mains().get(17065).get()).capacity());
        });
    }

    @Test
    void anyPartTakesAndGivesButTheMainBlockOnlyGives(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            build(site, SMALL_STEEL, Direction.NORTH);
            List<BlockPos> parts = new ArrayList<>();
            MultiblockSite.forEachPart(SMALL_STEEL, site.center(), Direction.NORTH, (pos, part) -> parts.add(pos));
            for (BlockPos part : parts) {
                for (Direction side : Direction.values()) assertEquals(10, site.fill(part, side, "water", 10));
            }
            int all = 25 * 6 * 10;
            for (Direction side : Direction.values()) {
                assertEquals(0, site.fill(site.center(), side, "water", 10));
                assertEquals(1, site.fluids(site.center(), side).drain(1, FluidAction.EXECUTE).getAmount());
            }
            assertEquals(all - 6, site.fluids(parts.getFirst(), Direction.UP).drain(5000, FluidAction.EXECUTE).getAmount());
        });
    }

    /** A pipe at the back fills it, and the main block fills the one at its front. */
    @Test
    void oneOfEachSizeIsFilledThroughAPipeAndEmptiedThroughAnother(MinecraftServer server) {
        for (int number : new int[] {SMALL_STEEL, 17022, LARGE_INVAR, 17067}) {
            MultiblockSite.on(server, site -> {
                LargeTankBlockEntity tank = build(site, number, Direction.NORTH);
                int length = number > 17040 ? 5 : 3;
                FluidPipeBlockEntity in = pipe(site, site.center().south(length), Direction.NORTH);
                FluidPipeBlockEntity out = pipe(site, site.center().north(), Direction.SOUTH);
                assertEquals(900, in.access(null).fill(MultiblockSite.fluid("water", 1000), FluidAction.EXECUTE));
                FluidPipeTicker.tick(site.level());
                int arrived = tank.contents().getAmount();
                assertTrue(arrived > 0, "The first tick already brings something");
                for (int i = 0; i < 20; i++) FluidPipeTicker.tick(site.level());
                assertEquals(900, tank.contents().getAmount());
                site.site().tick(1, tank);
                assertEquals(0, tank.contents().getAmount(), "All of it goes at once");
                assertEquals(900, out.amountIn(0));

                // More than the pipe holds.
                site.fill(site.center().above(), Direction.UP, "water", 5000);
                site.site().tick(1, tank);
                assertEquals(5000, tank.contents().getAmount(), "The pipe is still full");
                out.access(Direction.SOUTH).drain(MultiblockSite.fluid("water", 100), FluidAction.EXECUTE);
                site.site().tick(1, tank);
                assertEquals(4900, tank.contents().getAmount());
            });
        }
    }

    @Test
    void nothingFlowsAgainstGravity(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (var expected : List.of(new Flow(Direction.UP, "water", false), new Flow(Direction.DOWN, "water", true),
                    new Flow(Direction.UP, "steam", true), new Flow(Direction.DOWN, "steam", true), new Flow(Direction.EAST, "water", true))) {
                site.clear();
                LargeTankBlockEntity tank = build(site, SMALL_STEEL, expected.front);
                pipe(site, site.center().relative(expected.front), expected.front.getOpposite());
                BlockPos part = site.center().relative(expected.front.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP);
                assertEquals(500, site.fill(part, Direction.NORTH, expected.fluid, 500));
                site.site().tick(1, tank);
                assertEquals(expected.flows ? 0 : 500, tank.contents().getAmount(), expected.toString());
            }
        });
    }

    private record Flow(Direction front, String fluid, boolean flows) {}

    @Test
    void woodLosesGasWithoutHarm(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            LargeTankBlockEntity tank = build(site, WOOD, Direction.NORTH);
            assertEquals(1000, site.fill(site.center().above(), Direction.UP, "nitrogen", 1000), "It takes whatever comes");
            assertEquals(1000, tank.contents().getAmount());
            site.site().tick(1, tank);
            assertTrue(tank.contents().isEmpty());
            assertTrue(tank.formation().isFormed());
            // Water is simple, so it stays.
            site.fill(site.center().above(), Direction.UP, "water", 1000);
            site.site().tick(50, tank);
            assertEquals(1000, tank.contents().getAmount());
        });
    }

    @Test
    void acidEatsHolesIntoWoodAndNotIntoStainlessSteel(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            LargeTankBlockEntity steel = build(site, SMALL_STEEL, Direction.NORTH);
            site.fill(site.center().above(), Direction.UP, "sulfuricacid", 1000);
            site.site().tick(20, steel);
            assertEquals(1000, steel.contents().getAmount());

            site.clear();
            LargeTankBlockEntity wood = build(site, WOOD, Direction.NORTH);
            site.fill(site.center().above(), Direction.UP, "sulfuricacid", 1000);
            List<?> dropped = site.site().itemsDroppedBy(() -> site.site().tick(1, wood));
            assertEquals(0, dropped.size());
            assertTrue(site.state(site.center()).isAir(), "The main block is always gone");
            int left = partsLeft(site, WOOD);
            assertTrue(left > 5 && left < 25, "About a third is gone: " + left);
        });
    }

    @Test
    void lavaBurnsASmallWoodenTankAndRunsOut(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (int amount : new int[] {999, 1000}) {
                site.clear();
                LargeTankBlockEntity wood = build(site, WOOD, Direction.NORTH);
                site.fill(site.center().above(), Direction.UP, "lava", amount);
                site.site().tick(1, wood);
                assertFalse(site.state(site.center()).is(GTMultiblocks.mains().get(WOOD).get()));
                assertEquals(amount == 1000, site.state(site.center().south()).is(Blocks.LAVA) && site.state(site.center().south()).getFluidState().isSource());
                int left = partsLeft(site, WOOD);
                assertTrue(left > 8 && left < 25, "About a quarter burns: " + left);
            }
        });
    }

    @Test
    void aLargeTankThatMeltsLeavesNoLava(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            LargeTankBlockEntity tank = build(site, LARGE_INVAR, Direction.UP);
            // Nothing that exists melts invar but plasma, which is also far too hot.
            site.fill(site.center().east(), Direction.UP, "heliumplasma", 2000);
            site.site().tick(1, tank);
            assertFalse(site.state(site.center()).is(GTMultiblocks.mains().get(LARGE_INVAR).get()));
            assertFalse(site.state(site.center().below(2)).is(Blocks.LAVA));
            int left = partsLeft(site, LARGE_INVAR);
            assertTrue(left > 50 && left < 97, "About a quarter burns: " + left);
        });
    }

    @Test
    void contentsStayWithoutAPartAndAreLostWithTheMainBlock(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            LargeTankBlockEntity tank = build(site, WOOD, Direction.NORTH);
            pipe(site, site.center().north(), Direction.SOUTH);
            BlockPos hole = site.center().above();
            BlockPos other = site.center().below();
            site.fill(hole, Direction.UP, "nitrogen", 700);
            site.level().removeBlock(hole, false);
            site.site().tick(30, tank);
            assertEquals(700, tank.contents().getAmount(), "An incomplete tank does nothing, not even leak");
            assertEquals(0, site.fill(other, Direction.DOWN, "nitrogen", 5));
            assertEquals(1, site.fluids(site.center(), Direction.UP).drain(1, FluidAction.EXECUTE).getAmount(), "A tap still works");
            site.put(hole, 18001);
            site.site().tick(1, tank);
            assertTrue(tank.contents().isEmpty(), "Now it leaks");

            site.fill(hole, Direction.UP, "water", 700);
            LargeTankBlockEntity loaded = (LargeTankBlockEntity) site.reload(site.center());
            assertEquals(700, loaded.contents().getAmount());
            List<?> dropped = site.site().itemsDroppedBy(() -> site.level().destroyBlock(site.center(), true));
            assertEquals(1, dropped.size());
            LargeTankBlockEntity again = site.main(WOOD, site.center(), Direction.NORTH, LargeTankBlockEntity.class);
            assertTrue(again.formation().check());
            assertTrue(again.contents().isEmpty());
        });
    }

    @Test
    void funnelsFillTheMainBlockAndTapsEmptyIt(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            LargeTankBlockEntity tank = build(site, WOOD, Direction.UP);
            BlockPos spot = site.center().above();
            Block funnel = block("funnel/ceramic");
            site.level().setBlockAndUpdate(spot, funnel.defaultBlockState().setValue(BlockStateProperties.FACING_HOPPER, Direction.DOWN));
            ServerPlayer player = site.player(new ItemStack(Items.WATER_BUCKET));
            click(site, player, spot);
            assertTrue(player.getMainHandItem().is(Items.BUCKET));
            assertEquals(1000, tank.contents().getAmount());

            BlockPos beside = site.center().east(2);
            site.level().setBlockAndUpdate(beside, block("tap/ceramic").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
            click(site, player, beside);
            assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET));
            assertTrue(tank.contents().isEmpty());
        });
    }

    @Test
    void instrumentsWorkOnEveryPart(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            build(site, SMALL_STEEL, Direction.NORTH);
            BlockPos part = site.center().south().above();
            use(site, GTTools.THERMOMETER.toStack(), part);
            assertEquals(List.of(Component.translatable("message.gregtech.temperature", 293).getString()), site.messages());
            site.fill(part, Direction.UP, "lava", 1500);
            ItemStack glass = GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Steel", "Steel"));
            for (BlockPos pos : List.of(part, site.center())) {
                use(site, GTTools.THERMOMETER.toStack(), pos);
                assertEquals(List.of(Component.translatable("message.gregtech.temperature", 1300).getString()), site.messages());
                use(site, glass, pos);
                assertEquals(List.of(LargeTank.describe(MultiblockSite.fluid("lava", 1500), 1500, 1_728_000).getString()), site.messages());
            }
            site.level().removeBlock(site.center().below(), false);
            use(site, glass, part);
            assertEquals(List.of(Component.translatable("message.gregtech.multiblock.not_formed").getString()), site.messages());
        });
    }

    private static LargeTankBlockEntity build(MultiblockSite site, int number, Direction front) {
        return site.build(number, site.center(), front, LargeTankBlockEntity.class);
    }

    private static int partsLeft(MultiblockSite site, int number) {
        List<BlockPos> left = new ArrayList<>();
        // The main block is gone, but the front was to the north or up.
        Direction front = number == LARGE_INVAR ? Direction.UP : Direction.NORTH;
        MultiblockSite.forEachPart(number, site.center(), front, (pos, part) -> {
            if (part.numbers().stream().anyMatch(wall -> site.state(pos).is(GTMultiblocks.part(wall)))) left.add(pos);
        });
        return left.size();
    }

    private static FluidPipeBlockEntity pipe(MultiblockSite site, BlockPos pos, Direction side) {
        BlockState state = ConnectorBlock.withConnection(block("fluid_pipe/medium/bronze").defaultBlockState(), side, true);
        site.level().setBlock(pos, state, Block.UPDATE_CLIENTS);
        FluidPipeBlockEntity pipe = (FluidPipeBlockEntity) site.level().getBlockEntity(pos);
        pipe.onLoad();
        return pipe;
    }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(path));
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
    }

    private static void click(MultiblockSite site, ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, site.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit(pos));
    }

    private static void use(MultiblockSite site, ItemStack tool, BlockPos pos) {
        site.messages().clear();
        ServerPlayer player = site.player(tool);
        player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(pos)));
    }
}
