package gregtech.block.explosive;

import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTExplosives;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import gregtech.tool.electric.ElectricToolItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What lights sticks of dynamite, and what they break and drop. */
@ExtendWith(EphemeralTestServerProvider.class)
class DynamiteTest {
    private static BlockState stick(int id, Direction facing) {
        return GTExplosives.byId().get(id).get().defaultBlockState().setValue(DynamiteBlock.FACING, facing);
    }

    private static final int DYNAMITE = 32_713;
    private static final int STRONG = 32_712;

    private static void rock(TestSite site, BlockState state) {
        TestLevels.loadEntities(site.level, site.center());
        BlockPos.betweenClosed(site.center().offset(-2, -2, -2), site.center().offset(2, 2, 2)).forEach(pos -> site.level.setBlockAndUpdate(pos, state));
    }

    private static List<ItemEntity> drops(TestSite site) {
        return site.level.getEntitiesOfClass(ItemEntity.class, new AABB(site.center()).inflate(4));
    }

    private static int count(TestSite site, Item item) {
        return drops(site).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int left(TestSite site, BlockState state) {
        return (int) BlockPos.betweenClosedStream(site.center().offset(-2, -2, -2), site.center().offset(2, 2, 2))
                .filter(pos -> site.level.getBlockState(pos).is(state.getBlock())).count();
    }

    private static void clear(TestSite site) {
        drops(site).forEach(ItemEntity::discard);
        rock(site, Blocks.AIR.defaultBlockState());
    }

    @Test
    void theirNumbersAreThoseOfTheOriginal(MinecraftServer server) {
        assertEquals(List.of(10, 3), List.of(GTExplosives.BOOMSTICK.get().power(), GTExplosives.BOOMSTICK.get().fortune()));
        assertEquals(List.of(10, 5), List.of(GTExplosives.DYNAMITE.get().power(), GTExplosives.DYNAMITE.get().fortune()));
        assertEquals(List.of(40, 5), List.of(GTExplosives.STRONG_DYNAMITE.get().power(), GTExplosives.STRONG_DYNAMITE.get().fortune()));
        assertTrue(OldItems.find(OldItems.MACHINES, 32_104).contains(GTExplosives.BOOMSTICK.asItem()));
    }

    @Test
    void everythingAroundItDrops(MinecraftServer server) {
        TestSite.on(server, site -> {
            rock(site, Blocks.STONE.defaultBlockState());
            site.level.setBlockAndUpdate(site.center().above(), Blocks.OBSIDIAN.defaultBlockState());
            BlockPos chest = site.center().below();
            site.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) site.level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 7));
            DynamiteBlock.explode(site.level, site.center(), stick(DYNAMITE, Direction.UP));
            assertEquals(24, count(site, Items.COBBLESTONE));
            assertEquals(7, count(site, Items.DIAMOND));
            assertEquals(1, count(site, Items.CHEST));
            assertEquals(125 - 27, left(site, Blocks.STONE.defaultBlockState()));
            assertTrue(site.level.getBlockState(site.center().above()).is(Blocks.OBSIDIAN));
            clear(site);
        });
    }

    @Test
    void aSunkStickBreaksWhatIsAroundTheHole(MinecraftServer server) {
        TestSite.on(server, site -> {
            rock(site, Blocks.STONE.defaultBlockState());
            BlockPos hole = site.center();
            site.level.setBlockAndUpdate(hole.east(), stick(STRONG, Direction.EAST).setValue(DynamiteBlock.SUNK, true));
            DynamiteBlock.explode(site.level, hole.east(), site.level.getBlockState(hole.east()));
            assertTrue(site.level.getBlockState(hole.west()).isAir());
            assertFalse(site.level.getBlockState(hole.east(2)).isAir());
            assertEquals(26, count(site, Items.COBBLESTONE));
            clear(site);
        });
    }

    @Test
    void oneSetsOffTheOthers(MinecraftServer server) {
        TestSite.on(server, site -> {
            rock(site, stick(DYNAMITE, Direction.UP));
            DynamiteBlock.explode(site.level, site.center(), stick(DYNAMITE, Direction.UP));
            assertEquals(0, left(site, stick(DYNAMITE, Direction.UP)));
            assertEquals(0, drops(site).size());
            site.level.setBlockAndUpdate(site.center(), stick(DYNAMITE, Direction.UP));
            site.level.explode(null, site.center().getX() + 0.5, site.center().getY() + 1.5, site.center().getZ() + 0.5, 2, Level.ExplosionInteraction.TNT);
            assertTrue(site.level.getBlockState(site.center()).isAir());
            assertEquals(0, count(site, GTExplosives.DYNAMITE.asItem()));
            clear(site);
        });
    }

    private static void burn(TestSite site, int ticks) {
        for (int i = 0; i < ticks; i++) if (site.level.getBlockEntity(site.center()) instanceof DynamiteBlockEntity stick) stick.burn();
    }

    @Test
    void fuses(MinecraftServer server) {
        TestSite.on(server, site -> {
            TestLevels.loadEntities(site.level, site.center());
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, stick(DYNAMITE, Direction.UP));
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.FIRE_CHARGE));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            // Flint and steel does not always work, so it may take a few tries.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            for (int i = 0; i < 60 && !site.level.getBlockState(pos).getValue(DynamiteBlock.LIT); i++) {
                player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            }
            assertTrue(site.level.getBlockState(pos).getValue(DynamiteBlock.LIT));
            DynamiteBlockEntity stick = (DynamiteBlockEntity) site.level.getBlockEntity(pos);
            assertEquals(100, stick.fuse());
            assertEquals(15, site.level.getSignal(pos, Direction.UP));
            burn(site, 10);
            assertEquals(90, stick.fuse());
            DynamiteBlock block = GTExplosives.DYNAMITE.get();
            assertFalse(block.activateRemotely(site.level, pos), "The remote forgets it");
            assertEquals(20, stick.fuse());
            burn(site, 5);
            block.activateRemotely(site.level, pos);
            assertEquals(15, stick.fuse(), "Not longer again");
            burn(site, 14);
            assertFalse(site.level.getBlockState(pos).isAir());
            burn(site, 1);
            assertTrue(site.level.getBlockState(pos).isAir());
        });
    }

    @Test
    void redstoneAndFireLightIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            TestLevels.loadEntities(site.level, site.center());
            BlockPos pos = site.center();
            for (BlockState cause : List.of(Blocks.REDSTONE_BLOCK.defaultBlockState(), Blocks.FIRE.defaultBlockState())) {
                site.level.setBlockAndUpdate(pos, stick(DYNAMITE, Direction.UP));
                site.level.getBlockState(pos).tick(site.level, pos, site.level.random);
                assertFalse(site.level.getBlockState(pos).getValue(DynamiteBlock.LIT));
                site.level.setBlock(pos.east(), cause, 2);
                site.level.getBlockState(pos).tick(site.level, pos, site.level.random);
                assertTrue(site.level.getBlockState(pos).getValue(DynamiteBlock.LIT), cause.toString());
                site.level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 2);
                site.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
            // Without rock behind it nothing is sunk.
            site.level.setBlockAndUpdate(pos, stick(DYNAMITE, Direction.EAST).setValue(DynamiteBlock.SUNK, true));
            site.level.setBlockAndUpdate(pos.west(), Blocks.GRANITE.defaultBlockState());
            site.level.getBlockState(pos).tick(site.level, pos, site.level.random);
            assertTrue(site.level.getBlockState(pos).getValue(DynamiteBlock.SUNK));
            site.level.setBlockAndUpdate(pos.west(), Blocks.OAK_PLANKS.defaultBlockState());
            site.level.getBlockState(pos).tick(site.level, pos, site.level.random);
            assertFalse(site.level.getBlockState(pos).getValue(DynamiteBlock.SUNK));
        });
    }

    @Test
    void aDrillSinksSticksFromTheInventory(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos rock = site.center();
            site.level.setBlockAndUpdate(rock, Blocks.STONE.defaultBlockState());
            ElectricToolItem drill = GTElectricTools.get("hand_drill_lv");
            ItemStack tool = drill.create(ToolMaterials.of("Steel", "StainlessSteel"), 100_000, 50_000);
            ServerPlayer player = TestPlayers.holding(site.level, tool);
            player.getInventory().setItem(20, GTExplosives.BOOMSTICK.toStack(5));
            player.getInventory().setItem(30, GTExplosives.DYNAMITE.toStack(5));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(rock).add(0.5, 0, 0), Direction.EAST, rock, false);
            assertTrue(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, rock, hit)).isCanceled());
            BlockState sunk = site.level.getBlockState(rock.east());
            assertTrue(sunk.is(GTExplosives.DYNAMITE) && sunk.getValue(DynamiteBlock.SUNK));
            assertEquals(Direction.EAST, sunk.getValue(DynamiteBlock.FACING));
            assertEquals(4, player.getInventory().getItem(30).getCount());
            assertEquals(5, player.getInventory().getItem(20).getCount());
            assertTrue(drill.stored(tool) < 50_000);
            assertEquals(0, GTExplosives.DYNAMITE.toStack().getComponentsPatch().size());
            // Not into wood.
            site.level.setBlockAndUpdate(rock, Blocks.OAK_PLANKS.defaultBlockState());
            site.level.setBlockAndUpdate(rock.east(), Blocks.AIR.defaultBlockState());
            assertFalse(NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, rock, hit)).isCanceled());
        });
    }
}
