package gregtech.bee;

import gregtech.TestPlayers;
import gregtech.block.tree.TreeTypes;
import gregtech.cover.CoverHosts;
import gregtech.machine.Climate;
import gregtech.machine.TestSite;
import gregtech.registry.GTBees;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bumbliaries in a real world: who may take out what, and that nothing gets lost or doubled. */
@ExtendWith(EphemeralTestServerProvider.class)
class BumbliaryTest {
    private static final BeeKind WILD = BeeKind.of(0);
    /** They live anywhere, sting at once and always work. */
    private static final Genes TOUGH = new Genes(0, 5, 0, 1000, 3, 10_000, 10_000, 1300, true, true, true, true, true, true);

    /** Always a new one, because placing the same block again changes nothing. */
    private static BumbliaryBlockEntity place(TestSite site, String name) {
        site.level.removeBlock(site.center(), false);
        return site.place(site.center(), name, BumbliaryBlockEntity.class);
    }

    private static ItemStack bee(BeeStage stage, int count) {
        return BeeStacks.create(WILD, stage, count, TOUGH);
    }

    private static void settle(TestSite site, BumbliaryBlockEntity hive) {
        hive.set(hive.layout().royal(), bee(BeeStage.PRINCESS, 1));
        hive.set(hive.layout().drone(), bee(BeeStage.DRONE, 5));
        // A new one does not wait.
        site.tick(1, hive);
        assertTrue(hive.process().hasQueen());
        assertEquals(TOUGH.lifeSpan(), hive.process().life());
        assertEquals(3, hive.get(hive.layout().drone()).getCount());
    }

    private static void click(TestSite site, ServerPlayer player, Direction side) {
        BlockPos pos = site.center();
        player.setPos(Vec3.atCenterOf(pos.above()));
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false));
    }

    private static int count(List<ItemEntity> items, BeeStage life) {
        return items.stream().map(ItemEntity::getItem).filter(stack -> BeeStacks.is(stack, life)).mapToInt(ItemStack::getCount).sum();
    }

    @Test
    void aQueenLeavesHerChildrenAndCombs(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (String name : List.of("bumbliary", "advanced_bumbliary")) {
                BumbliaryBlockEntity hive = place(site, name);
                site.level.setBlockAndUpdate(site.center().below(), Blocks.GRASS_BLOCK.defaultBlockState());
                site.level.setBlockAndUpdate(site.center().east().below(), Blocks.GRASS_BLOCK.defaultBlockState());
                site.level.setBlockAndUpdate(site.center().east(), Blocks.POPPY.defaultBlockState());
                settle(site, hive);
                int children = hive.process().offspring().size();
                assertTrue(children >= 4 && children <= 6, children + " children");
                site.tick(TOUGH.lifeSpan(), hive);
                assertTrue(hive.process().hasEnded() && hive.hasSucceeded());
                assertTrue(BeeStacks.is(hive.get(hive.layout().royal()), BeeStage.PRINCESS), "The next one");
                int living = 0;
                for (int slot = 0; slot < hive.layout().slots(); slot++) {
                    ItemStack stack = hive.get(slot);
                    if (BeeStacks.is(stack, BeeStage.DRONE) || BeeStacks.is(stack, BeeStage.PRINCESS)) living += stack.getCount();
                }
                assertEquals(children + 3, living, "All children, and the drones in their slot");
            }
        });
    }

    @Test
    void whatIsInsideSurvivesSaving(MinecraftServer server) {
        TestSite.on(server, site -> {
            BumbliaryBlockEntity hive = place(site, "bumbliary");
            settle(site, hive);
            hive.set(0, new ItemStack(GTBees.comb(Comb.HONEY), 7));
            CompoundTag saved = hive.saveWithoutMetadata(site.level.registryAccess());
            BumbliaryBlockEntity copy = new BumbliaryBlockEntity(site.center(), hive.getBlockState());
            copy.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(saved, copy.saveWithoutMetadata(site.level.registryAccess()));
            assertEquals(hive.process().life(), copy.process().life());
            assertEquals(hive.process().offspring().size(), copy.process().offspring().size());
            assertEquals(TOUGH, copy.get(13).get(GTBees.GENES));
            assertEquals(7, copy.get(0).getCount());
        });
    }

    @Test
    void breakingItDropsEverythingButKillsTheBeesOfAQueen(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (boolean hasQueen : new boolean[] {true, false}) {
                BumbliaryBlockEntity hive = place(site, "bumbliary");
                if (hasQueen) settle(site, hive);
                else {
                    hive.set(13, bee(BeeStage.PRINCESS, 1));
                    hive.set(22, bee(BeeStage.DRONE, 5));
                }
                hive.set(8, new ItemStack(GTBees.comb(Comb.HONEY), 9));
                List<ItemEntity> dropped = site.itemsDroppedBy(() ->
                        TestPlayers.holding(site.level, ItemStack.EMPTY).gameMode.destroyBlock(site.center()));
                // One queen, three drones and the two that went with her.
                assertEquals(6, count(dropped, BeeStage.DEAD) + count(dropped, BeeStage.DRONE) + count(dropped, BeeStage.PRINCESS));
                assertEquals(hasQueen ? 6 : 0, count(dropped, BeeStage.DEAD));
                assertEquals(9, dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(GTBees.comb(Comb.HONEY))).mapToInt(ItemStack::getCount).sum());
                assertEquals(1, dropped.stream().filter(item -> item.getItem().is(GTBees.BUMBLIARY.asItem())).count(), "Also by hand, because it is made of wood");
            }
        });
    }

    @Test
    void anExplosionTakesTwoOfThreeStacks(MinecraftServer server) {
        TestSite.on(server, site -> {
            int kept = 0;
            for (int round = 0; round < 20; round++) {
                BumbliaryBlockEntity hive = place(site, "bumbliary");
                for (int slot : hive.layout().combs()) hive.set(slot, new ItemStack(GTBees.comb(Comb.ROCK), 2));
                hive.loseToExplosion();
                List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.removeBlock(site.center(), false));
                kept += dropped.stream().mapToInt(item -> item.getItem().getCount()).sum() / 2;
            }
            assertTrue(kept > 75 && kept < 165, kept + " of 360");
        });
    }

    @Test
    void pipesOnlyTakeWhatTheOriginalLetsThem(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (HiveLayout layout : List.of(HiveLayout.SIMPLE, HiveLayout.ADVANCED)) {
                BumbliaryBlockEntity hive = place(site, layout == HiveLayout.SIMPLE ? "bumbliary" : "advanced_bumbliary");
                for (int slot = 0; slot < layout.slots(); slot++) hive.set(slot, new ItemStack(Items.STONE));
                for (Direction side : Direction.values()) {
                    IItemHandler access = site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), side);
                    List<Integer> free = new ArrayList<>();
                    for (int slot = 0; slot < access.getSlots(); slot++) {
                        if (!access.extractItem(slot, 1, true).isEmpty()) free.add(slot);
                        assertEquals(1, access.insertItem(slot, new ItemStack(Items.STONE), true).getCount());
                    }
                    assertEquals(layout == HiveLayout.SIMPLE ? List.of(27, 28, 29, 30, 31, 32, 33, 34, 35)
                            : List.of(0, 4, 5, 9, 10, 11, 14, 15, 16, 17, 18, 19), free);
                }
                assertTrue(CoverHosts.isHost(hive));
                BumbliaryBlock block = (BumbliaryBlock) hive.getBlockState().getBlock();
                for (Direction side : Direction.values()) assertEquals(side != Direction.UP, block.allowsCover(hive.getBlockState(), side));
            }
        });
    }

    @Test
    void onlyAScoopGetsBeesOut(MinecraftServer server) {
        TestSite.on(server, site -> {
            try (StandIn scoop = StandIn.scoop()) {
                for (boolean hasScoop : new boolean[] {false, true}) {
                    BumbliaryBlockEntity hive = place(site, "bumbliary");
                    hive.set(13, bee(BeeStage.PRINCESS, 1));
                    hive.set(3, bee(BeeStage.DRONE, 2));
                    hive.set(0, new ItemStack(GTBees.comb(Comb.HONEY), 2));
                    ServerPlayer player = TestPlayers.holding(site.level, hasScoop ? StandIn.scoopItem() : ItemStack.EMPTY);
                    click(site, player, Direction.NORTH);
                    assertFalse(player.containerMenu instanceof BumbliaryMenu, "It opens at the top");
                    BumbliaryMenu menu = hive(player, hive, hasScoop);
                    for (int slot : new int[] {13, 3, 0}) menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
                    assertEquals(hasScoop, hive.get(13).isEmpty());
                    assertEquals(hasScoop, hive.get(3).isEmpty());
                    assertTrue(hive.get(0).isEmpty(), "Combs are for everybody");
                    // Back in: the princess and the drones find their places, and nothing else does.
                    player.getInventory().clearContent();
                    hive.set(13, ItemStack.EMPTY);
                    hive.set(3, ItemStack.EMPTY);
                    player.getInventory().setItem(9, bee(BeeStage.PRINCESS, 2));
                    player.getInventory().setItem(10, bee(BeeStage.SCANNED_DRONE, 5));
                    player.getInventory().setItem(11, bee(BeeStage.DEAD, 5));
                    for (int slot = 36; slot < 39; slot++) menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
                    assertEquals(1, hive.get(13).getCount());
                    assertEquals(1, player.getInventory().getItem(9).getCount(), "There is only room for one");
                    assertEquals(5, hive.get(22).getCount());
                    assertTrue(player.getInventory().getItem(10).isEmpty());
                    assertEquals(5, player.getInventory().getItem(11).getCount());
                    hive.set(13, bee(BeeStage.QUEEN, 1));
                    menu.clicked(13, 0, ClickType.QUICK_MOVE, player);
                    assertTrue(BeeStacks.is(hive.get(13), BeeStage.QUEEN), "Nobody gets a queen");
                }
            }
        });
    }

    /** Test players do not open screens, so this does what a click would. */
    private static BumbliaryMenu hive(ServerPlayer player, BumbliaryBlockEntity hive, boolean withScoop) {
        return new BumbliaryMenu(1, player.getInventory(), hive, withScoop || player.getAbilities().instabuild);
    }

    @Test
    void visitorsDisturbThem(MinecraftServer server) {
        TestSite.on(server, site -> {
            try (StandIn scoop = StandIn.scoop()) {
                for (HiveLayout layout : List.of(HiveLayout.SIMPLE, HiveLayout.ADVANCED)) {
                    BumbliaryBlockEntity hive = place(site, layout == HiveLayout.SIMPLE ? "bumbliary" : "advanced_bumbliary");
                    ServerPlayer player = TestPlayers.holding(site.level, StandIn.scoopItem());
                    click(site, player, Direction.UP);
                    assertEquals(layout.disturbance(), hive.process().rest());
                    assertEquals(1, player.getMainHandItem().getDamageValue());
                    hive.process().restore(0, 5, List.of());
                    player.setGameMode(GameType.CREATIVE);
                    click(site, player, Direction.UP);
                    assertEquals(5, hive.process().rest(), "Nobody minds a creative player");
                }
            }
        });
    }

    @Test
    void aThermometerTellsTheClimate(MinecraftServer server) {
        TestSite.on(server, site -> {
            BumbliaryBlockEntity hive = place(site, "bumbliary");
            List<String> messages = new ArrayList<>();
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(GTTools.THERMOMETER.get()), messages::add);
            click(site, player, Direction.NORTH);
            assertEquals(1, messages.size());
            HiveClimate climate = HiveClimate.at(site.level, site.center());
            assertEquals(Climate.temperature(site.level, site.center()), climate.temperature());
            assertEquals(climate, hive.climate());
            assertTrue(messages.getFirst().contains(climate.temperature() + "") || messages.getFirst().contains("bee.climate"), messages.getFirst());
        });
    }

    @Test
    void flowersSpreadAndEveryFamilyFindsWhatItLikes(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos hive = site.center();
            for (var entry : List.of(Map.entry(BeeFamily.WATER, Blocks.WATER), Map.entry(BeeFamily.NETHER, Blocks.WITHER_ROSE),
                    Map.entry(BeeFamily.END, Blocks.DRAGON_EGG), Map.entry(BeeFamily.ROCK, Blocks.COBBLESTONE),
                    Map.entry(BeeFamily.JUNGLE, Blocks.COCOA), Map.entry(BeeFamily.FROZEN, Blocks.PACKED_ICE),
                    Map.entry(BeeFamily.SHROOM, Blocks.MYCELIUM), Map.entry(BeeFamily.SANDY, Blocks.POTTED_CACTUS),
                    Map.entry(BeeFamily.CLAY, Blocks.CLAY), Map.entry(BeeFamily.SATANIC, Blocks.SOUL_SAND),
                    Map.entry(BeeFamily.INDUSTRIAL, GTTrees.RUBBER_RESIN_HOLE.get()),
                    Map.entry(BeeFamily.MAGIC, GTTrees.get(TreeTypes.RAINBOWOOD).leaves().get()),
                    Map.entry(BeeFamily.NORMAL, Blocks.POTTED_DANDELION), Map.entry(BeeFamily.ROYAL, Blocks.SUNFLOWER))) {
                BlockPos place = hive.offset(2, -1, 3);
                assertFalse(FlowerSearch.finds(site.level, hive, entry.getKey(), 3, new Random(1)), entry.toString());
                site.level.setBlock(place, entry.getValue().defaultBlockState(), 2 | 16);
                assertTrue(FlowerSearch.finds(site.level, hive, entry.getKey(), 3, new Random(1)), entry.toString());
                assertFalse(FlowerSearch.finds(site.level, hive, entry.getKey(), 1, new Random(1)), entry.toString());
                site.level.setBlock(place, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            for (BlockPos ground : BlockPos.betweenClosed(hive.offset(-4, -2, -4), hive.offset(4, -2, 4))) {
                site.level.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            site.level.setBlock(hive.offset(1, -1, 1), Blocks.POPPY.defaultBlockState(), 2);
            Random random = new Random(5);
            for (int i = 0; i < 60; i++) assertTrue(FlowerSearch.finds(site.level, hive, BeeFamily.NORMAL, 3, random));
            long poppies = BlockPos.betweenClosedStream(hive.offset(-5, -1, -5), hive.offset(5, -1, 5)).filter(pos -> site.level.getBlockState(pos).is(Blocks.POPPY)).count();
            assertTrue(poppies > 1 && poppies < 62, poppies + " poppies");
        });
    }
}
