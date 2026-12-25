package gregtech.block.tree;

import gregtech.TestPlayers;
import gregtech.fluid.FluidContainers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What leaves drop, and what blades, drills and bags do to logs. */
@ExtendWith(EphemeralTestServerProvider.class)
class WoodBlocksTest {
    private static final int TRIES = 20_000;

    /** Chances out of 50 without fortune and out of 10 with its third level, see {@code BlockTreeLeavesAB.getDrops}. */
    @Test
    void leavesDropWhatTheyDoInTheOriginal(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (int oneIn : new int[] {50, 10}) {
                ItemStack tool = oneIn == 50 ? ItemStack.EMPTY : fortune(site.level);
                double one = 1.0 / oneIn;
                Map<TreeType, Map<String, Double>> expected = Map.of(
                        TreeTypes.MAPLE, Map.of("sapling/maple", one),
                        TreeTypes.WILLOW, Map.of("sapling/willow", one, "stick/willow", 2 * one * (1 - one)),
                        TreeTypes.BLUE_MAHOE, Map.of("sapling/blue_mahoe", one, "stick/blue_mahoe", 2 * one * (1 - one)),
                        TreeTypes.HAZEL, Map.of("sapling/hazel", one, "stick/hazel", 2 * one * (1 - one), "hazelnut", 2 * one),
                        TreeTypes.CINNAMON, Map.of("sapling/cinnamon", one),
                        TreeTypes.COCONUT, Map.of("sapling/coconut", 2 * one, "coconut", 2 * one),
                        TreeTypes.RAINBOWOOD, Map.of("sapling/rainbowood", one),
                        TreeTypes.BLUE_SPRUCE, Map.of("sapling/blue_spruce", one / 3));
                expected.forEach((tree, rates) -> {
                    Map<String, Integer> drops = drops(site.level, GTTrees.get(tree).leaves().get(), tool, TRIES);
                    assertEquals(rates.keySet(), drops.keySet());
                    rates.forEach((item, rate) -> assertEquals(rate, drops.get(item) / (double) TRIES, 0.012, item));
                });
            }
            for (GTTrees.TreeBlocks tree : GTTrees.all()) {
                assertEquals(Set.of("leaves/" + tree.type().name()), drops(site.level, tree.leaves().get(), new ItemStack(Items.SHEARS), 300).keySet());
            }
        });
    }

    @Test
    void blocksDropThemselvesButBarkIsLost(MinecraftServer server) {
        TestSite.on(server, site -> GTWoods.blocks().forEach(block -> assertEquals(
                Set.of(block.getId().getPath().replace("fireproof_bark_log", "fireproof_log")), drops(site.level, block.get(), ItemStack.EMPTY, 1).keySet())));
    }

    @Test
    void onlyOrdinaryWoodBurns(MinecraftServer server) {
        TestSite.on(server, site -> GTWoods.blocks().forEach(block -> {
            boolean isFireproof = block.getId().getPath().startsWith("fireproof_");
            BlockState state = block.get().defaultBlockState();
            int flammability = state.getFlammability(site.level, site.center(), Direction.UP);
            assertEquals(isFireproof, flammability == 0, block.getId().toString());
            assertEquals(isFireproof, !state.ignitedByLava());
            boolean isHalf = block.getId().getPath().contains("slab/");
            float hardness = state.getDestroySpeed(site.level, site.center());
            boolean isDeadPlanks = block.getId().getPath().matches("(fireproof_)?(planks|slab)/(dead|rotten|mossy|frozen)");
            float expected = block.get() instanceof TreeLogBlock ? 2 : block.get() instanceof TreeBeamBlock ? 1 : (isHalf ? 1 : 2) * (isDeadPlanks ? 0.5F : 1);
            assertEquals(expected, hardness, block.getId().toString());
        }));
    }

    @Test
    void deadLogsAreGoneOnceTheyArePeeled(MinecraftServer server) {
        TestSite.on(server, site -> {
            Map<DeadWood, String> bark = Map.of(DeadWood.DEAD, "dry_bark", DeadWood.ROTTEN, "dust/wood_rotten", DeadWood.MOSSY, "dust/wood_mossy", DeadWood.FROZEN, "dust/ice");
            GTWoods.deadLogs().forEach(log -> {
                site.level.setBlockAndUpdate(site.center(), log.block().get().defaultBlockState());
                assertEquals(1, countAfterClick(site, GTTools.KNIFE.get(), bark.get(log.wood())), log.toString());
                assertTrue(site.level.getBlockState(site.center()).isAir());
            });
        });
    }

    @Test
    void fireproofLogsLoseTheirProtectionWithTheirBark(MinecraftServer server) {
        TestSite.on(server, site -> GTWoods.fireproofTrees().forEach(tree -> {
            site.level.setBlockAndUpdate(site.center(), tree.log().get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            assertEquals(1, countAfterClick(site, GTTools.AXE.get(), tree.type() == TreeTypes.CINNAMON ? "cinnamon_bark" : "dust/bark"));
            BlockState beam = site.level.getBlockState(site.center());
            assertTrue(beam.is(GTTrees.get(tree.type()).beam().get()), beam.toString());
            assertEquals(Direction.Axis.Z, beam.getValue(RotatedPillarBlock.AXIS));
        }));
    }

    @Test
    void onlyUprightMapleAndRainbowoodCanBeTapped(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (GTTrees.TreeBlocks tree : GTTrees.all()) {
                boolean canBeTapped = tree.type() == TreeTypes.MAPLE || tree.type() == TreeTypes.RAINBOWOOD;
                BlockState log = tree.log().get().defaultBlockState();
                site.level.setBlockAndUpdate(site.center(), log);
                countAfterClick(site, GTTools.HAND_DRILL.get(), "");
                BlockState drilled = site.level.getBlockState(site.center());
                assertEquals(canBeTapped, drilled.getBlock() instanceof ResinHoleBlock, tree.type().name());
                if (canBeTapped) {
                    assertEquals(Direction.NORTH, drilled.getValue(ResinHoleBlock.FACING));
                    assertEquals(Set.of("log/" + tree.type().name()), drops(site.level, drilled.getBlock(), ItemStack.EMPTY, 1).keySet());
                }
                for (BlockState other : new BlockState[] {log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), tree.bark().get().defaultBlockState()}) {
                    site.level.setBlockAndUpdate(site.center(), other);
                    countAfterClick(site, GTTools.HAND_DRILL.get(), "");
                    assertEquals(other, site.level.getBlockState(site.center()));
                }
            }
        });
    }

    @Test
    void bagsCatchSapAndGiveItToContainers(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockState full = GTTrees.MAPLE_SAP_HOLE.get().defaultBlockState()
                    .setValue(ResinHoleBlock.FACING, Direction.EAST).setValue(ResinHoleBlock.HAS_RESIN, true);
            BlockPos pos = site.center().east();
            site.level.setBlockAndUpdate(pos, GTTrees.SAP_BAG.get().defaultBlockState().setValue(SapBagBlock.FACING, Direction.WEST));
            SapBagBlockEntity bag = (SapBagBlockEntity) site.level.getBlockEntity(pos);
            for (int i = 1; i <= 34; i++) {
                site.level.setBlockAndUpdate(site.center(), full);
                site.tick(2, bag);
                assertEquals(Math.min(8000, 250 * i), bag.sap().getAmount());
                assertFalse(site.level.getBlockState(site.center()).getValue(ResinHoleBlock.HAS_RESIN));
            }
            assertTrue(site.level.getBlockState(pos).getValue(SapBagBlock.FULL));

            // It is still there after saving and loading.
            SapBagBlockEntity loaded = new SapBagBlockEntity(pos, bag.getBlockState());
            loaded.loadCustomOnly(bag.saveCustomOnly(site.level.registryAccess()), site.level.registryAccess());
            assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("maplesap"), 8000), loaded.sap()));

            // Other sap does not mix with it.
            site.level.setBlockAndUpdate(site.center(), GTTrees.RAINBOWOOD_SAP_HOLE.get().defaultBlockState()
                    .setValue(ResinHoleBlock.FACING, Direction.EAST).setValue(ResinHoleBlock.HAS_RESIN, true));
            site.tick(1, bag);
            assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("maplesap"), 8000), bag.sap()));

            ServerPlayer player = TestPlayers.holding(site.level, GTTanks.barrels().stream()
                    .filter(barrel -> barrel.getId().getPath().equals("barrel/rainbowood")).findFirst().orElseThrow().toStack());
            click(site, player, pos, Direction.EAST);
            FluidStack inBarrel = FluidContainers.contentsOf(player.getMainHandItem());
            assertTrue(inBarrel.is(GTFluids.get("maplesap")) && inBarrel.getAmount() > 0, inBarrel.toString());
            assertEquals(8000, inBarrel.getAmount() + bag.sap().getAmount());
        });
    }

    /** One in twenty every half minute for rainbowood, and one in ten for maple. */
    @Test
    void sapNeedsAHealthyTree(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), GTTrees.MAPLE_SAP_HOLE.get().defaultBlockState());
            site.tick(600 * 200, site.level.getBlockEntity(site.center()));
            assertFalse(site.level.getBlockState(site.center()).getValue(ResinHoleBlock.HAS_RESIN), "There is no tree");
        });
    }

    /** Uses a tool on the north side and says how many of an item the player has got. */
    private static int countAfterClick(TestSite site, MaterialToolItem tool, String item) {
        ServerPlayer player = TestPlayers.holding(site.level, tool.create(ToolMaterials.of("Steel", "Wood")));
        click(site, player, site.center(), Direction.NORTH);
        return player.getInventory().items.stream().filter(stack -> nameOf(stack).equals(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void click(TestSite site, ServerPlayer player, BlockPos pos, Direction side) {
        BlockHitResult target = new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, target);
    }

    private static ItemStack fortune(ServerLevel level) {
        ItemStack tool = new ItemStack(Items.NETHERITE_HOE);
        tool.enchant(level.registryAccess().holderOrThrow(Enchantments.FORTUNE), 3);
        return tool;
    }

    private static Map<String, Integer> drops(ServerLevel level, Block block, ItemStack tool, int tries) {
        Map<String, Integer> drops = new HashMap<>();
        for (int i = 0; i < tries; i++) {
            Block.getDrops(block.defaultBlockState(), level, BlockPos.ZERO, null, null, tool).forEach(stack -> drops.merge(nameOf(stack), stack.getCount(), Integer::sum));
        }
        return drops;
    }

    private static String nameOf(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }
}
