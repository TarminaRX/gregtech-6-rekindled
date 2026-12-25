package gregtech.machine.storage.shelf;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTMassStorage;
import gregtech.registry.GTPaper;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ShelfTest {
    private static BookshelfBlockEntity shelf(TestSite site, String name) {
        return site.place(site.center(), "bookshelf/" + name, BookshelfBlockEntity.class);
    }

    private static void click(TestSite site, Direction side, Vec3 where, ServerPlayer player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(site.center()).add(where), side, site.center(), false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static IItemHandler slots(TestSite site) {
        return site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), Direction.UP);
    }

    /** Front to the north: the upper right book is the first. */
    @Test
    void everyBookHasItsPlace(MinecraftServer server) {
        for (int book = 0; book < 7; book++) {
            double x = 14 - 2 * book;
            assertEquals(book, BookshelfBlockEntity.slotAt(Direction.NORTH, Direction.NORTH, new ClickedSide(x, 4)));
            assertEquals(7 + book, BookshelfBlockEntity.slotAt(Direction.NORTH, Direction.NORTH, new ClickedSide(x, 12)));
            assertEquals(14 + book, BookshelfBlockEntity.slotAt(Direction.NORTH, Direction.SOUTH, new ClickedSide(x, 4)));
            assertEquals(21 + book, BookshelfBlockEntity.slotAt(Direction.NORTH, Direction.SOUTH, new ClickedSide(x, 12)));
        }
        assertEquals(-1, BookshelfBlockEntity.slotAt(Direction.NORTH, Direction.EAST, new ClickedSide(8, 8)));
        assertEquals(-1, BookshelfBlockEntity.slotAt(Direction.NORTH, Direction.NORTH, new ClickedSide(0.5, 8)));
    }

    @Test
    void playersPutBooksInAndTakeThemOut(MinecraftServer server) {
        TestSite.on(server, site -> {
            BookshelfBlockEntity shelf = shelf(site, "oak");
            Vec3 upperRight = new Vec3(2 / 16.0, 0.75, 2 / 16.0);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.WRITTEN_BOOK, 3));
            click(site, Direction.NORTH, upperRight, player);
            assertEquals(2, player.getMainHandItem().getCount());
            assertTrue(shelf.stacks().getFirst().is(Items.WRITTEN_BOOK));
            // Sneaking makes no difference for something that fits.
            player.setShiftKeyDown(true);
            click(site, Direction.NORTH, new Vec3(4 / 16.0, 0.75, 2 / 16.0), player);
            assertTrue(shelf.stacks().get(1).is(Items.WRITTEN_BOOK));
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
            click(site, Direction.NORTH, new Vec3(6 / 16.0, 0.75, 2 / 16.0), player);
            assertTrue(shelf.stacks().get(2).isEmpty());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(site, Direction.NORTH, upperRight, player);
            assertTrue(shelf.stacks().getFirst().isEmpty());
            assertTrue(player.getMainHandItem().is(Items.WRITTEN_BOOK));
        });
    }

    @Test
    void thingsFitThatDidInTheOriginal(MinecraftServer server) {
        assertEquals(BookLook.BOOK, BookLook.of(new ItemStack(Items.BOOK)));
        assertEquals(BookLook.ENCHANTED, BookLook.of(new ItemStack(Items.ENCHANTED_BOOK)));
        assertEquals(BookLook.RECORD, BookLook.of(new ItemStack(Items.MUSIC_DISC_CAT)));
        assertEquals(BookLook.BOOK, BookLook.of(new ItemStack(Items.OAK_BUTTON)));
        assertEquals(BookLook.ENCHANTED, BookLook.of(new ItemStack(Items.STONE_BUTTON)));
        assertEquals(BookLook.RED_FOLDER, BookLook.of(new ItemStack(GTPaper.PRINTED_PAGES.item().get())));
        assertEquals(BookLook.CIRCUIT, BookLook.of(new ItemStack(GTSelectorTags.all().get(5).get())));
        assertEquals(BookLook.DUCT_TAPE, BookLook.of(GTMassStorage.tapesById().get(12003).toStack()));
        assertEquals(BookLook.NONE, BookLook.of(new ItemStack(Items.DIAMOND)));
    }

    @Test
    void automationLeavesSwitchesAlone(MinecraftServer server) {
        TestSite.on(server, site -> {
            shelf(site, "oak");
            IItemHandler slots = slots(site);
            assertEquals(28, slots.getSlots());
            assertEquals(4, slots.insertItem(0, new ItemStack(Items.BOOK, 5), false).getCount(), "One book in each place");
            assertEquals(1, slots.insertItem(1, new ItemStack(Items.DIAMOND), false).getCount());
            assertTrue(slots.insertItem(1, new ItemStack(Items.LEVER), false).isEmpty());
            assertFalse(slots.extractItem(0, 1, false).isEmpty());
            assertTrue(slots.extractItem(1, 1, false).isEmpty());
        });
    }

    @Test
    void leversAndButtonsGiveASignal(MinecraftServer server) {
        TestSite.on(server, site -> {
            BookshelfBlockEntity shelf = shelf(site, "oak");
            BlockPos beside = site.center().east();
            shelf.set(0, new ItemStack(Items.LEVER));
            shelf.set(1, new ItemStack(Items.STONE_BUTTON));
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            assertEquals(0, site.level.getSignal(site.center(), Direction.WEST));
            shelf.click(player, 0);
            assertEquals(15, site.level.getSignal(site.center(), Direction.WEST));
            assertTrue(site.level.hasNeighborSignal(beside));
            assertEquals(15, site.level.getBlockState(site.center()).getAnalogOutputSignal(site.level, site.center()));
            site.tick(1000, shelf);
            assertEquals(15, site.level.getSignal(site.center(), Direction.WEST));
            shelf.click(player, 0);
            assertEquals(0, site.level.getSignal(site.center(), Direction.WEST));
            shelf.click(player, 1);
            site.tick(119, shelf);
            assertEquals(15, site.level.getSignal(site.center(), Direction.WEST));
            site.tick(1, shelf);
            assertEquals(0, site.level.getSignal(site.center(), Direction.WEST));
            player.setShiftKeyDown(true);
            shelf.click(player, 0);
            assertTrue(player.getMainHandItem().is(Items.LEVER), "Sneaking takes it out");
        });
    }

    @Test
    void booksMakeEnchantingStronger(MinecraftServer server) {
        TestSite.on(server, site -> {
            BookshelfBlockEntity shelf = shelf(site, "oak");
            assertEquals(0, power(site));
            for (int slot = 0; slot < 12; slot++) shelf.set(slot, new ItemStack(Items.BOOK));
            assertEquals(1, power(site));
            for (int slot = 12; slot < 24; slot++) shelf.set(slot, new ItemStack(Items.ENCHANTED_BOOK));
            assertEquals(3, power(site));
            shelf.set(24, new ItemStack(Items.PAPER));
            assertEquals(3, power(site));
            // An enchanting table two blocks away.
            BlockPos table = site.center().offset(-2, 0, 0);
            assertTrue(EnchantingTableBlock.isValidBookShelf(site.level, table, new BlockPos(2, 0, 0)));
            shelf(site, "thaumium");
            assertEquals(1, power(site), "Magical metals work without books");
            shelf(site, "bronze");
            assertEquals(0, power(site));
        });
    }

    private static float power(TestSite site) {
        return site.level.getBlockState(site.center()).getEnchantPowerBonus(site.level, site.center());
    }

    @Test
    void booksSurviveSavingAndBreaking(MinecraftServer server) {
        TestSite.on(server, site -> {
            BookshelfBlockEntity shelf = shelf(site, "bronze");
            shelf.set(3, new ItemStack(Items.BOOK));
            shelf.set(27, new ItemStack(Items.PAPER));
            var saved = shelf.saveWithFullMetadata(site.level.registryAccess());
            BookshelfBlockEntity loaded = (BookshelfBlockEntity) BlockEntity.loadStatic(site.center(), shelf.getBlockState(), saved, site.level.registryAccess());
            assertTrue(loaded.stacks().get(3).is(Items.BOOK));
            assertTrue(loaded.stacks().get(27).is(Items.PAPER));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(3, dropped.size());
            assertEquals(3, dropped.stream().map(ItemEntity::getItem).mapToInt(ItemStack::getCount).sum());
        });
    }

    @Test
    void aMagnifyingGlassReadsTheTitle(MinecraftServer server) {
        TestSite.on(server, site -> {
            shelf(site, "oak").set(0, new ItemStack(Items.BOOK));
            List<String> messages = new ArrayList<>();
            ItemStack glass = GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Glass", "Steel"));
            click(site, Direction.NORTH, new Vec3(2 / 16.0, 0.75, 2 / 16.0), TestPlayers.holding(site.level, glass, messages::add));
            assertEquals(1, messages.size());
            assertTrue(messages.getFirst().contains("Book"), messages.toString());
        });
    }

    @Test
    void cratesKeepTheirBottles(MinecraftServer server) {
        TestSite.on(server, site -> {
            BottleCrateBlockEntity crate = site.place(site.center(), "bottle_crate/oak", BottleCrateBlockEntity.class);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.GLASS_BOTTLE, 40));
            click(site, Direction.UP, new Vec3(0.9, 6 / 16.0, 0.5), player);
            assertTrue(player.getMainHandItem().isEmpty(), "The whole stack goes into one place");
            assertEquals(40, crate.stacks().get(5).getCount());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POTION));
            click(site, Direction.UP, new Vec3(0.1, 6 / 16.0, 0.1), player);
            assertTrue(crate.stacks().getFirst().is(Items.POTION));
            assertEquals(1, slots(site).insertItem(1, new ItemStack(Items.BOOK), false).getCount());

            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(1, dropped.size());
            ItemStack item = dropped.getFirst().getItem();
            assertEquals(40, item.get(DataComponents.CONTAINER).getStackInSlot(5).getCount());
            site.level.setBlockAndUpdate(site.center(), crate.getBlockState());
            BottleCrateBlockEntity again = assertInstanceOf(BottleCrateBlockEntity.class, site.level.getBlockEntity(site.center()));
            again.applyComponentsFromItemStack(item);
            assertEquals(40, again.stacks().get(5).getCount());
            assertTrue(again.stacks().getFirst().is(Items.POTION));
            click(site, Direction.UP, new Vec3(0.9, 6 / 16.0, 0.5), TestPlayers.holding(site.level, new ItemStack(Items.STICK)));
            assertTrue(again.stacks().get(5).isEmpty());
        });
    }
}
