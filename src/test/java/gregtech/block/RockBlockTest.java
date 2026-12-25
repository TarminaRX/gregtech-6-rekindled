package gregtech.block;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSlabs;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** What tools, moss, fire and redstone do to rocks. The numbers are the arrays of {@code BlockStones}. */
@ExtendWith(EphemeralTestServerProvider.class)
class RockBlockTest {
    private static final RockType BASALT = RockTypes.get("Basalt");
    private static final RockType MARBLE = RockTypes.get("Marble");
    private static final int[] CHISELED = {7, 1, 2, 4, 1, 2, 6, 6, 8, 9, 11, 11, 11, 14, 13, 11};
    private static final int[] FILED = {7, 1, 2, 12, 4, 5, 6, 7, 8, 9, 11, 11, 11, 14, 13, 11};
    private static final int[] HAMMERED = {0, 1, 2, 4, 1, 4, 4, 1, 8, 9, 4, 4, 4, 4, 4, 4};
    private static final int[] WITH_MOSS = {0, 2, 2, 5, 5, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15};

    @Test
    void shapesFollowTheOriginal(MinecraftServer server) {
        Map<UnaryOperator<RockShape>, int[]> rules = Map.of(RockShape::chiseled, CHISELED, RockShape::filed, FILED,
                RockShape::hammered, HAMMERED, RockShape::withMoss, WITH_MOSS);
        rules.forEach((rule, original) -> {
            for (RockShape shape : RockShape.values()) assertEquals(original[shape.originalMeta()], rule.apply(shape).originalMeta(), shape.name());
        });
        assertEquals(17, GTRocks.rocks().size());
        assertEquals(17, GTSlabs.rocks().size());
        assertEquals(15, RockTypes.all().size(), "Prismarine must not get into the ground");
    }

    @Test
    void toolsShapeBlocksInTheWorld(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (RockShape shape : RockShape.values()) {
                assertShaped(site, GTTools.CHISEL, whole(MARBLE, shape), whole(MARBLE, shape.chiseled()), 25);
                assertShaped(site, GTTools.FILE, whole(MARBLE, shape), whole(MARBLE, shape.filed()), 100);
                assertShaped(site, GTTools.HARD_HAMMER, whole(MARBLE, shape), whole(MARBLE, shape.hammered()), 10);
                for (Direction side : Direction.values()) {
                    assertShaped(site, GTTools.FILE, slab(MARBLE, shape, side), slab(MARBLE, shape.filed(), side), 50);
                }
            }
            // Vanilla stone, see RM.Chisel.
            assertShaped(site, GTTools.CHISEL, Blocks.STONE.defaultBlockState(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 25);
            assertShaped(site, GTTools.CHISEL, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 25);
            assertShaped(site, GTTools.CHISEL, Blocks.DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 0);

            site.level.setBlockAndUpdate(site.center(), whole(MARBLE, RockShape.BRICKS));
            ServerPlayer player = holding(site, GTTools.CHISEL);
            player.setShiftKeyDown(true);
            click(player, site.center());
            assertEquals(whole(MARBLE, RockShape.BRICKS), site.level.getBlockState(site.center()));
        });
    }

    @Test
    void drillsPutRodsIntoBricks(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), whole(BASALT, RockShape.BRICKS));
            ServerPlayer player = holding(site, GTTools.HAND_DRILL);
            click(player, site.center());
            assertEquals(whole(BASALT, RockShape.BRICKS), site.level.getBlockState(site.center()));
            ItemStack rods = MaterialItemLookup.stack("stick", MaterialCatalog.get().material("Steel"), 3);
            player.getInventory().setItem(20, rods);
            click(player, site.center());
            assertEquals(whole(BASALT, RockShape.REINFORCED_BRICKS), site.level.getBlockState(site.center()));
            assertEquals(2, rods.getCount());
            click(player, site.center());
            assertEquals(2, rods.getCount());
            site.level.setBlockAndUpdate(site.center(), slab(BASALT, RockShape.BRICKS, Direction.UP));
            click(player, site.center());
            assertEquals(2, rods.getCount());
        });
    }

    @Test
    void miningWithAChiselOrAHammer(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (RockShape shape : RockShape.values()) {
                assertEquals(Set.of("1 " + whole(MARBLE, shape.chiseled()).getBlock()), mined(site, GTTools.CHISEL, whole(MARBLE, shape)));
                assertEquals(Set.of("1 " + slab(MARBLE, shape.chiseled(), Direction.UP).getBlock()), mined(site, GTTools.CHISEL, slab(MARBLE, shape, Direction.UP)));
                assertEquals(Set.of("1 " + slab(MARBLE, shape, Direction.UP).getBlock()), mined(site, GTTools.PICKAXE, slab(MARBLE, shape, Direction.UP)));
            }
            assertEquals(Set.of("1 " + whole(MARBLE, RockShape.COBBLESTONE).getBlock()), mined(site, GTTools.PICKAXE, whole(MARBLE, RockShape.STONE)));
            // The stone becomes cobblestone, not what cobblestone becomes.
            assertEquals(Set.of("1 " + whole(MARBLE, RockShape.COBBLESTONE).getBlock()), mined(site, GTTools.HARD_HAMMER, whole(MARBLE, RockShape.STONE)));
            assertEquals(Set.of("1 " + whole(MARBLE, RockShape.CRACKED_BRICKS).getBlock()), mined(site, GTTools.HARD_HAMMER, whole(MARBLE, RockShape.TILES)));
        });
    }

    @Test
    void mossGrowsSpreadsAndBurns(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos center = site.center();
            // By hand, also on a slab, which stays where it is.
            site.level.setBlockAndUpdate(center, slab(MARBLE, RockShape.BRICKS, Direction.EAST));
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.MOSS_CARPET, 2));
            click(player, center);
            click(player, center);
            assertEquals(slab(MARBLE, RockShape.MOSSY_BRICKS, Direction.EAST), site.level.getBlockState(center));
            assertEquals(1, player.getMainHandItem().getCount());

            // With bone meal, one block at a time and to vanilla as well.
            site.level.setBlockAndUpdate(center, whole(MARBLE, RockShape.MOSSY_COBBLESTONE));
            site.level.setBlockAndUpdate(center.below(), Blocks.COBBLESTONE.defaultBlockState());
            site.level.setBlockAndUpdate(center.offset(1, 1, 1), slab(BASALT, RockShape.CRACKED_BRICKS, Direction.UP));
            ItemStack meal = new ItemStack(Items.BONE_MEAL, 5);
            assertTrue(BoneMealItem.applyBonemeal(meal, site.level, center, player));
            assertTrue(site.level.getBlockState(center.below()).is(Blocks.MOSSY_COBBLESTONE));
            assertEquals(slab(BASALT, RockShape.CRACKED_BRICKS, Direction.UP), site.level.getBlockState(center.offset(1, 1, 1)));
            assertTrue(BoneMealItem.applyBonemeal(meal, site.level, center, player));
            assertEquals(slab(BASALT, RockShape.MOSSY_BRICKS, Direction.UP), site.level.getBlockState(center.offset(1, 1, 1)));
            site.level.setBlockAndUpdate(center, whole(MARBLE, RockShape.COBBLESTONE));
            assertFalse(BoneMealItem.applyBonemeal(meal, site.level, center, player));

            // Fire.
            for (RockShape shape : List.of(RockShape.MOSSY_COBBLESTONE, RockShape.MOSSY_BRICKS)) {
                BlockState mossy = whole(MARBLE, shape);
                site.level.setBlockAndUpdate(center, mossy);
                assertFalse(site.level.getBlockTicks().hasScheduledTick(center, mossy.getBlock()));
                mossy.tick(site.level, center, site.level.random);
                assertEquals(mossy, site.level.getBlockState(center));
                site.level.setBlockAndUpdate(center.above(), Blocks.FIRE.defaultBlockState());
                assertTrue(site.level.getBlockTicks().hasScheduledTick(center, mossy.getBlock()));
                assertTrue(mossy.isFireSource(site.level, center, Direction.UP));
                assertEquals(3000, mossy.getFireSpreadSpeed(site.level, center, Direction.UP));
                assertEquals(0, mossy.getFlammability(site.level, center, Direction.UP));
                mossy.tick(site.level, center, site.level.random);
                assertEquals(whole(MARBLE, shape.withoutMoss()), site.level.getBlockState(center));
                assertFalse(site.level.getBlockState(center).isFlammable(site.level, center, Direction.UP));
                site.level.setBlockAndUpdate(center.above(), Blocks.AIR.defaultBlockState());
            }
        });
    }

    @Test
    void redstoneCreaturesAndMushrooms(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos center = site.center();
            Set<RockShape> rough = EnumSet.of(RockShape.STONE, RockShape.COBBLESTONE, RockShape.MOSSY_COBBLESTONE, RockShape.CRACKED_BRICKS, RockShape.MOSSY_BRICKS);
            for (RockShape shape : RockShape.values()) {
                BlockState whole = whole(BASALT, shape);
                BlockState slab = slab(BASALT, shape, Direction.UP);
                int signal = shape == RockShape.REDSTONE_BRICKS ? 15 : 0;
                assertEquals(signal, whole.getSignal(site.level, center, Direction.WEST));
                assertEquals(signal, slab.getSignal(site.level, center, Direction.WEST));
                assertEquals(0, whole.getDirectSignal(site.level, center, Direction.WEST));
                assertEquals(shape != RockShape.REDSTONE_BRICKS, whole.isRedstoneConductor(site.level, center));
                assertFalse(slab.isRedstoneConductor(site.level, center));

                site.level.setBlockAndUpdate(center, whole);
                assertEquals(shape.originalMeta() < 3, whole.isValidSpawn(site.level, center, EntityType.ZOMBIE), shape.name());
                assertFalse(slab.isValidSpawn(site.level, center, EntityType.ZOMBIE));
                // It is bright up here, so nothing holds. Without a world it is dark.
                BlockState mushroom = Blocks.BROWN_MUSHROOM.defaultBlockState();
                assertFalse(mushroom.canSurvive(site.level, center.above()));
                TriState expected = rough.contains(shape) ? TriState.TRUE : TriState.FALSE;
                for (BlockState state : List.of(whole, slab)) {
                    assertEquals(expected, state.canSustainPlant(EmptyBlockGetter.INSTANCE, center, Direction.UP, mushroom), shape.name());
                    assertEquals(TriState.DEFAULT, state.canSustainPlant(EmptyBlockGetter.INSTANCE, center, Direction.UP, Blocks.OAK_SAPLING.defaultBlockState()));
                }
            }
        });
    }

    @Test
    void mossyCobblestoneIsSlipperyNextToAnAbyss(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos center = site.center();
            BlockState mossy = whole(MARBLE, RockShape.MOSSY_COBBLESTONE);
            BlockPos.betweenClosed(center.offset(-3, 0, -3), center.offset(3, 0, 3)).forEach(pos -> site.level.setBlockAndUpdate(pos, mossy));
            Pig pig = new Pig(EntityType.PIG, site.level);
            pig.setPos(center.getX() + 0.7, center.getY() + 1, center.getZ() + 0.2);
            assertEquals(Vec3.ZERO, pushed(site, mossy, pig));
            site.level.setBlockAndUpdate(center.west(2), Blocks.AIR.defaultBlockState());
            assertEquals(new Vec3(-0.15, 0, 0), pushed(site, mossy, pig));
            assertEquals(Vec3.ZERO, pushed(site, whole(MARBLE, RockShape.COBBLESTONE), pig));
            // Something to stop against.
            site.level.setBlockAndUpdate(center.west(2).above(), Blocks.OAK_FENCE.defaultBlockState());
            assertEquals(Vec3.ZERO, pushed(site, mossy, pig));
            // The corner away from it, then the one that lies to its right.
            site.level.setBlockAndUpdate(center.offset(-1, 0, -1), Blocks.AIR.defaultBlockState());
            assertEquals(new Vec3(-0.15, 0, -0.15), pushed(site, mossy, pig));
            site.level.setBlockAndUpdate(center.offset(1, 0, 1), Blocks.AIR.defaultBlockState());
            site.level.setBlockAndUpdate(center.offset(1, 0, -1), Blocks.AIR.defaultBlockState());
            assertEquals(new Vec3(0.15, 0, -0.15), pushed(site, mossy, pig));
            pig.setShiftKeyDown(true);
            assertEquals(Vec3.ZERO, pushed(site, mossy, pig));
        });
    }

    @Test
    void ironMakesItHarderAndSlabsAreHalfAsHard(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            assertEquals(3, whole(BASALT, RockShape.TILES).getDestroySpeed(site.level, pos), 1e-5F);
            assertEquals(6, whole(BASALT, RockShape.REINFORCED_BRICKS).getDestroySpeed(site.level, pos), 1e-5F);
            assertEquals(1.5F, slab(BASALT, RockShape.TILES, Direction.UP).getDestroySpeed(site.level, pos), 1e-5F);
            assertEquals(3, slab(BASALT, RockShape.REINFORCED_BRICKS, Direction.UP).getDestroySpeed(site.level, pos), 1e-5F);
            assertTrue(slab(RockTypes.get("GraniteRed"), RockShape.TILES, Direction.UP).is(BlockTags.WITHER_IMMUNE));
        });
    }

    private static Vec3 pushed(TestSite site, BlockState ground, Pig pig) {
        pig.setDeltaMovement(Vec3.ZERO);
        ground.getBlock().stepOn(site.level, site.center(), ground, pig);
        return pig.getDeltaMovement();
    }

    private static BlockState whole(RockType rock, RockShape shape) {
        return GTRocks.rocks().get(rock).get(shape).get().defaultBlockState();
    }

    private static BlockState slab(RockType rock, RockShape shape, Direction side) {
        return GTSlabs.rocks().get(rock).get(shape).get().defaultBlockState().setValue(RockSlabBlock.SIDE, side);
    }

    private static void assertShaped(TestSite site, DeferredItem<? extends MaterialToolItem> tool, BlockState before, BlockState after, long wear) {
        site.level.setBlockAndUpdate(site.center(), before);
        ServerPlayer player = holding(site, tool);
        click(player, site.center());
        assertEquals(after, site.level.getBlockState(site.center()), before + " with " + tool.getId());
        // Knocking on raw rock is prospecting, which wears a hammer although it changes nothing.
        boolean prospects = tool == GTTools.HARD_HAMMER && before.equals(whole(MARBLE, RockShape.STONE));
        assertEquals(before == after && !prospects ? 0 : wear, ToolWear.current(player.getMainHandItem()), before + " with " + tool.getId());
    }

    /** All blocks and items that one block gives, as text. */
    private static Set<String> mined(TestSite site, DeferredItem<? extends MaterialToolItem> tool, BlockState state) {
        site.level.setBlockAndUpdate(site.center(), state);
        ServerPlayer player = holding(site, tool);
        List<ItemStack> dropped = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center())).stream().map(item -> item.getItem()).toList();
        List<ItemStack> collected = player.getInventory().items.stream().filter(stack -> !stack.isEmpty() && !(stack.getItem() instanceof MaterialToolItem)).toList();
        return Stream.concat(dropped.stream(), collected.stream())
                .map(stack -> stack.getCount() + " " + Block.byItem(stack.getItem())).collect(Collectors.toSet());
    }

    private static ServerPlayer holding(TestSite site, DeferredItem<? extends MaterialToolItem> tool) {
        return TestPlayers.holding(site.level, tool.get().create(ToolMaterials.of("Steel", "Wood")));
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
}
