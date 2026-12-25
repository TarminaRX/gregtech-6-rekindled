package gregtech.machine.storage;

import gregtech.machine.storage.garbage.EnderGarbageProbe;
import gregtech.registry.GTStorage;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ChestTest {
    private static final String CHEST = "chest/bronze";

    private static int count(IItemHandler items) {
        return IntStream.range(0, items.getSlots()).map(slot -> items.getStackInSlot(slot).getCount()).sum();
    }

    private static int count(List<ItemEntity> dropped) {
        return dropped.stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    @Test
    void thereAreAllOfTheOriginal(MinecraftServer server) {
        assertEquals(121, GTStorage.chests().size());
        assertEquals(120, GTStorage.safes().count());
        assertEquals(60, GTStorage.drawers().size());
        assertEquals(120, GTStorage.lockers().count());
        assertEquals(120, GTStorage.craftingTables().count());
    }

    @Test
    void opensUnlessSomethingIsOnTop(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), CHEST, ChestBlockEntity.class);
            chest.inventory().setStackInSlot(53, new ItemStack(Items.APPLE, 7));
            ServerPlayer player = site.player();
            assertTrue(site.click(player, Direction.NORTH).consumesAction());
            SlotsMenu menu = (SlotsMenu) player.containerMenu;
            assertEquals(54 + 36, menu.slots.size());
            assertEquals(7, menu.getSlot(53).getItem().getCount());
            menu.quickMoveStack(player, 53);
            assertEquals(7, player.getInventory().countItem(Items.APPLE));
            assertEquals(0, count(chest.inventory()));
            menu.quickMoveStack(player, menu.slots.size() - 1);
            assertEquals(7, chest.inventory().getStackInSlot(0).getCount());
            StorageSite.close(player);

            site.site().level.setBlockAndUpdate(site.center().above(), Blocks.STONE.defaultBlockState());
            assertTrue(site.click(player, Direction.NORTH).consumesAction());
            assertFalse(StorageSite.hasMenu(player));
        });
    }

    @Test
    void pipesReachItAndComparatorsReadIt(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), CHEST, ChestBlockEntity.class);
            BlockState state = chest.getBlockState();
            assertEquals(0, state.getAnalogOutputSignal(site.site().level, site.center()));
            for (Direction side : Direction.values()) {
                assertEquals(ItemStack.EMPTY, site.items(site.center(), side).insertItem(side.ordinal(), new ItemStack(Items.STONE, 64), false));
            }
            assertEquals(1 + 14 * 6 / 54, state.getAnalogOutputSignal(site.site().level, site.center()));
            for (int slot = 0; slot < 54; slot++) chest.inventory().setStackInSlot(slot, new ItemStack(Items.STONE, 64));
            assertEquals(15, state.getAnalogOutputSignal(site.site().level, site.center()));
            assertEquals(64, site.items(site.center(), Direction.UP).extractItem(53, 64, false).getCount());
        });
    }

    @Test
    void keepsItsContentsThroughSavingAndBreaking(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), CHEST, ChestBlockEntity.class);
            for (int slot = 0; slot < 54; slot++) chest.inventory().setStackInSlot(slot, new ItemStack(Items.STONE, slot + 1));
            ChestBlockEntity loaded = site.reload(chest);
            assertEquals(54 * 55 / 2, count(loaded.inventory()));
            assertEquals(54 * 55 / 2, count(site.site().itemsDroppedBy(() -> site.site().level.removeBlock(site.center(), false))));
        });
    }

    /** Two of three stacks end up in the garbage, and none is just gone. */
    @Test
    void explosionsTakeMostOfIt(MinecraftServer server) {
        StorageSite.on(server, site -> {
            int kept = 0;
            for (int round = 0; round < 10; round++) {
                ChestBlockEntity chest = site.place(site.center(), "chest/lead", ChestBlockEntity.class);
                for (int slot = 0; slot < 54; slot++) chest.inventory().setStackInSlot(slot, new ItemStack(Items.NAUTILUS_SHELL));
                long before = EnderGarbageProbe.count(site.site().level, Items.NAUTILUS_SHELL);
                List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.site().level.explode(null, 8.5, 201.2, 8.5, 6, Level.ExplosionInteraction.TNT));
                assertTrue(site.site().level.getBlockState(site.center()).isAir());
                int shells = dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.NAUTILUS_SHELL)).mapToInt(ItemStack::getCount).sum();
                assertEquals(54, shells + EnderGarbageProbe.count(site.site().level, Items.NAUTILUS_SHELL) - before);
                kept += shells;
            }
            assertEquals(540 / 3, kept, 60);
        });
    }

    @Test
    void treasureWaitsForTheFirstVisitor(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), "chest/mossy_stone", ChestBlockEntity.class);
            ItemStack placed = chest.getBlockState().getBlock().asItem().getDefaultInstance();
            placed.set(DataComponents.CONTAINER_LOOT, new SeededContainerLoot(BuiltInLootTables.SIMPLE_DUNGEON, 5));
            placed.set(DataComponents.CUSTOM_NAME, Component.literal("Old Chest"));
            chest.applyComponentsFromItemStack(placed);
            assertTrue(chest.hasLoot());
            assertTrue(site.reload(chest).hasLoot());

            // Whoever takes it down gets the chest with the secret still in it.
            ChestBlockEntity loaded = (ChestBlockEntity) site.site().level.getBlockEntity(site.center());
            List<ItemStack> drops = Block.getDrops(loaded.getBlockState(), site.site().level, site.center(), loaded);
            assertEquals(1, drops.size());
            assertTrue(ItemStack.isSameItemSameComponents(placed, drops.getFirst()));

            ServerPlayer player = site.player();
            site.click(player, Direction.NORTH);
            assertFalse(loaded.hasLoot());
            assertTrue(count(loaded.inventory()) > 0);
            assertEquals("Old Chest", loaded.getName().getString());
            int found = count(loaded.inventory());
            StorageSite.close(player);
            site.click(player, Direction.NORTH);
            assertEquals(found, count(loaded.inventory()));
        });
    }

    @Test
    void trappedOnesGiveRedstoneWhileSomebodyLooks(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), CHEST, ChestBlockEntity.class);
            ServerPlayer player = site.player();
            site.click(player, Direction.NORTH);
            assertFalse(site.site().level.hasNeighborSignal(site.center().east()));
            StorageSite.close(player);

            chest.setTrapped(true);
            site.click(player, Direction.NORTH);
            assertTrue(site.site().level.hasNeighborSignal(site.center().east()));
            ServerPlayer second = site.player();
            site.click(second, Direction.NORTH);
            StorageSite.close(player);
            assertTrue(site.site().level.hasNeighborSignal(site.center().east()));
            StorageSite.close(second);
            assertFalse(site.site().level.hasNeighborSignal(site.center().east()));
        });
    }

    @Test
    void theScreenClosesWhenTheChestIsGone(MinecraftServer server) {
        StorageSite.on(server, site -> {
            site.place(site.center(), CHEST, ChestBlockEntity.class);
            ServerPlayer player = site.player();
            site.click(player, Direction.NORTH);
            assertTrue(player.containerMenu.stillValid(player));
            player.setPos(8, 200, 60);
            assertFalse(player.containerMenu.stillValid(player));
            player.setPos(8, 200, 6);
            site.site().level.removeBlock(site.center(), false);
            assertFalse(player.containerMenu.stillValid(player));
        });
    }

    @Test
    void wrenchesTurnItSideways(MinecraftServer server) {
        StorageSite.on(server, site -> {
            site.place(site.center(), CHEST, ChestBlockEntity.class);
            BlockPos pos = site.center();
            ServerPlayer player = site.player(StorageSite.tool(GTTools.WRENCH.get()));
            site.click(player, Direction.EAST);
            assertEquals(Direction.EAST, site.site().level.getBlockState(pos).getValue(ChestBlock.FACING));
            site.click(player, Direction.UP);
            assertEquals(Direction.EAST, site.site().level.getBlockState(pos).getValue(ChestBlock.FACING));
        });
    }

    @Test
    void aPlayerCanTakeEverythingAtOnce(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), CHEST, ChestBlockEntity.class);
            chest.inventory().setStackInSlot(0, new ItemStack(Items.STONE, 64));
            chest.inventory().setStackInSlot(1, new ItemStack(Items.IRON_SWORD));
            ServerPlayer player = site.player(new ItemStack(Items.STONE, 10));
            assertEquals(64, chest.emptyInto(player));
            assertEquals(64, player.getMainHandItem().getCount());
            assertEquals(74, player.getInventory().countItem(Items.STONE));
            assertEquals(1, count(chest.inventory()));
            assertEquals(1, chest.emptyInto(player));
            assertEquals(0, chest.emptyInto(player));
        });
    }
}
