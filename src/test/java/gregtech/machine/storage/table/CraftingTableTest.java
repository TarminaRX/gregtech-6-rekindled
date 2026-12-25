package gregtech.machine.storage.table;

import gregtech.energy.EnergyType;
import gregtech.fluid.FluidContainers;
import gregtech.machine.electric.BatteryItem;
import gregtech.machine.storage.DrawerBlockEntity;
import gregtech.machine.storage.SlotsMenu;
import gregtech.machine.storage.StorageSite;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import gregtech.registry.GTElectric;
import gregtech.registry.GTPaper;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CraftingTableTest {
    private static final String TABLE = "advanced_crafting_table/bronze";
    private static final int LEFT = 0;
    private static final int RIGHT = 1;

    private record Table(StorageSite site, CraftingTableBlockEntity entity, ServerPlayer player, CraftingTableMenu menu) {
        void set(int slot, ItemStack stack) {
            entity.inventory().setStackInSlot(slot, stack);
        }

        ItemStack get(int slot) {
            return entity.inventory().getStackInSlot(slot);
        }

        void grid(ItemStack... stacks) {
            for (int place = 0; place < stacks.length; place++) set(TableSlots.FIRST_OF_GRID + place, stacks[place]);
        }

        void click(int slot, int button, ClickType type) {
            menu.clicked(slot, button, type, player);
            menu.broadcastChanges();
        }

        int count(Item item) {
            return IntStream.range(0, TableSlots.COUNT).mapToObj(this::get).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
        }
    }

    private static Table open(StorageSite site) {
        CraftingTableBlockEntity entity = site.place(site.center(), TABLE, CraftingTableBlockEntity.class);
        ServerPlayer player = site.player();
        site.click(player, Direction.UP);
        return new Table(site, entity, player, assertInstanceOf(CraftingTableMenu.class, player.containerMenu));
    }

    private static ItemStack of(Item item, int count) {
        return new ItemStack(item, count);
    }

    @Test
    void craftsInFourWays(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            table.grid(of(Items.OAK_LOG, 60));
            table.set(3, of(Items.OAK_LOG, 64));
            table.menu.broadcastChanges();
            assertTrue(table.menu.getSlot(CraftingTableMenu.RESULT).getItem().is(Items.OAK_PLANKS));

            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(2, table.menu.getCarried().getCount(), "Two planks without a saw");
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(4, table.menu.getCarried().getCount());
            table.click(CraftingTableMenu.RESULT, RIGHT, ClickType.PICKUP);
            assertEquals(64, table.menu.getCarried().getCount());
            assertEquals(92, table.count(Items.OAK_LOG));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(92, table.count(Items.OAK_LOG));

            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.QUICK_MOVE);
            assertEquals(60, table.count(Items.OAK_LOG));
            assertEquals(64, table.player.getInventory().countItem(Items.OAK_PLANKS));
            table.click(CraftingTableMenu.RESULT, RIGHT, ClickType.QUICK_MOVE);
            assertEquals(0, table.count(Items.OAK_LOG));
            assertEquals(64 + 60 * 2, table.player.getInventory().countItem(Items.OAK_PLANKS));
            assertTrue(table.menu.getSlot(CraftingTableMenu.RESULT).getItem().isEmpty());
        });
    }

    /** Something else in the hand, or a hotbar key, does nothing. */
    @Test
    void neverMakesMoreThanFits(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            table.grid(of(Items.OAK_LOG, 5));
            table.menu.setCarried(of(Items.STONE, 1));
            for (int button : new int[] {LEFT, RIGHT}) table.click(CraftingTableMenu.RESULT, button, ClickType.PICKUP);
            table.click(CraftingTableMenu.RESULT, 3, ClickType.SWAP);
            table.click(CraftingTableMenu.RESULT, 0, ClickType.THROW);
            table.menu.setCarried(of(Items.OAK_PLANKS, 63));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(63, table.menu.getCarried().getCount());
            assertEquals(5, table.count(Items.OAK_LOG));
        });
    }

    @Test
    void suppliesOnTheTableGoBeforeTheGrid(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            table.grid(of(Items.OAK_LOG, 1));
            table.set(3, of(Items.OAK_LOG, 2));
            table.set(70, of(Items.OAK_LOG, 2));
            for (int i = 0; i < 4; i++) table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(8, table.menu.getCarried().getCount());
            assertEquals(1, table.count(Items.OAK_LOG));
            assertEquals(1, table.get(TableSlots.FIRST_OF_GRID).getCount());
        });
    }

    @Test
    void toolsWearInTheirPlace(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            ItemStack cutter = StorageSite.tool(GTTools.WIRE_CUTTER.get());
            ItemStack file = StorageSite.tool(GTTools.FILE.get());
            table.grid(file.copy(), StorageSite.item("plate/bronze").copyWithCount(3), cutter.copy());
            table.set(TableSlots.FIRST_TOOL, file.copy());
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(3, table.menu.getCarried().getCount());
            assertTrue(table.menu.getCarried().is(StorageSite.item("key/bronze").getItem()));
            // The one among the tools is used first.
            assertEquals(0, ToolWear.current(table.get(TableSlots.FIRST_OF_GRID)));
            assertTrue(ToolWear.current(table.get(TableSlots.FIRST_TOOL)) > 0);
            assertTrue(ToolWear.current(table.get(TableSlots.FIRST_OF_GRID + 2)) > 0);
            assertEquals(2, table.get(TableSlots.FIRST_OF_GRID + 1).getCount());
            // And the recipe still works with a worn one.
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(6, table.menu.getCarried().getCount());
        });
    }

    /** Walls of clay need water. Food replaces the cake of vanilla, which needed milk. */
    private static void clayWalls(Table table, ItemStack water, int count) {
        ItemStack dust = StorageSite.item("dust/clay").copyWithCount(count);
        ItemStack brick = of(Items.BRICK, count);
        table.grid(dust.copy(), brick.copy(), dust.copy(), brick.copy(), water, brick.copy(), dust.copy(), brick.copy(), dust.copy());
    }

    @Test
    void emptyBucketsStay(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            clayWalls(table, of(Items.WATER_BUCKET, 1), 5);
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(1, table.menu.getCarried().getCount());
            assertEquals(1, table.count(Items.BUCKET));
            assertEquals(16, table.count(Items.BRICK));
            // An empty bucket makes nothing.
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(1, table.menu.getCarried().getCount());
            assertEquals(16, table.count(Items.BRICK));
        });
    }

    /** A book that is copied is not used up, although a book knows nothing about that. */
    @Test
    void recipesMayKeepAnIngredient(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            ItemStack book = of(Items.WRITTEN_BOOK, 1);
            book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                    Filterable.passThrough("Title"), "Author", 0, List.of(), true));
            table.grid(ItemStack.EMPTY, book, of(Items.WRITABLE_BOOK, 1));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertTrue(table.menu.getCarried().is(Items.WRITTEN_BOOK));
            assertEquals(1, table.count(Items.WRITTEN_BOOK));
            assertEquals(0, table.count(Items.WRITABLE_BOOK));
        });
    }

    @Test
    void takesFromDrawersNextToIt(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            DrawerBlockEntity drawers = site.place(site.center().east(), "drawer/bronze", DrawerBlockEntity.class);
            drawers.inventory().setStackInSlot(100, of(Items.IRON_INGOT, 4));
            table.grid(of(Items.IRON_INGOT, 1), ItemStack.EMPTY, of(Items.IRON_INGOT, 1), ItemStack.EMPTY, of(Items.IRON_INGOT, 1));
            assertEquals(0, table.menu.getCarried().getCount());
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertTrue(table.menu.getCarried().is(Items.BUCKET));
            assertEquals(1, drawers.inventory().getStackInSlot(100).getCount());
            assertEquals(3, table.count(Items.IRON_INGOT));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(2, table.menu.getCarried().getCount());
            // One came from there and two from the grid.
            assertTrue(drawers.inventory().getStackInSlot(100).isEmpty());
            assertEquals(1, table.count(Items.IRON_INGOT));
        });
    }

    @Test
    void takesFromMassStorageNextToIt(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            MassStorageBlockEntity storage = site.place(site.center().east(), "mass_storage/bronze", MassStorageBlockEntity.class);
            storage.insert(of(Items.IRON_INGOT, 4), false);
            table.grid(of(Items.IRON_INGOT, 1), ItemStack.EMPTY, of(Items.IRON_INGOT, 1), ItemStack.EMPTY, of(Items.IRON_INGOT, 1));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertTrue(table.menu.getCarried().is(Items.BUCKET));
            assertEquals(1, storage.amount());
            assertEquals(3, table.count(Items.IRON_INGOT));
        });
    }

    @Test
    void barrelsRefillBuckets(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            site.place(site.center().west(), "drum/bronze", BlockEntity.class);
            IFluidHandler drum = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, site.center().west(), Direction.UP);
            FluidStack water = FluidContainers.contentsOf(of(Items.WATER_BUCKET, 1));
            drum.fill(water.copyWithAmount(1000), FluidAction.EXECUTE);
            clayWalls(table, of(Items.WATER_BUCKET, 1), 1);
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(1, table.menu.getCarried().getCount());
            assertEquals(1, table.count(Items.WATER_BUCKET));
            assertTrue(drum.getFluidInTank(0).isEmpty());
        });
    }

    @Test
    void drawsAndFollowsBlueprints(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            table.grid(of(Items.STICK, 1), ItemStack.EMPTY, ItemStack.EMPTY, of(Items.COBBLESTONE, 1));
            assertTrue(table.menu.getSlot(CraftingTableMenu.PLAN).mayPlace(new ItemStack(GTPaper.EMPTY_BLUEPRINT)));
            assertFalse(table.menu.getSlot(CraftingTableMenu.PLAN).mayPlace(GTSelectorTags.all().get(1).toStack()));
            assertFalse(table.menu.getSlot(CraftingTableMenu.PLAN).mayPlace(of(Items.PAPER, 1)));
            table.set(TableSlots.PLAN, new ItemStack(GTPaper.EMPTY_BLUEPRINT));
            table.click(CraftingTableMenu.PLAN, LEFT, ClickType.QUICK_MOVE);
            assertTrue(table.get(TableSlots.PLAN).is(GTPaper.BLUEPRINT.asItem()));

            // An empty grid shows what belongs there, and makes it as long as there is enough.
            table.grid(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
            table.menu.broadcastChanges();
            assertTrue(table.menu.ghost(0).is(Items.STICK));
            assertTrue(table.menu.ghost(3).is(Items.COBBLESTONE));
            assertTrue(table.menu.ghost(1).isEmpty());
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertTrue(table.menu.getCarried().isEmpty());
            table.set(5, of(Items.COBBLESTONE, 2));
            table.set(40, of(Items.STICK, 1));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertTrue(table.menu.getCarried().is(Items.LEVER));
            assertEquals(1, table.count(Items.COBBLESTONE));
            assertEquals(0, table.count(Items.STICK));
            table.click(CraftingTableMenu.RESULT, LEFT, ClickType.PICKUP);
            assertEquals(1, table.menu.getCarried().getCount());

            // Nothing that is only shown ever drops.
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.site().level.removeBlock(site.center(), false));
            assertEquals(2, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
        });
    }

    @Test
    void selectorTagsArrangeTheGrid(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            table.set(TableSlots.PLAN, GTSelectorTags.all().get(9).toStack());
            table.grid(of(Items.IRON_NUGGET, 20), of(Items.STONE, 4));
            table.menu.broadcastChanges();
            assertEquals(20, table.get(TableSlots.FIRST_OF_GRID + 3).getCount());
            assertEquals(4, table.count(Items.STONE));
            assertTrue(table.get(TableSlots.FIRST_OF_GRID + 1).isEmpty());
            assertTrue(table.menu.getSlot(CraftingTableMenu.RESULT).getItem().is(Items.IRON_INGOT));
            table.click(CraftingTableMenu.RESULT, RIGHT, ClickType.PICKUP);
            assertEquals(2, table.menu.getCarried().getCount());
            assertEquals(2, table.count(Items.IRON_NUGGET));

            table.menu.setCarried(ItemStack.EMPTY);
            int[] expected = {2, 3, 4, 5, 6, 7, 8, 9};
            for (int number : expected) {
                table.set(TableSlots.PLAN, GTSelectorTags.all().get(number).toStack());
                table.menu.broadcastChanges();
                long filled = IntStream.range(0, 9).filter(place -> !table.entity.inGrid(place).isEmpty()).count();
                assertEquals(number, filled);
            }
        });
    }

    @Test
    void theGridCanBeEmptiedIntoTheTableOrIntoPipes(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            table.set(7, of(Items.STONE, 60));
            table.grid(of(Items.STONE, 10), of(Items.DIRT, 5));
            table.click(CraftingTableMenu.TIDY_UP, LEFT, ClickType.PICKUP);
            assertEquals(64, table.get(7).getCount());
            assertEquals(6, table.get(0).getCount());
            assertEquals(5, table.count(Items.DIRT));
            assertTrue(table.get(TableSlots.FIRST_OF_GRID).isEmpty());

            IItemHandler pipe = site.items(site.center(), Direction.DOWN);
            table.grid(of(Items.STONE, 10));
            table.set(TableSlots.OUTBOX, of(Items.DIAMOND, 1));
            table.set(TableSlots.PARKED, of(Items.DIAMOND, 1));
            assertTrue(pipe.extractItem(TableSlots.FIRST_OF_GRID, 64, true).isEmpty());
            assertTrue(pipe.extractItem(TableSlots.PARKED, 64, true).isEmpty());
            assertTrue(pipe.extractItem(7, 64, true).isEmpty());
            assertEquals(1, pipe.extractItem(TableSlots.OUTBOX, 64, true).getCount());
            table.click(CraftingTableMenu.FLUSH, LEFT, ClickType.PICKUP);
            assertEquals(10, pipe.extractItem(TableSlots.FIRST_OF_GRID, 64, false).getCount());
            site.site().tick(1, table.entity);
            table.grid(of(Items.STONE, 10));
            assertTrue(pipe.extractItem(TableSlots.FIRST_OF_GRID, 64, true).isEmpty());
        });
    }

    @Test
    void toolsChangeWhatPipesMayDo(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            IItemHandler pipe = site.items(site.center(), Direction.DOWN);
            ItemStack stone = of(Items.STONE, 1);
            assertTrue(pipe.insertItem(0, stone, true).isEmpty());
            assertTrue(pipe.insertItem(35, stone, true).isEmpty());
            assertFalse(pipe.insertItem(TableSlots.FIRST_TOOL, stone, true).isEmpty());
            assertFalse(pipe.insertItem(TableSlots.FIRST_OF_GRID, stone, true).isEmpty());
            assertFalse(pipe.insertItem(TableSlots.OUTBOX, stone, true).isEmpty());

            ServerPlayer driver = site.player(StorageSite.tool(GTTools.SCREWDRIVER.get()));
            site.click(driver, Direction.UP);
            table.set(3, of(Items.STONE, 64));
            assertFalse(pipe.insertItem(0, stone, true).isEmpty());
            assertFalse(pipe.insertItem(3, stone, true).isEmpty());
            assertTrue(pipe.insertItem(0, of(Items.DIRT, 1), true).isEmpty());
            assertTrue(pipe.insertItem(35, stone, true).isEmpty());

            ServerPlayer monkey = site.player(StorageSite.tool(GTTools.MONKEY_WRENCH.get()));
            site.click(monkey, Direction.EAST);
            assertFalse(pipe.insertItem(35, stone, true).isEmpty());
            assertEquals(List.of("message.gregtech.table.filter.top.on", "message.gregtech.table.access.drawer.off"), site.messages());

            CraftingTableBlockEntity loaded = site.reload(table.entity);
            assertFalse(loaded.automationAccess(null).insertItem(35, stone, true).isEmpty());
            assertFalse(loaded.automationAccess(null).insertItem(0, stone, true).isEmpty());
        });
    }

    @Test
    void theDrawerOpensInFrontAndBehind(MinecraftServer server) {
        StorageSite.on(server, site -> {
            CraftingTableBlockEntity table = site.place(site.center(), TABLE, CraftingTableBlockEntity.class);
            table.inventory().setStackInSlot(35, of(Items.APPLE, 9));
            for (Direction side : List.of(Direction.NORTH, Direction.SOUTH)) {
                ServerPlayer player = site.player();
                site.click(player, side);
                assertInstanceOf(SlotsMenu.class, player.containerMenu);
                assertEquals(9, player.containerMenu.getSlot(0).getItem().getCount());
            }
            ServerPlayer player = site.player();
            site.click(player, Direction.EAST);
            assertFalse(StorageSite.hasMenu(player));
        });
    }

    @Test
    void pipesFillBucketsAmongTheTools(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            IFluidHandler filling = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.DOWN);
            FluidStack water = new FluidStack(Fluids.WATER, 5000);
            assertEquals(0, filling.fill(water, FluidAction.EXECUTE));
            table.set(18, of(Items.BUCKET, 2));
            assertEquals(1000, filling.fill(water, FluidAction.SIMULATE));
            assertEquals(2, table.count(Items.BUCKET));
            assertEquals(1000, filling.fill(water, FluidAction.EXECUTE));
            assertEquals(1000, filling.fill(water, FluidAction.EXECUTE));
            assertEquals(0, filling.fill(water, FluidAction.EXECUTE));
            assertEquals(2, table.count(Items.WATER_BUCKET));
        });
    }

    @Test
    void shiftClicksOnlyMoveThingsOnce(MinecraftServer server) {
        StorageSite.on(server, site -> {
            Table table = open(site);
            int firstOfPlayer = CraftingTableMenu.TIDY_UP + 1;
            table.player.getInventory().setItem(9, of(Items.STONE, 64));
            table.click(firstOfPlayer, LEFT, ClickType.QUICK_MOVE);
            assertEquals(64, table.get(0).getCount());
            assertEquals(0, table.player.getInventory().countItem(Items.STONE));
            table.click(1, LEFT, ClickType.QUICK_MOVE);
            assertEquals(64, table.player.getInventory().countItem(Items.STONE));
            assertEquals(0, table.count(Items.STONE));
        });
    }

    @Test
    void chargesTheTools(MinecraftServer server) {
        StorageSite.on(server, site -> {
            var table = site.place(site.center(), "charging_crafting_table/bronze", CraftingTableBlockEntity.Charging.class);
            BatteryItem battery = GTElectric.batteries().map(item -> item.get())
                    .filter(item -> item.holds(EnergyType.ELECTRICITY) && item.fits(new ItemStack(item), EnergyType.ELECTRICITY, 32)).findFirst().orElseThrow();
            for (int slot : new int[] {16, 20, 5}) table.inventory().setStackInSlot(slot, new ItemStack(battery));
            assertEquals(1, table.insert(EnergyType.ELECTRICITY, 32, 1, false));
            assertEquals(2, table.insert(EnergyType.ELECTRICITY, 32, 9, false));
            assertEquals(64, battery.stored(table.inventory().getStackInSlot(16)));
            assertEquals(32, battery.stored(table.inventory().getStackInSlot(20)));
            assertEquals(0, battery.stored(table.inventory().getStackInSlot(5)));
        });
    }
}
