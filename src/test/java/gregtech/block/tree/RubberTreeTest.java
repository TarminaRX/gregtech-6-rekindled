package gregtech.block.tree;

import gregtech.machine.TestSite;
import gregtech.TestPlayers;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rubber trees in the world, from the sapling to the resin. */
@ExtendWith(EphemeralTestServerProvider.class)
class RubberTreeTest {
    /** Low enough that the whole tree is inside the space that every test clears. */
    private static BlockPos root(TestSite site) {
        return site.center().below(4);
    }

    private static TreeBlocks tree() {
        return GTTrees.get(TreeTypes.RUBBER);
    }

    private static void plant(TestSite site) {
        site.level.setBlockAndUpdate(root(site).below(), Blocks.DIRT.defaultBlockState());
        site.level.setBlockAndUpdate(root(site), tree().sapling().get().defaultBlockState());
    }

    /** Grows without luck, like the second successful bone meal. */
    private static boolean grow(TestSite site, RandomSource random) {
        BlockState ready = tree().sapling().get().defaultBlockState().setValue(SaplingBlock.STAGE, 1);
        site.level.setBlockAndUpdate(root(site), ready);
        tree().sapling().get().advanceTree(site.level, root(site), ready, random);
        return tree().isTrunk(site.level.getBlockState(root(site)));
    }

    private static int height(TestSite site) {
        int height = 0;
        while (isTrunkOrHole(site.level.getBlockState(root(site).above(height)))) height++;
        return height;
    }

    private static boolean isTrunkOrHole(BlockState state) {
        return tree().isTrunk(state) || state.is(GTTrees.RUBBER_RESIN_HOLE.get());
    }

    @Test
    void aSaplingGrowsInTwoSteps(MinecraftServer server) {
        TestSite.on(server, site -> {
            plant(site);
            BlockState sapling = site.level.getBlockState(root(site));
            assertTrue(tree().sapling().get().isValidBonemealTarget(site.level, root(site), sapling));
            tree().sapling().get().performBonemeal(site.level, site.level.random, root(site), sapling);
            assertEquals(1, site.level.getBlockState(root(site)).getValue(SaplingBlock.STAGE));
            tree().sapling().get().performBonemeal(site.level, site.level.random, root(site), site.level.getBlockState(root(site)));
            assertTrue(tree().isTrunk(site.level.getBlockState(root(site))));
        });
    }

    /** The numbers come from the loops of {@code BlockTreeSaplingAB.grow}: 2 + 8 + 12 + 20 + 20 + 24 leaves. */
    @Test
    void treesHaveSevenToNineLogsAnd86Leaves(MinecraftServer server) {
        TestSite.on(server, site -> {
            Map<Integer, Integer> heights = new HashMap<>();
            for (int seed = 0; seed < 60; seed++) {
                plant(site);
                assertTrue(grow(site, RandomSource.create(seed)));
                int height = height(site);
                heights.merge(height, 1, Integer::sum);
                int[] leaves = new int[8];
                int holes = 0;
                for (BlockPos pos : BlockPos.betweenClosed(root(site).offset(-4, 0, -4), root(site).offset(4, 11, 4))) {
                    BlockState state = site.level.getBlockState(pos);
                    if (state.is(GTTrees.RUBBER_RESIN_HOLE.get())) {
                        holes++;
                        int hole = pos.getY() - root(site).getY();
                        assertTrue(hole >= 1 && height - hole > 5, height + " logs, hole at " + hole);
                    }
                    if (!state.is(tree().leaves().get())) continue;
                    assertFalse(state.getValue(TreeLeavesBlock.PERSISTENT));
                    leaves[root(site).getY() + height + 1 - pos.getY()]++;
                }
                assertEquals(List.of(1, 1, 8, 12, 20, 20, 24, 0), Arrays.stream(leaves).boxed().toList(), "from the top");
                assertTrue(holes <= 1);
                clearTree(site);
            }
            assertEquals(Set.of(7, 8, 9), heights.keySet());
        });
    }

    @Test
    void aLowCeilingKeepsItSmall(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (int ceiling = 5; ceiling <= 9; ceiling++) {
                plant(site);
                site.level.setBlockAndUpdate(root(site).above(ceiling), Blocks.STONE.defaultBlockState());
                assertEquals(ceiling >= 8, grow(site, RandomSource.create(ceiling)), "ceiling " + ceiling);
                if (ceiling < 8) assertTrue(site.level.getBlockState(root(site)).is(tree().sapling().get()), "The sapling is still there");
                if (ceiling == 8) assertEquals(7, height(site));
                clearTree(site);
            }
            // Something solid next to the trunk is in the way as well, but glass is not.
            for (Block obstacle : List.of(Blocks.STONE, Blocks.GLASS)) {
                plant(site);
                for (int y = 2; y <= 4; y++) site.level.setBlockAndUpdate(root(site).offset(1, y, 1), obstacle.defaultBlockState());
                assertEquals(obstacle == Blocks.GLASS, grow(site, RandomSource.create(1)));
                clearTree(site);
            }
        });
    }

    /** Whoever has no hole within 256 blocks always gets one. After that it is a matter of luck. */
    @Test
    void theFirstTreeAlwaysHasAHole(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (int seed = 0; seed < 20; seed++) {
                plant(site);
                grow(site, RandomSource.create(seed));
                assertTrue(hole(site) != null, "seed " + seed);
                clearTree(site);
            }
            BlockPos far = site.center().offset(4, 4, 4);
            site.level.setBlockAndUpdate(far, GTTrees.RUBBER_RESIN_HOLE.get().defaultBlockState());
            site.level.getBlockEntity(far).onLoad();
            int withHole = 0;
            for (int seed = 0; seed < 200; seed++) {
                plant(site);
                grow(site, RandomSource.create(seed));
                if (hole(site) != null) withHole++;
                clearTree(site);
            }
            // One, two or three logs are low enough, and each has an even chance: 1/2, 3/4 and 7/8 on average.
            assertTrue(withHole > 115 && withHole < 170, withHole + " of 200");
        });
    }

    @Test
    void leavesFallWithoutTheirLogs(MinecraftServer server) {
        TestSite.on(server, site -> {
            plant(site);
            grow(site, RandomSource.create(3));
            BlockPos top = root(site).above(height(site));
            BlockPos placed = root(site).offset(3, 1, 0);
            site.level.setBlockAndUpdate(placed, tree().leaves().get().defaultBlockState().setValue(TreeLeavesBlock.PERSISTENT, true));

            // One log less does nothing, because the others are near enough.
            site.level.removeBlock(root(site), false);
            fallLeaves(site);
            assertEquals(86, countLeaves(site));
            for (int y = 1; y < 10; y++) {
                if (isTrunkOrHole(site.level.getBlockState(root(site).above(y)))) site.level.removeBlock(root(site).above(y), false);
            }
            assertTrue(site.level.getBlockTicks().hasScheduledTick(top, tree().leaves().get()), "They take a while");
            fallLeaves(site);
            assertEquals(0, countLeaves(site));
            assertTrue(site.level.getBlockState(placed).is(tree().leaves().get()), "What a player has placed stays");
        });
    }

    /** One log carries leaves up to two blocks to each side and two blocks above it, but none below. */
    @Test
    void oneLogIsEnoughForTheLeavesAroundIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), tree().bark().get().defaultBlockState());
            BlockState leaves = tree().leaves().get().defaultBlockState();
            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-3, -1, -3), site.center().offset(3, 3, 3))) {
                if (!pos.equals(site.center())) site.level.setBlock(pos, leaves, Block.UPDATE_CLIENTS);
            }
            fallLeaves(site);
            assertEquals(5 * 5 * 3 - 1, countLeaves(site));
        });
    }

    @Test
    void leavesGiveSaplingsLikeInTheOriginal(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(Set.of("1 leaves/rubber"), drops(site.level, tree().leaves().get(), new ItemStack(Items.SHEARS)).keySet());
            assertEquals(Set.of("1 leaves/rubber"), drops(site.level, tree().leaves().get(), enchanted(site.level, Enchantments.SILK_TOUCH, 1)).keySet());
            int[] oneIn = {50, 40, 30, 10, 5, 5};
            for (int fortune = 0; fortune < oneIn.length; fortune++) {
                ItemStack tool = fortune == 0 ? ItemStack.EMPTY : enchanted(site.level, Enchantments.FORTUNE, fortune);
                Map<String, Integer> drops = drops(site.level, tree().leaves().get(), tool);
                assertEquals(Set.of("1 sapling/rubber"), drops.keySet());
                assertEquals(1.0 / oneIn[fortune], drops.get("1 sapling/rubber") / 20_000.0, 0.012, "fortune " + fortune);
            }
            for (Block log : List.of(tree().log().get(), tree().bark().get(), GTTrees.RUBBER_RESIN_HOLE.get())) {
                assertEquals(Set.of("1 log/rubber"), drops(site.level, log, ItemStack.EMPTY).keySet());
            }
        });
    }

    @Test
    void resinComesBackWhileTheTreeIsHealthy(MinecraftServer server) {
        TestSite.on(server, site -> {
            ResinHoleBlockEntity hole = treeWithHole(site);
            BlockPos pos = hole.getBlockPos();
            assertEquals(86, ResinHoleBlockEntity.countLeaves(site.level, pos));
            assertFalse(site.level.getBlockState(pos).getValue(ResinHoleBlock.HAS_RESIN));
            site.tick(599, hole);
            assertFalse(site.level.getBlockState(pos).getValue(ResinHoleBlock.HAS_RESIN));
            // One in ten every half minute.
            int filled = 0;
            for (int i = 0; i < 1000; i++) {
                site.level.setBlockAndUpdate(pos, site.level.getBlockState(pos).setValue(ResinHoleBlock.HAS_RESIN, false));
                site.tick(600, hole);
                if (site.level.getBlockState(pos).getValue(ResinHoleBlock.HAS_RESIN)) filled++;
            }
            assertTrue(filled > 65 && filled < 140, filled + " of 1000");

            // With 26 leaves less there is none at all.
            int removed = 0;
            for (BlockPos near : BlockPos.betweenClosed(root(site).offset(-2, 0, -2), root(site).offset(2, 11, 2))) {
                if (removed < 26 && site.level.getBlockState(near).is(tree().leaves().get()) && site.level.removeBlock(near, false)) removed++;
            }
            assertEquals(60, ResinHoleBlockEntity.countLeaves(site.level, pos));
            site.level.setBlockAndUpdate(pos, site.level.getBlockState(pos).setValue(ResinHoleBlock.HAS_RESIN, false));
            site.tick(600 * 500, hole);
            assertFalse(site.level.getBlockState(pos).getValue(ResinHoleBlock.HAS_RESIN));
        });
    }

    @Test
    void aClickOnTheHoleTakesTheResin(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockState full = GTTrees.RUBBER_RESIN_HOLE.get().defaultBlockState()
                    .setValue(ResinHoleBlock.FACING, Direction.EAST).setValue(ResinHoleBlock.HAS_RESIN, true);
            site.level.setBlockAndUpdate(site.center(), full);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            click(site, player, site.center(), Direction.NORTH, new Vec3(0.5, 0.5, 0));
            assertEquals(full, site.level.getBlockState(site.center()), "The hole is on the other side");
            click(site, player, site.center(), Direction.EAST, new Vec3(1, 0.5, 0.5));
            assertEquals(full.setValue(ResinHoleBlock.HAS_RESIN, false), site.level.getBlockState(site.center()));
            assertEquals(1, player.getInventory().countItem(GTTrees.RUBBER_RESIN.get()));
            click(site, player, site.center(), Direction.EAST, new Vec3(1, 0.5, 0.5));
            assertEquals(1, player.getInventory().countItem(GTTrees.RUBBER_RESIN.get()));
        });
    }

    @Test
    void aBagCatchesTheResin(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockState full = GTTrees.RUBBER_RESIN_HOLE.get().defaultBlockState()
                    .setValue(ResinHoleBlock.FACING, Direction.EAST).setValue(ResinHoleBlock.HAS_RESIN, true);
            site.level.setBlockAndUpdate(site.center(), full);
            ServerPlayer player = TestPlayers.holding(site.level, GTTrees.SAP_BAG.toStack());
            click(site, player, site.center(), Direction.EAST, new Vec3(1, 0.5, 0.5));
            BlockPos pos = site.center().east();
            assertEquals(Direction.WEST, site.level.getBlockState(pos).getValue(SapBagBlock.FACING));
            assertTrue(site.level.getBlockState(site.center()).getValue(ResinHoleBlock.HAS_RESIN), "Placing it does not take any");
            SapBagBlockEntity bag = (SapBagBlockEntity) site.level.getBlockEntity(pos);
            for (int i = 1; i <= 66; i++) {
                site.level.setBlockAndUpdate(site.center(), full);
                site.tick(2, bag);
                assertEquals(Math.min(64, i), bag.contents().getCount());
                assertFalse(site.level.getBlockState(site.center()).getValue(ResinHoleBlock.HAS_RESIN));
                assertTrue(site.level.getBlockState(pos).getValue(SapBagBlock.FULL));
            }
            click(site, player, pos, Direction.EAST, new Vec3(0.3, 0.2, 0.5));
            assertEquals(64, player.getInventory().countItem(GTTrees.RUBBER_RESIN.get()));
            assertFalse(site.level.getBlockState(pos).getValue(SapBagBlock.FULL));

            // The hole of a tree next to it has to look at the bag.
            site.level.setBlockAndUpdate(site.center(), full.setValue(ResinHoleBlock.FACING, Direction.NORTH));
            site.tick(1, bag);
            assertTrue(bag.contents().isEmpty());
            site.level.setBlockAndUpdate(site.center(), full);
            site.tick(1, bag);
            assertEquals("1 gregtech:rubber_resin", site.itemsDroppedBy(() -> site.level.removeBlock(pos, false)).getFirst().getItem().toString());
        });
    }

    @Test
    void bladesPeelLogs(MinecraftServer server) {
        TestSite.on(server, site -> {
            Map<MaterialToolItem, Integer> efforts = Map.of(GTTools.AXE.get(), 500, GTTools.SAW.get(), 1000, GTTools.KNIFE.get(), 1000);
            efforts.forEach((tool, effort) -> {
                for (TreeLogBlock log : List.of(tree().log().get(), tree().bark().get())) {
                    site.level.setBlockAndUpdate(site.center(), log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                    ItemStack held = tool.create(ToolMaterials.of("Steel", "Wood"));
                    ServerPlayer player = TestPlayers.holding(site.level, held);
                    click(site, player, site.center(), Direction.NORTH, new Vec3(0.5, 0.5, 0));
                    BlockState beam = site.level.getBlockState(site.center());
                    assertTrue(beam.is(tree().beam().get()));
                    assertEquals(Direction.Axis.X, beam.getValue(RotatedPillarBlock.AXIS));
                    assertEquals(log == tree().bark().get(), beam.getValue(TreeBeamBlock.SEAMLESS));
                    assertTrue(player.getInventory().items.stream().anyMatch(stack -> stack.toString().equals("1 gregtech:dust/bark")));
                    assertEquals(Math.ceilDiv(tool.properties().wear().perUse() * effort, 10_000), ToolWear.current(player.getMainHandItem()));
                }
            });
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.FILE.get().create(ToolMaterials.of("Steel", "Wood")));
            site.level.setBlockAndUpdate(site.center(), tree().log().get().defaultBlockState());
            click(site, player, site.center(), Direction.NORTH, new Vec3(0.5, 0.5, 0));
            assertTrue(site.level.getBlockState(site.center()).is(tree().log().get()));
        });
    }

    @Test
    void slabsGoToAnySideAndMakePlanks(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(Direction.DOWN, TreeSlabBlock.sideFor(Direction.UP, new Vec3(0.5, 1, 0.5)));
            assertEquals(Direction.NORTH, TreeSlabBlock.sideFor(Direction.UP, new Vec3(0.5, 1, 0.1)));
            assertEquals(Direction.UP, TreeSlabBlock.sideFor(Direction.UP, new Vec3(0.1, 1, 0.1)));
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, tree().slab().toStack(3));
            click(site, player, site.center(), Direction.UP, new Vec3(0.5, 1, 0.1));
            BlockPos slab = site.center().above();
            assertEquals(Direction.NORTH, site.level.getBlockState(slab).getValue(TreeSlabBlock.SIDE));
            click(site, player, slab, Direction.SOUTH, new Vec3(0.5, 0.5, 0.5));
            assertTrue(site.level.getBlockState(slab).is(tree().planks().get()));
            assertEquals(1, player.getMainHandItem().getCount());
        });
    }

    @Test
    void woodBurnsAsLongAsInTheOriginal(MinecraftServer server) {
        Map<ItemStack, Integer> times = Map.of(tree().log().toStack(), 1200, tree().bark().toStack(), 1200, tree().beam().toStack(), 1200,
                tree().planks().toStack(), 300, tree().slab().toStack(), 300, tree().sapling().toStack(), 100, tree().leaves().toStack(), 0,
                GTTrees.RUBBER_RESIN.toStack(), 100);
        times.forEach((stack, time) -> assertEquals(time, stack.getBurnTime(RecipeType.SMELTING), stack.toString()));
        assertTrue(tree().log().toStack().is(ItemTags.LOGS));
        assertFalse(tree().log().toStack().is(ItemTags.LOGS_THAT_BURN), "No charcoal from a furnace");
        assertTrue(tree().leaves().get().defaultBlockState().is(BlockTags.LEAVES));
        assertTrue(tree().planks().toStack().is(ItemTags.PLANKS));
        assertTrue(tree().slab().toStack().is(ItemTags.SLABS));
        assertTrue(tree().sapling().toStack().is(ItemTags.SAPLINGS));
    }

    private static ResinHoleBlockEntity treeWithHole(TestSite site) {
        for (int seed = 0; ; seed++) {
            plant(site);
            grow(site, RandomSource.create(seed));
            BlockPos hole = hole(site);
            if (hole != null) return (ResinHoleBlockEntity) site.level.getBlockEntity(hole);
            clearTree(site);
        }
    }

    private static BlockPos hole(TestSite site) {
        for (int y = 1; y < 9; y++) {
            if (site.level.getBlockState(root(site).above(y)).is(GTTrees.RUBBER_RESIN_HOLE.get())) return root(site).above(y);
        }
        return null;
    }

    private static int countLeaves(TestSite site) {
        int leaves = 0;
        for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-4, -5, -4), site.center().offset(4, 7, 4))) {
            BlockState state = site.level.getBlockState(pos);
            if (state.is(tree().leaves().get()) && !state.getValue(TreeLeavesBlock.PERSISTENT)) leaves++;
        }
        return leaves;
    }

    /** What all of them do once their time has come. */
    private static void fallLeaves(TestSite site) {
        for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-4, -5, -4), site.center().offset(4, 7, 4))) {
            BlockState state = site.level.getBlockState(pos);
            if (state.is(tree().leaves().get())) state.tick(site.level, pos.immutable(), site.level.random);
        }
    }

    private static void clearTree(TestSite site) {
        for (BlockPos pos : BlockPos.betweenClosed(root(site).offset(-3, -1, -3), root(site).offset(3, 11, 3))) {
            site.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void click(TestSite site, ServerPlayer player, BlockPos pos, Direction side, Vec3 hit) {
        BlockHitResult target = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(hit), side, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, target);
    }

    private static ItemStack enchanted(ServerLevel level, ResourceKey<Enchantment> enchantment, int strength) {
        ItemStack tool = new ItemStack(Items.NETHERITE_HOE);
        Holder<Enchantment> holder = level.registryAccess().holderOrThrow(enchantment);
        tool.enchant(holder, strength);
        return tool;
    }

    private static Map<String, Integer> drops(ServerLevel level, Block block, ItemStack tool) {
        Map<String, Integer> drops = new HashMap<>();
        for (int i = 0; i < 20_000; i++) {
            Block.getDrops(block.defaultBlockState(), level, BlockPos.ZERO, null, null, tool).forEach(stack ->
                    drops.merge(stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), 1, Integer::sum));
        }
        return drops;
    }
}
