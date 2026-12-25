package gregtech.block.misc;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.machine.TestSite;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTGround;
import gregtech.registry.GTMiscBlocks;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Spikes, bars, coins, what lies on the ground, certificates, the absorber and ores in mud. */
@ExtendWith(EphemeralTestServerProvider.class)
class MiscBlocksTest {
    private static LivingEntity creature(TestSite site, EntityType<? extends LivingEntity> type) {
        return type.create(site.level);
    }

    private static ItemStack part(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    // Spikes

    @Test
    void spikesHurtWhoTheyWereMadeFor(MinecraftServer server) {
        TestSite.on(server, site -> {
            LivingEntity cow = creature(site, EntityType.COW);
            LivingEntity golem = creature(site, EntityType.IRON_GOLEM);
            LivingEntity skeleton = creature(site, EntityType.SKELETON);
            LivingEntity slime = creature(site, EntityType.SLIME);
            float[][] expected = { // cow, golem, skeleton, slime
                    {5, 0, 0, 0}, {10, 10, 10, 10}, {8, 0, 8, 8}, {8, 0, 8, 8}, {15, 15, 15, 15}, {50, 50, 50, 50}, {2, 0, 0, 20}, {2, 0, 0, 0}, {2, 0, 20, 0}, {2, 0, 0, 0}};
            for (SpikeType type : SpikeType.values()) {
                float[] row = expected[type.ordinal()];
                assertEquals(List.of(row[0], row[1], row[2], row[3]), List.of(type.damageTo(cow), type.damageTo(golem), type.damageTo(skeleton), type.damageTo(slime)), type.path());
            }
            assertEquals(20, SpikeType.LEAD.damageTo(creature(site, EntityType.SPIDER)));
            assertEquals(20, SpikeType.SILVER.damageTo(creature(site, EntityType.ENDERMAN)));
            assertEquals(2, SpikeType.SILVER.damageTo(creature(site, EntityType.ENDER_DRAGON)));
            BlockState wall = GTMiscBlocks.spikes().get(SpikeType.STEEL).wall().get().defaultBlockState();
            wall.entityInside(site.level, site.center(), cow);
            assertEquals(cow.getMaxHealth() - 5, cow.getHealth());
            LivingEntity second = creature(site, EntityType.COW);
            GTMiscBlocks.spikes().get(SpikeType.STEEL).block().get().defaultBlockState().entityInside(site.level, site.center(), second);
            assertEquals(second.getMaxHealth() - 2.5F, second.getHealth(), "Half as much in all directions");
        });
    }

    @Test
    void onlyFallingSpikesFall(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (boolean falls : new boolean[] {false, true}) {
                GTMiscBlocks.Spikes spikes = GTMiscBlocks.spikes().get(SpikeType.STEEL);
                BlockState state = (falls ? spikes.falling() : spikes.block()).get().defaultBlockState();
                site.level.setBlockAndUpdate(site.center(), state);
                state.tick(site.level, site.center(), site.level.random);
                assertEquals(falls, site.level.isEmptyBlock(site.center()));
            }
        });
    }

    // Bars

    private static void click(TestSite site, ServerPlayer player, BlockPos pos, Direction face, double x, double y, double z) {
        ItemStack held = player.getMainHandItem();
        held.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x, y, z), face, pos, false)));
    }

    @Test
    void barsAreBuiltSideBySide(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, GTMiscBlocks.bars().get(BarsType.STEEL).toStack(10));
            player.setPos(site.center().getCenter().add(0, 2, 2));
            BlockPos floor = site.center().below();
            site.level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            click(site, player, floor, Direction.UP, 0.5, 1, 0.1);
            assertEquals(List.of(Direction.NORTH), BarsBlock.sidesOf(site.level.getBlockState(site.center())));
            click(site, player, floor, Direction.UP, 0.1, 1, 0.5);
            assertEquals(List.of(Direction.NORTH, Direction.WEST), BarsBlock.sidesOf(site.level.getBlockState(site.center())));
            click(site, player, floor, Direction.UP, 0.5, 1, 0.9);
            // Wherever the last click goes, it closes the gap.
            click(site, player, floor, Direction.UP, 0.5, 1, 0.1);
            assertEquals(BarsBlock.SIDES, BarsBlock.sidesOf(site.level.getBlockState(site.center())));
            assertEquals(6, player.getMainHandItem().getCount());
            BlockState bars = site.level.getBlockState(site.center());
            assertEquals(4, Block.getDrops(bars, site.level, site.center(), null).stream().mapToInt(ItemStack::getCount).sum());
        });
    }

    // On the ground

    @Test
    void ingotsPileUpAndNoneGetLost(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            for (BlockPos place : List.of(pos, pos.above())) {
                site.level.setBlockAndUpdate(place, GTMiscBlocks.laidItems(LaidKind.INGOTS).get().defaultBlockState());
                ((LaidItemsBlockEntity) site.level.getBlockEntity(place)).setStack(part("ingot", "Steel", place == pos ? 40 : 1));
            }
            ServerPlayer player = TestPlayers.holding(site.level, part("ingot", "Steel", 30));
            LaidItemsBlock.click(site.level, pos, player, player.getMainHandItem());
            LaidItemsBlockEntity laid = (LaidItemsBlockEntity) site.level.getBlockEntity(pos);
            assertEquals(64, laid.stack().getCount());
            assertEquals(6, player.getMainHandItem().getCount());

            LaidItemsBlock.click(site.level, pos, player, new ItemStack(Items.STICK));
            assertTrue(site.level.isEmptyBlock(pos.above()), "Towers shrink from above");
            assertEquals(64, laid.stack().getCount());
            assertEquals(7, player.getInventory().countItem(part("ingot", "Steel", 1).getItem()));

            LaidItemsBlockEntity loaded = new LaidItemsBlockEntity(pos, laid.getBlockState());
            loaded.loadWithComponents(laid.saveWithFullMetadata(site.level.registryAccess()), site.level.registryAccess());
            assertTrue(ItemStack.matches(laid.stack(), loaded.stack()));
            assertEquals(64, Block.getDrops(laid.getBlockState(), site.level, pos, laid).getFirst().getCount());
        });
    }

    @Test
    void pilesLookLikeTheirCount(MinecraftServer server) {
        for (LaidKind kind : Set.of(LaidKind.PLATES, LaidKind.INGOTS)) {
            for (int count = 1; count <= LaidKind.MOST; count++) {
                double volume = kind.boxes(count).stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
                assertEquals(count * (kind == LaidKind.INGOTS ? 3 * 2 * 7 : 7 * 7), volume, 0.001);
            }
            assertEquals(16, kind.height(LaidKind.MOST));
        }
    }

    // Coins

    @Test
    void coinsGatherInPiles(MinecraftServer server) {
        TestSite.on(server, site -> {
            CoinData gold = CoinData.ancient(MaterialCatalog.get().material("Gold"));
            assertEquals(gold, CoinData.CODEC.parse(NbtOps.INSTANCE, CoinData.CODEC.encodeStart(NbtOps.INSTANCE, gold).getOrThrow()).getOrThrow());
            assertEquals(0, gold.picture().thickness(0, 0));
            assertEquals(3, gold.picture().thickness(1, 5));
            assertEquals(List.of(new MaterialAmount("Gold", MaterialUnits.UNIT / 9)), ItemContents.of(GTMiscBlocks.coins(gold, 1)).orElseThrow());

            ItemStack minted = new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("coin/gold")));
            assertEquals(CoinData.smooth(gold.materialUsed()), CoinItem.dataOf(minted));
            assertTrue(ItemStack.matches(minted, GTMiscBlocks.coins(CoinData.smooth(gold.materialUsed()), 1)));

            ItemEntity entity = new ItemEntity(site.level, 0, 0, 0, GTMiscBlocks.coins(gold, 60));
            entity.setPos(site.center().getBottomCenter());
            assertTrue(CoinItem.gather(entity), "Not in the air");
            entity.setOnGround(true);
            assertFalse(CoinItem.gather(entity));
            CoinBlockEntity coins = (CoinBlockEntity) site.level.getBlockEntity(site.center());
            assertEquals(60, coins.total());
            assertEquals(196, coins.pour(200, site.level.random), "256 fit in");
            assertEquals(256, coins.drops().stream().mapToInt(ItemStack::getCount).sum());

            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            CoinBlock.click(coins, 3, player, ItemStack.EMPTY);
            assertEquals(255, coins.total());
            ItemStack got = player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).findFirst().orElseThrow();
            assertTrue(ItemStack.isSameItemSameComponents(got, coins.stack(1)));
            CoinBlock.click(coins, 3, player, got);
            assertEquals(256, coins.total());
            CoinBlock.click(coins, 3, player, GTMiscBlocks.coins(CoinData.smooth(MaterialCatalog.get().material("Gold")), 1));
            assertEquals(256, coins.total(), "Another coin does not belong there");
        });
    }

    // Certificate and lantern

    @Test
    void certificatesKnowTheirOwners(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(Supporters.Rank.GOLD, Supporters.rankOf("Bear989Sr"), "Gold goes before silver");
            assertEquals(Supporters.Rank.NONE, Supporters.rankOf("tester"));
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, GTMiscBlocks.CERTIFICATE.get().defaultBlockState());
            CertificateBlockEntity certificate = (CertificateBlockEntity) site.level.getBlockEntity(pos);
            ItemStack named = GTMiscBlocks.CERTIFICATE.toStack();
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Somebody"));
            certificate.applyComponentsFromItemStack(named);
            ItemStack drop = Block.getDrops(certificate.getBlockState(), site.level, pos, certificate).getFirst();
            assertEquals("Somebody", drop.getHoverName().getString());
            assertTrue(SupporterGifts.of(server).remember("Somebody"));
            assertFalse(SupporterGifts.of(server).remember("SOMEBODY"));
        });
    }

    @Test
    void absorberNeedsAnEggOrAHead(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), GTMiscBlocks.MAGIC_FIELD_ABSORBER.get().defaultBlockState());
            MagicFieldAbsorberBlockEntity absorber = (MagicFieldAbsorberBlockEntity) site.level.getBlockEntity(site.center());
            site.tick(1, absorber);
            assertFalse(site.level.getBlockState(site.center()).getValue(MagicFieldAbsorberBlock.ACTIVE));
            for (Block trophy : List.of(Blocks.DRAGON_EGG, Blocks.SKELETON_SKULL, Blocks.PLAYER_HEAD)) {
                site.level.setBlockAndUpdate(site.center().above(), trophy.defaultBlockState());
                site.tick(1, absorber);
                assertTrue(site.level.getBlockState(site.center()).getValue(MagicFieldAbsorberBlock.ACTIVE), trophy.toString());
                site.level.removeBlock(site.center().above(), false);
                site.tick(1, absorber);
                assertFalse(site.level.getBlockState(site.center()).getValue(MagicFieldAbsorberBlock.ACTIVE));
            }
        });
    }

    // Ores

    @Test
    void dirtyWaterTurnsSandOresIntoMudOres(MinecraftServer server) {
        for (OreKind kind : List.of(OreKind.NORMAL, OreKind.SMALL)) {
            for (String sand : List.of("sand", "red_sand")) {
                GTOreBlocks.all().get(OreBlockTypes.get(sand, kind)).forEach((material, ore) ->
                        assertEquals(GTOreBlocks.all().get(OreBlockTypes.get("mud", kind)).get(material).get().defaultBlockState(), GTGround.asMud(ore.get().defaultBlockState())));
            }
        }
        assertNotNull(GTOreBlocks.all().get(OreBlockTypes.get("prismarine_dark", OreKind.BROKEN)));
    }
}
