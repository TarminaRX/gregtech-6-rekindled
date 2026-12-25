package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.block.RockShape;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTBales;
import gregtech.registry.GTBees;
import gregtech.registry.GTBushes;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTGround;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the special tools do. Steel has a speed of 6, a quality of 2 and a durability of 512. */
@ExtendWith(EphemeralTestServerProvider.class)
class MoreToolsTest {
    private static final float STEEL_SPEED = 6;

    @Test
    void everyToolMinesItsBlocks(MinecraftServer server) {
        Map<DeferredItem<? extends MaterialToolItem>, List<Block>> blocks = Map.of(
                GTMoreTools.CLUB, List.of(Blocks.STONE, Blocks.COBBLESTONE), GTMoreTools.SCOOP, List.of(Blocks.BEE_NEST, Blocks.BEEHIVE),
                GTMoreTools.UNIVERSAL_SPADE, List.of(Blocks.DIRT, Blocks.SAND, Blocks.OAK_LOG, Blocks.RAIL, Blocks.COBWEB, Blocks.WHITE_WOOL, Blocks.TNT, Blocks.SNOW),
                GTMoreTools.SENSE, List.of(Blocks.OAK_LEAVES, Blocks.VINE, Blocks.WHEAT, Blocks.DANDELION, GTBushes.BUSH.get()),
                GTMoreTools.PLOW, List.of(Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.FIRE), GTMoreTools.DOUBLE_AXE, List.of(Blocks.OAK_LOG),
                GTMoreTools.CONSTRUCTION_PICKAXE, List.of(Blocks.BRICKS, Blocks.STONE), GTMoreTools.GEM_PICKAXE, List.of(Blocks.IRON_ORE),
                GTMoreTools.SPADE, List.of(Blocks.GRASS_BLOCK, Blocks.CLAY, Blocks.GRAVEL, Blocks.FARMLAND, GTGround.MUD.block().get()));
        blocks.forEach((tool, mined) -> mined.forEach(block ->
                assertTrue(steel(tool).isCorrectToolForDrops(block.defaultBlockState()), tool.getId() + " on " + block)));
        assertFalse(steel(GTMoreTools.SPADE).isCorrectToolForDrops(Blocks.SAND.defaultBlockState()));
        assertFalse(steel(GTMoreTools.SENSE).isCorrectToolForDrops(Blocks.OAK_LOG.defaultBlockState()));
        assertFalse(steel(GTMoreTools.BUTCHERY_KNIFE).isCorrectToolForDrops(Blocks.COBWEB.defaultBlockState()));
        for (PocketTools tool : PocketTools.values()) {
            if (tool.ordinary() != null) assertSame(tool.ordinary().get().properties().mineable(), tool.properties().mineable());
        }
    }

    /** Those of the mod are added to the same tag elsewhere. */
    @Test
    void scoopsTakeHivesOfAllKinds(MinecraftServer server) {
        assertTrue(steel(GTMoreTools.SCOOP).is(GTTools.usableAs("scoop")));
        assertTrue(steel(GTMoreTools.SCOOP).isCorrectToolForDrops(GTBees.HIVE.get().defaultBlockState()));
        assertTrue(steel(GTMoreTools.SCOOP).isCorrectToolForDrops(Blocks.BEE_NEST.defaultBlockState()));
    }

    @Test
    void bladesGetMoreOutOfGrass(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (var tool : List.of(GTMoreTools.SENSE, GTTools.KNIFE, GTTools.SWORD)) {
                site.level.setBlockAndUpdate(site.center().below(), Blocks.GRASS_BLOCK.defaultBlockState());
                assertMines(site, tool, Blocks.SHORT_GRASS, GTBales.GRASS.asItem());
            }
        });
    }

    @Test
    void numbersAreThoseOfTheOriginal(MinecraftServer server) {
        assertSpeed(STEEL_SPEED * 2, GTMoreTools.CONSTRUCTION_PICKAXE, Blocks.BRICKS);
        assertSpeed(STEEL_SPEED / 2, GTMoreTools.CONSTRUCTION_PICKAXE, Blocks.STONE);
        assertSpeed(STEEL_SPEED / 2, GTMoreTools.CONSTRUCTION_PICKAXE, Blocks.IRON_ORE);
        assertSpeed(STEEL_SPEED * 1.5F, GTMoreTools.SPADE, Blocks.DIRT);
        assertSpeed(STEEL_SPEED / 2, GTMoreTools.CLUB, Blocks.STONE);
        assertSpeed(STEEL_SPEED * 2, GTMoreTools.DOUBLE_AXE, Blocks.OAK_LOG);
        Map.of(GTMoreTools.CLUB, 800L, GTMoreTools.SCOOP, 100L, GTMoreTools.UNIVERSAL_SPADE, 400L, GTMoreTools.SMALL_BENDING_CYLINDER, 25L,
                GTMoreTools.SPADE, 100L).forEach((tool, wear) -> assertEquals(wear, ToolWear.current(steel(tool).getCraftingRemainingItem()), tool.getId().toString()));
        Map.of(GTMoreTools.SENSE, 4F, GTMoreTools.DOUBLE_AXE, 1.5F, GTMoreTools.GEM_PICKAXE, 0.25F, GTMoreTools.BUILDER_WAND, 0.1F, GTMoreTools.POCKET_MULTITOOL, 4F)
                .forEach((tool, factor) -> assertEquals((long) (51_200 * factor), ToolWear.maximum(steel(tool)), tool.getId().toString()));
        assertEquals(34, GTMoreTools.pocketTools().get(PocketTools.CHISEL).get().properties().materialAmount() / (MaterialUnits.UNIT / 3) + 1);
    }

    @Test
    void sensesAndPlowsTakeEverythingAround(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-2, 0, -2), site.center().offset(2, 0, 2))) {
                site.level.setBlock(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                site.level.setBlock(pos, Blocks.DANDELION.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTMoreTools.SENSE));
            assertEquals(9, countOf(site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center())), Items.DANDELION));
            assertTrue(site.level.getBlockState(site.center().east(2)).is(Blocks.DANDELION));
            // Flowers have no hardness, so only the eight around cost something.
            assertEquals(800, ToolWear.current(player.getMainHandItem()));

            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-1, 0, -1), site.center().offset(1, 0, 1))) {
                site.level.setBlock(pos, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            ServerPlayer plower = TestPlayers.holding(site.level, steel(GTMoreTools.PLOW));
            plower.gameMode.destroyBlock(site.center());
            assertTrue(site.level.getBlockState(site.center().offset(1, 0, 1)).isAir());
            // Nine blocks of hardness 0.2, rounded up, and eight that come along.
            assertEquals(9 * 21 + 8 * 10, ToolWear.current(plower.getMainHandItem()));
            // Plows put what they take into the inventory.
            assertEquals(9 * 4, plower.getInventory().countItem(Items.SNOWBALL));

            // One that breaks on the way stops there.
            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-1, 0, -1), site.center().offset(1, 0, 1))) {
                site.level.setBlock(pos, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            ItemStack worn = steel(GTMoreTools.PLOW);
            worn.set(GTDataComponents.TOOL_WEAR, 51_200L - 50);
            ServerPlayer unlucky = TestPlayers.holding(site.level, worn);
            unlucky.gameMode.destroyBlock(site.center());
            assertFalse(unlucky.getMainHandItem().getItem() instanceof MaterialToolItem);
            assertTrue(site.level.getBlockState(site.center().offset(1, 0, 1)).is(Blocks.SNOW_BLOCK));
        });
    }

    @Test
    void someTakeBlocksInOnePiece(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertMines(site, GTMoreTools.SPADE, Blocks.GRASS_BLOCK, Items.GRASS_BLOCK);
            assertMines(site, GTMoreTools.SPADE, Blocks.CLAY, Items.CLAY);
            assertMines(site, GTMoreTools.SPADE, GTGround.TURF.block().get(), GTGround.TURF.asItem());
            assertEquals(1, minedWith(site, GTMoreTools.CONSTRUCTION_PICKAXE, Blocks.ENDER_CHEST).getInventory().countItem(Items.ENDER_CHEST));
        });
    }

    @Test
    void clubsBreakStoneIntoRocks(MinecraftServer server) {
        Item rock = part("rockGt", "Stone").getItem();
        TestSite.on(server, site -> {
            for (int i = 0; i < 20; i++) {
                assertRocks(site, Blocks.STONE, rock);
                assertRocks(site, Blocks.OBSIDIAN, part("rockGt", "Obsidian").getItem());
                assertRocks(site, Blocks.REDSTONE_ORE, part("gemChipped", "Cinnabar").getItem());
            }
            GTRocks.rocks().forEach((type, shapes) -> assertRocks(site, shapes.get(RockShape.BRICKS).get(), part("rockGt", type.material()).getItem()));
            // Everything else is crushed.
            assertMines(site, GTMoreTools.CLUB, Blocks.IRON_ORE, part("crushed", "Hematite").getItem());
        });
    }

    @Test
    void sensesTakeHeads(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTMoreTools.SENSE));
            Creeper creeper = EntityType.CREEPER.create(site.level);
            creeper.setPos(Vec3.atBottomCenterOf(site.center()));
            List<ItemEntity> drops = site.itemsDroppedBy(() -> creeper.hurt(player.damageSources().playerAttack(player), 1000));
            assertEquals(1, drops.size());
            assertTrue(drops.getFirst().getItem().is(Items.CREEPER_HEAD));
        });
    }

    @Test
    void butcheryKnivesLoot(MinecraftServer server) {
        var looting = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
        assertEquals(2, EnchantmentHelper.getItemEnchantmentLevel(looting, steel(GTMoreTools.BUTCHERY_KNIFE)));
        assertEquals(1, EnchantmentHelper.getItemEnchantmentLevel(looting, GTMoreTools.BUTCHERY_KNIFE.get().create(ToolMaterials.of("Flint", "Wood"))));
    }

    @Test
    void multitoolsFoldOutOneToolAfterTheOther(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.BEDROCK.defaultBlockState());
            ItemStack closed = steel(GTMoreTools.POCKET_MULTITOOL);
            closed.set(GTDataComponents.TOOL_WEAR, 123L);
            ServerPlayer player = TestPlayers.holding(site.level, closed);
            assertEquals(InteractionResult.PASS, use(site, player));
            player.setShiftKeyDown(true);
            for (PocketTools tool : PocketTools.values()) {
                assertTrue(player.getMainHandItem().is(GTMoreTools.pocketTools().get(tool)), tool.path());
                assertEquals(123, ToolWear.current(player.getMainHandItem()));
                assertEquals("Steel", player.getMainHandItem().get(GTDataComponents.TOOL_MATERIALS).head().name());
                assertEquals(InteractionResult.SUCCESS, use(site, player));
            }
            assertTrue(player.getMainHandItem().is(GTMoreTools.POCKET_MULTITOOL));
            // Its saw is a saw.
            assertMines(site, GTMoreTools.pocketTools().get(PocketTools.SAW), Blocks.OAK_LEAVES, Items.OAK_LEAVES);
        });
    }

    @Test
    void flintAndTinderLightsSometimes(MinecraftServer server) {
        assertEquals(30, FlintAndTinderItem.chanceOf(steel(GTMoreTools.FLINT_AND_TINDER)));
        assertEquals(65, FlintAndTinderItem.chanceOf(GTMoreTools.FLINT_AND_TINDER.get().create(ToolMaterials.of("Teflon", "Flint"))));
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.NETHERRACK.defaultBlockState());
            int lit = 0;
            for (int i = 0; i < 100; i++) {
                ServerPlayer player = TestPlayers.holding(site.level, steel(GTMoreTools.FLINT_AND_TINDER));
                assertEquals(InteractionResult.SUCCESS, use(site, player));
                assertEquals(100, ToolWear.current(player.getMainHandItem()));
                if (site.level.getBlockState(site.center().above()).is(Blocks.FIRE)) lit++;
                site.level.removeBlock(site.center().above(), false);
            }
            assertTrue(lit > 10 && lit < 55, "lit " + lit);
        });
    }

    @Test
    void wandsContinueAFloor(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-4, 0, 0), site.center().offset(4, 0, 0))) {
                site.level.setBlock(pos, Blocks.BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTMoreTools.BUILDER_WAND));
            player.getInventory().add(new ItemStack(Items.BRICKS, 5));
            player.getInventory().add(new ItemStack(Items.STONE_BRICKS, 5));
            assertEquals(InteractionResult.SUCCESS, use(site, player));
            // It reaches three blocks far, but there are only five.
            assertEquals(0, player.getInventory().countItem(Items.BRICKS));
            assertEquals(5, player.getInventory().countItem(Items.STONE_BRICKS));
            assertEquals(5, BlockPos.betweenClosedStream(site.center().offset(-5, 1, -5), site.center().offset(5, 1, 5))
                    .filter(pos -> site.level.getBlockState(pos).is(Blocks.BRICKS)).count());
            assertEquals(5, ToolWear.current(player.getMainHandItem()));
            assertEquals(InteractionResult.PASS, use(site, player));
        });
    }

    @Test
    void toolsPutThingsDown(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (var tool : List.of(GTTools.PICKAXE, GTMoreTools.GEM_PICKAXE)) {
                site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
                site.level.removeBlock(site.center().above(), false);
                ServerPlayer player = TestPlayers.holding(site.level, steel(tool));
                player.getInventory().add(new ItemStack(Items.TORCH, 2));
                assertEquals(InteractionResult.SUCCESS, use(site, player));
                assertTrue(site.level.getBlockState(site.center().above()).is(Blocks.TORCH));
                assertEquals(1, player.getInventory().countItem(Items.TORCH));
            }
        });
    }

    @Test
    void gemPickaxesKeepTheRestOfTheirHead(MinecraftServer server) {
        ItemStack worn = steel(GTMoreTools.GEM_PICKAXE);
        worn.set(GTDataComponents.TOOL_WEAR, ToolWear.maximum(worn) - 1);
        assertTrue(worn.getCraftingRemainingItem().is(part("toolHeadPickaxeGem", "Empty").getItem()));
    }

    private static InteractionResult use(TestSite site, ServerPlayer player) {
        ItemStack tool = player.getMainHandItem();
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(site.center()).add(0, 0.5, 0), Direction.UP, site.center(), false));
        InteractionResult result = tool.onItemUseFirst(context);
        return result != InteractionResult.PASS ? result : tool.useOn(context);
    }

    private static void assertRocks(TestSite site, Block block, Item rock) {
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, GTMoreTools.CLUB.get().create(ToolMaterials.of("Diamond", "Wood")));
        List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
        assertEquals(1, drops.size(), block.toString());
        assertTrue(drops.getFirst().getItem().is(rock), () -> block + " became " + drops.getFirst().getItem());
        assertTrue(drops.getFirst().getItem().getCount() <= 4);
    }

    private static ServerPlayer minedWith(TestSite site, DeferredItem<? extends MaterialToolItem> tool, Block block) {
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, steel(tool));
        player.gameMode.destroyBlock(site.center());
        return player;
    }

    private static void assertMines(TestSite site, DeferredItem<? extends MaterialToolItem> tool, Block block, Item drop) {
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, steel(tool));
        List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
        assertTrue(drops.stream().anyMatch(entity -> entity.getItem().is(drop)) || player.getInventory().countItem(drop) > 0, () -> block + " became " + drops);
    }

    private static void assertSpeed(float speed, DeferredItem<? extends MaterialToolItem> tool, Block block) {
        assertEquals(speed, steel(tool).getDestroySpeed(block.defaultBlockState()), 1e-4, tool.getId() + " on " + block);
    }

    private static int countOf(List<ItemEntity> drops, Item item) {
        return drops.stream().filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static ItemStack part(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }

    private static ItemStack steel(DeferredItem<? extends MaterialToolItem> tool) {
        return tool.get().create(ToolMaterials.of("Steel", "Wood"));
    }
}
