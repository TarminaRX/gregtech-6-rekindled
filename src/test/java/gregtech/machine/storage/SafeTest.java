package gregtech.machine.storage;

import gregtech.cover.Covers;
import gregtech.registry.GTStorage;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SafeTest {
    private static final String SAFE = "safe/steel";
    private static final String LOCKED = "locked_safe/steel";

    private static float progress(StorageSite site, ServerPlayer player) {
        return site.site().level.getBlockState(site.center()).getDestroyProgress(player, site.site().level, site.center());
    }

    @Test
    void theFirstVisitorIsTheOwner(MinecraftServer server) {
        StorageSite.on(server, site -> {
            SafeBlockEntity safe = site.place(site.center(), SAFE, SafeBlockEntity.class);
            ServerPlayer owner = site.player();
            ServerPlayer thief = site.player();
            // Only the front opens.
            site.click(owner, Direction.EAST);
            assertFalse(StorageSite.hasMenu(owner));
            site.click(owner, Direction.NORTH);
            assertTrue(StorageSite.hasMenu(owner));
            assertEquals(15 + 36, owner.containerMenu.slots.size());
            assertTrue(owner.containerMenu.stillValid(owner));

            assertTrue(site.click(thief, Direction.NORTH).consumesAction());
            assertFalse(StorageSite.hasMenu(thief));
            assertFalse(new SlotsMenu(1, thief.getInventory(), safe, SlotsMenu.Layout.SAFE, 0).stillValid(thief));

            // Also after a restart, and clients hear about it.
            safe = site.reload(safe);
            assertFalse(safe.mayUse(thief));
            assertTrue(safe.mayUse(owner));
            assertEquals(owner.getUUID(), safe.getUpdateTag(site.site().level.registryAccess()).getUUID("owner"));
        });
    }

    @Test
    void strangersCannotBreakTurnOrCoverIt(MinecraftServer server) {
        StorageSite.on(server, site -> {
            BlockPos pos = site.center();
            SafeBlockEntity safe = site.place(pos, SAFE, SafeBlockEntity.class);
            ServerPlayer owner = site.player(StorageSite.tool(GTTools.WRENCH.get()));
            ServerPlayer thief = site.player(StorageSite.tool(GTTools.WRENCH.get()));
            assertTrue(safe.mayUse(owner));
            assertTrue(progress(site, owner) > 0);
            assertEquals(0, progress(site, thief));

            site.click(thief, Direction.EAST);
            assertEquals(Direction.NORTH, site.site().level.getBlockState(pos).getValue(SafeBlock.FACING));
            site.click(owner, Direction.EAST);
            assertEquals(Direction.EAST, site.site().level.getBlockState(pos).getValue(SafeBlock.FACING));

            ItemStack plate = StorageSite.item("plate/bronze");
            site.click(site.player(plate.copy()), Direction.WEST);
            assertNull(Covers.of(safe));
            owner.setItemInHand(InteractionHand.MAIN_HAND, plate.copy());
            site.click(owner, Direction.WEST);
            assertTrue(Covers.at(safe, Direction.WEST) != null);

            site.click(site.player(StorageSite.tool(GTTools.CROWBAR.get())), Direction.WEST);
            assertTrue(Covers.at(safe, Direction.WEST) != null);
        });
    }

    @Test
    void noPipeGetsAnythingOut(MinecraftServer server) {
        StorageSite.on(server, site -> {
            for (String kind : List.of(SAFE, LOCKED)) {
                site.place(site.center(), kind, SafeBlockEntity.class);
                for (Direction side : Direction.values()) assertNull(site.items(site.center(), side));
                assertNull(site.items(site.center(), null));
            }
        });
    }

    @Test
    void aKeyLocksAndUnlocks(MinecraftServer server) {
        StorageSite.on(server, site -> {
            SafeBlockEntity safe = site.place(site.center(), LOCKED, SafeBlockEntity.class);
            ServerPlayer player = site.player(StorageSite.item("key/iron"));
            assertEquals(0, progress(site, player));
            assertFalse(safe.mayUse(player));

            // The first key gets the number of the lock, and opens it at once. It works on every side.
            assertTrue(site.click(player, Direction.DOWN).consumesAction());
            long number = KeyItem.numberOf(player.getMainHandItem());
            assertTrue(number > 0);
            assertEquals(number, safe.key());
            assertTrue(site.site().level.getBlockState(site.center()).getValue(SafeBlock.OPEN));
            assertTrue(progress(site, player) > 0);

            // While it is open, everybody can look inside and copy the key.
            ServerPlayer friend = site.player(StorageSite.item("key/gold"));
            assertTrue(site.click(friend, Direction.NORTH).consumesAction());
            assertEquals(number, KeyItem.numberOf(friend.getMainHandItem()));
            assertFalse(StorageSite.hasMenu(friend));
            ServerPlayer guest = site.player();
            site.click(guest, Direction.NORTH);
            assertTrue(StorageSite.hasMenu(guest));
            assertTrue(guest.containerMenu.stillValid(guest));

            // Locking it throws out whoever is still looking.
            site.click(friend, Direction.NORTH);
            assertFalse(site.site().level.getBlockState(site.center()).getValue(SafeBlock.OPEN));
            assertFalse(guest.containerMenu.stillValid(guest));
            assertEquals(0, progress(site, player));

            ItemStack wrong = StorageSite.item("key/tin");
            wrong.set(GTStorage.KEY_NUMBER.get(), number + 1);
            for (ItemStack key : List.of(wrong, StorageSite.item("key/tin"))) {
                ServerPlayer thief = site.player(key.copy());
                site.click(thief, Direction.NORTH);
                assertFalse(StorageSite.hasMenu(thief));
                assertFalse(site.site().level.getBlockState(site.center()).getValue(SafeBlock.OPEN));
                assertTrue(ItemStack.matches(key, thief.getMainHandItem()));
            }
            safe = site.reload((SafeBlockEntity) site.site().level.getBlockEntity(site.center()));
            assertEquals(number, safe.key());
        });
    }

    /** Also where a cover hangs, which strangers cannot use while it is locked. */
    @Test
    void aKeyWorksThroughCovers(MinecraftServer server) {
        StorageSite.on(server, site -> {
            SafeBlockEntity safe = site.place(site.center(), LOCKED, SafeBlockEntity.class);
            assertTrue(Covers.install(safe, Direction.WEST, StorageSite.item("cover/crafting")));
            ServerPlayer guest = site.player();
            assertFalse(site.click(guest, Direction.WEST).consumesAction());
            ServerPlayer player = site.player(StorageSite.item("key/iron"));
            assertTrue(site.click(player, Direction.WEST).consumesAction());
            assertTrue(safe.mayUse(player));
            assertTrue(site.click(player, Direction.WEST).consumesAction());
            assertFalse(safe.mayUse(player));
        });
    }

    @Test
    void itFallsOpenWithoutLosingAnything(MinecraftServer server) {
        StorageSite.on(server, site -> {
            SafeBlockEntity safe = site.place(site.center(), "safe/lead", SafeBlockEntity.class);
            for (int slot = 0; slot < 15; slot++) safe.inventory().setStackInSlot(slot, new ItemStack(Items.DIAMOND, 10));
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.site().level.explode(null, 8.5, 201.2, 8.5, 12, Level.ExplosionInteraction.TNT));
            assertTrue(site.site().level.getBlockState(site.center()).isAir());
            assertEquals(150, dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum());
        });
    }

    @Test
    void treasureFillsEverySlot(MinecraftServer server) {
        StorageSite.on(server, site -> {
            SafeBlockEntity safe = site.place(site.center(), SAFE, SafeBlockEntity.class);
            safe.setLoot(new SeededContainerLoot(BuiltInLootTables.STRONGHOLD_CORRIDOR, 0));
            safe.inventory().setStackInSlot(3, new ItemStack(Items.STICK));
            site.click(site.player(), Direction.NORTH);
            SafeBlockEntity opened = safe;
            assertTrue(IntStream.range(0, 15).noneMatch(slot -> opened.inventory().getStackInSlot(slot).isEmpty()));
            assertTrue(safe.inventory().getStackInSlot(3).is(Items.STICK));

            safe = site.place(site.center().above(), SAFE, SafeBlockEntity.class);
            safe.setLoot(new SeededContainerLoot(BuiltInLootTables.STRONGHOLD_CORRIDOR, 0));
            assertTrue(site.site().itemsDroppedBy(() -> site.site().level.removeBlock(site.center().above(), false)).size() >= 15);
        });
    }

    /** They have doors, so a comparator learns nothing. */
    @Test
    void comparatorsSeeNothing(MinecraftServer server) {
        BlockState state = GTStorage.safes().findFirst().orElseThrow().get().defaultBlockState();
        assertFalse(state.hasAnalogOutputSignal());
    }
}
