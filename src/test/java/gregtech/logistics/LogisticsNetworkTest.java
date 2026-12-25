package gregtech.logistics;

import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.machine.extender.ExtenderBlock;
import gregtech.machine.extender.ItemFilterBlockEntity;
import gregtech.machine.extender.ItemFilterSettings;
import gregtech.machine.multiblock.process.LogisticsCoreProcess.Processors;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity.Kind;
import gregtech.registry.GTExtenders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static gregtech.logistics.LogisticsSite.count;
import static gregtech.logistics.LogisticsSite.fluid;
import static gregtech.logistics.LogisticsSite.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Whole networks around a real core. */
@ExtendWith(EphemeralTestServerProvider.class)
class LogisticsNetworkTest {
    private static final int FLUID_EXPORT = 1090;
    private static final int FLUID_IMPORT = 1091;
    private static final int FLUID_STORAGE = 1092;
    private static final int ITEM_EXPORT = 1093;
    private static final int ITEM_IMPORT = 1094;
    private static final int ITEM_STORAGE = 1095;
    private static final int EXPORT = 1096;
    private static final int IMPORT = 1097;
    private static final int STORAGE = 1098;
    private static final int DUMP = 1099;

    private static ItemStack[] stacks(Item item, int stacks) {
        return IntStream.range(0, stacks).mapToObj(i -> new ItemStack(item, 64)).toArray(ItemStack[]::new);
    }

    @Test
    void movesFromImportToExportAndPaysForIt(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.line(3);
            Container source = site.chest(site.east(2).above(), stacks(Items.COBBLESTONE, 5));
            Container target = site.chest(site.east(2).below());
            assertEquals(0, site.work(), "Nothing hangs there yet");
            assertEquals(4, usedControl(site), "The third wire has an open end, four blocks from the core");
            site.hang(site.east(2), Direction.UP, IMPORT);
            site.hang(site.east(2), Direction.DOWN, EXPORT);
            assertEquals(5 * 64, site.work());
            assertEquals(0, count(source, Items.COBBLESTONE));
            assertEquals(5 * 64, count(target, Items.COBBLESTONE));
            assertEquals(0, site.work());
        });
    }

    /** Works it out from the display, which rounds it, so only for 27 processors. */
    private static int usedControl(LogisticsSite site) {
        int shown = site.core.display(Kind.CONTROL, 28);
        return shown;
    }

    @Test
    void everyProcessorCounts(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(18202, 18203, LogisticsSite.VERSATILE, LogisticsSite.VERSATILE);
            assertEquals(new Processors(2, 6, 6, 2), site.core.processors());
            site.line(2);
            Container source = site.chest(site.east(2).above(), stacks(Items.COBBLESTONE, 7));
            site.chest(site.east(2).below());
            site.hang(site.east(2), Direction.UP, IMPORT);
            site.hang(site.east(2), Direction.DOWN, EXPORT);
            assertEquals(4 * 64, site.work(), "Two moves of two stacks");
            assertEquals(15, site.core.display(Kind.LOGIC, 15));
            assertEquals(15, site.core.display(Kind.CONVERSION, 15));
            assertEquals(3 * 64, site.work());
            assertTrue(source.isEmpty());
        });
    }

    @Test
    void theRangeEndsWhereControlEnds(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(LogisticsSite.VERSATILE, 18201, 18203, 18204);
            site.line(4);
            Container near = site.chest(site.east(1).above());
            Container source = site.chest(site.east(1).below(), stacks(Items.COBBLESTONE, 1));
            Container far = site.chest(site.east(2).above(), new ItemStack(Items.DIRT));
            site.hang(site.east(1), Direction.DOWN, IMPORT);
            site.hang(site.east(2), Direction.UP, IMPORT);
            site.hang(site.east(1), Direction.UP, EXPORT);
            site.work();
            assertEquals(64, count(near, Items.COBBLESTONE));
            assertEquals(1, count(far, Items.DIRT), "One control processor only reaches the block next to the core");
            assertTrue(source.isEmpty());
            site.processors(LogisticsSite.VERSATILE, 18201, 18202, 18203, 18204);
            site.work();
            assertEquals(1, count(near, Items.DIRT));
        });
    }

    @Test
    void specialPlacesComeFirst(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(LogisticsSite.VERSATILE);
            site.wire(site.east(1), Direction.WEST);
            Container source = site.chest(site.east(1).above(), stacks(Items.COBBLESTONE, 5));
            Container any = site.chest(site.east(1).below());
            Container wanted = site.chest(site.east(1).north());
            Container storage = site.chest(site.east(1).south());
            site.hang(site.east(1), Direction.UP, IMPORT);
            CoverSide export = site.hang(site.east(1), Direction.DOWN, EXPORT);
            CoverSide filtered = site.hang(site.east(1), Direction.NORTH, ITEM_EXPORT, Items.COBBLESTONE);
            site.hang(site.east(1), Direction.SOUTH, STORAGE);
            site.work();
            assertEquals(64, count(wanted, Items.COBBLESTONE));
            set(filtered, 1, 0);
            set(export, 3, 0);
            site.work();
            assertEquals(64, count(any, Items.COBBLESTONE), "A screwdriver can change that");
            Covers.of(site.site.level().getBlockEntity(site.east(1))).remove(Direction.DOWN);
            Covers.of(site.site.level().getBlockEntity(site.east(1))).remove(Direction.NORTH);
            site.work();
            assertEquals(64, count(storage, Items.COBBLESTONE), "Storage gets what nobody else wants");
            assertEquals(2 * 64, count(source, Items.COBBLESTONE));
        });
    }

    @Test
    void storageGivesBackAndTidiesUp(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.wire(site.east(1), Direction.WEST);
            Container storage = site.chest(site.east(1).above(), new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.DIRT, 5), new ItemStack(Items.STICK, 3));
            Container forDirt = site.chest(site.east(1).below());
            Container wantsSticks = site.chest(site.east(1).north());
            Container trash = site.chest(site.east(1).south());
            site.hang(site.east(1), Direction.UP, STORAGE);
            site.hang(site.east(1), Direction.DOWN, ITEM_STORAGE, Items.DIRT);
            site.hang(site.east(1), Direction.NORTH, ITEM_EXPORT, Items.STICK);
            assertEquals(8, site.work());
            assertEquals(5, count(forDirt, Items.DIRT));
            assertEquals(3, count(wantsSticks, Items.STICK));
            assertEquals(10, count(storage, Items.COBBLESTONE));

            storage.setItem(5, new ItemStack(Items.STICK, 64));
            for (int slot = 0; slot < wantsSticks.getContainerSize(); slot++) wantsSticks.setItem(slot, new ItemStack(Items.STICK, 64));
            site.hang(site.east(1), Direction.SOUTH, DUMP);
            assertEquals(10, site.work());
            assertEquals(10, count(trash, Items.COBBLESTONE));
            assertEquals(64, count(storage, Items.STICK), "Somebody asks for sticks, so they stay");
        });
    }

    @Test
    void stackSizesAreKept(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(LogisticsSite.VERSATILE, 18204);
            site.wire(site.east(1), Direction.WEST);
            Container source = site.chest(site.east(1).above(), new ItemStack(Items.COBBLESTONE, 40));
            Container target = site.chest(site.east(1).below());
            CoverSide from = site.hang(site.east(1), Direction.UP, ITEM_IMPORT, Items.COBBLESTONE);
            CoverSide to = site.hang(site.east(1), Direction.DOWN, EXPORT);
            set(from, 0, 16);
            assertEquals(16, site.work(), "One stack, although there are five conversion processors");
            assertEquals(16, site.work());
            assertEquals(0, site.work(), "Eight are not enough");
            assertEquals(8, count(source, Items.COBBLESTONE));

            set(from, 0, 0);
            set(to, 0, 34);
            target.clearContent();
            target.setItem(0, new ItemStack(Items.COBBLESTONE, 32));
            source.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
            assertEquals(2, site.work());
            assertEquals(34, target.getItem(0).getCount());
            assertEquals(6, site.work(), "The next slot");
            assertEquals(6, target.getItem(1).getCount());
        });
    }

    @Test
    void movesFluids(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(LogisticsSite.VERSATILE, LogisticsSite.VERSATILE);
            site.wire(site.east(1), Direction.WEST);
            IFluidHandler source = tank(site, site.east(1).above(), "drum/tungsten");
            IFluidHandler target = tank(site, site.east(1).below(), "drum/tungsten");
            IFluidHandler forWater = tank(site, site.east(1).north(), "drum/tungsten");
            source.fill(fluid("lava", 100_001), FluidAction.EXECUTE);
            site.hang(site.east(1), Direction.UP, IMPORT);
            site.hang(site.east(1), Direction.DOWN, FLUID_EXPORT, fluid("lava", 1));
            site.hang(site.east(1), Direction.NORTH, FLUID_STORAGE, fluid("water", 1));
            assertEquals(64_000 / 250, site.work(), "Two moves of 32000");
            assertEquals(64_000, target.getFluidInTank(0).getAmount());
            assertEquals(128 + 17, site.work(), "The rest, rounded up");
            assertEquals(100_001, target.getFluidInTank(0).getAmount());
            source.fill(fluid("water", 1_000), FluidAction.EXECUTE);
            assertEquals(4, site.work());
            assertEquals(1_000, forWater.getFluidInTank(0).getAmount());
        });
    }

    private static IFluidHandler tank(LogisticsSite site, BlockPos pos, String block) {
        site.place(pos, block);
        return site.site.fluids(pos, Direction.UP);
    }

    @Test
    void theDrumIsStorageOfTheNetwork(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            var empty = (LogisticsDrumBlockEntity) site.place(site.east(1), "logistics_tank");
            var water = (LogisticsDrumBlockEntity) site.place(site.east(2), "logistics_tank");
            assertEquals(LogisticsStorage.Priority.GENERIC, water.fluidPriority());
            water.tank().fill(fluid("water", 1), FluidAction.EXECUTE);
            water.tank().drain(1, FluidAction.EXECUTE);
            assertEquals(LogisticsStorage.Priority.SEMI_FILTERED, water.fluidPriority());
            site.wire(site.east(3), Direction.WEST);
            IFluidHandler source = tank(site, site.east(3).above(), "drum/tungsten");
            source.fill(fluid("water", 5_000), FluidAction.EXECUTE);
            site.hang(site.east(3), Direction.UP, FLUID_IMPORT, fluid("water", 1));
            assertEquals(20, site.work());
            assertEquals(5_000, water.contents().amount(), "It remembers what it was for");
            source.fill(fluid("lava", 5_000), FluidAction.EXECUTE);
            assertEquals(0, site.work());
            site.hang(site.east(3), Direction.SOUTH, IMPORT);
            assertEquals(0, empty.contents().amount());
        });
    }

    /** Stands in for a logistics mass storage. */
    private static final class Storage extends ChestBlockEntity implements LogisticsStorage, SemiFiltered {
        private final Item content;

        Storage(BlockPos pos, BlockState state, Item content) {
            super(pos, state);
            this.content = content;
        }

        @Override
        public boolean connectsToLogistics(Direction side) {
            return true;
        }

        @Override
        public Priority itemPriority() {
            return Priority.SEMI_FILTERED;
        }

        @Override
        public ItemStack itemFilter() {
            return ItemStack.EMPTY;
        }

        @Override
        public Fluid fluidFilter() {
            return Fluids.EMPTY;
        }

        @Override
        public Predicate<ItemStack> logisticsFilter(Direction side) {
            return stack -> stack.is(content);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.is(content);
        }
    }

    @Test
    void otherStorageOfTheNetworkNeedsNoCover(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.site.level().setBlockAndUpdate(site.east(1), Blocks.CHEST.defaultBlockState());
            Storage storage = new Storage(site.east(1), site.site.level().getBlockState(site.east(1)), Items.COBBLESTONE);
            site.site.level().setBlockEntity(storage);
            site.wire(site.east(2), Direction.WEST);
            Container generic = site.chest(site.east(2).above(), new ItemStack(Items.COBBLESTONE, 7), new ItemStack(Items.DIRT, 5));
            Container trash = site.chest(site.east(2).below());
            site.hang(site.east(2), Direction.UP, STORAGE);
            site.hang(site.east(2), Direction.DOWN, DUMP);
            assertEquals(12, site.work());
            assertEquals(7, count(storage, Items.COBBLESTONE));
            assertEquals(5, count(trash, Items.DIRT));
            assertTrue(generic.isEmpty());
        });
    }

    @Test
    void universalExtendersCarryTheNetwork(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.wire(site.east(1), Direction.WEST, Direction.EAST);
            site.place(site.east(2), "bridge/universal");
            site.wire(site.east(3), Direction.WEST);
            Container source = site.chest(site.east(3).above(), stacks(Items.DIRT, 1));
            site.place(site.east(3).below(), "bridge/universal");
            Container target = site.chest(site.east(3).below(2));
            site.hang(site.east(3), Direction.UP, IMPORT);
            site.hang(site.east(3), Direction.DOWN, EXPORT);
            assertEquals(64, site.work());
            assertTrue(source.isEmpty());
            assertEquals(64, count(target, Items.DIRT));
            site.place(site.east(2), "bridge/inventory_and_tank");
            source.setItem(0, new ItemStack(Items.DIRT));
            assertEquals(0, site.work(), "Others do not");
        });
    }

    @Test
    void aFilterMakesABusSemiFiltered(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(LogisticsSite.VERSATILE);
            site.wire(site.east(1), Direction.WEST);
            site.chest(site.east(1).above(), new ItemStack(Items.DIRT, 20));
            Container any = site.chest(site.east(1).north());
            site.site.level().setBlockAndUpdate(site.east(1).below(), site.place(site.east(1).below(), "filter/items").getBlockState()
                    .setValue(ExtenderBlock.FACING, Direction.DOWN).setValue(ExtenderBlock.SECOND_FACING, Direction.UP));
            var filter = (ItemFilterBlockEntity) site.site.level().getBlockEntity(site.east(1).below());
            Container behind = site.chest(site.east(1).below(2));
            site.hang(site.east(1), Direction.UP, IMPORT);
            site.hang(site.east(1), Direction.NORTH, EXPORT);
            site.hang(site.east(1), Direction.DOWN, EXPORT);
            site.work();
            assertEquals(20, count(any, Items.DIRT), "It is not set to anything");
            filter.applyComponentsFromItemStack(withSample(Items.DIRT));
            ((Container) site.site.level().getBlockEntity(site.east(1).above())).setItem(0, new ItemStack(Items.DIRT, 9));
            site.work();
            assertEquals(9, count(behind, Items.DIRT));
        });
    }

    private static ItemStack withSample(Item item) {
        ItemStack stack = new ItemStack(GTExtenders.all().get(30256));
        stack.set(GTExtenders.ITEM_FILTER_SETTINGS, new ItemFilterSettings(
                ItemContainerContents.fromItems(List.of(new ItemStack(item))), false));
        return stack;
    }

    @Test
    void displaysShowTheLastSecond(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            site.processors(LogisticsSite.VERSATILE);
            site.wire(site.east(1), Direction.WEST);
            site.chest(site.east(1).above(), stacks(Items.DIRT, 1));
            site.chest(site.east(1).below());
            site.hang(site.east(1), Direction.UP, IMPORT);
            site.hang(site.east(1), Direction.DOWN, EXPORT);
            CoverSide display = site.hang(site.east(1), Direction.NORTH, 1086);
            // On the core itself as well.
            CoverSide onCore = site.hang(site.site.center().south(2), Direction.SOUTH, 1089);
            BlockPos lamp = site.east(1).north();
            site.site.level().setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            site.work();
            assertEquals(0, display.value());
            site.work();
            assertEquals(15, display.value());
            assertEquals(10, display.design());
            assertEquals(15, onCore.value());
            assertEquals(15, site.site.level().getSignal(site.east(1), Direction.SOUTH));
            assertEquals(15, site.site.level().getDirectSignal(site.east(1), Direction.SOUTH));
            assertTrue(site.site.state(lamp).getValue(RedstoneLampBlock.LIT));
            site.work();
            assertEquals(0, display.value());
        });
    }

    /** Whatever happens, there are as many items afterwards as before. */
    @Test
    void nothingIsLostOrDoubled(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            Random random = new Random(5);
            Item[] items = {Items.COBBLESTONE, Items.ENDER_PEARL, Items.IRON_SWORD, Items.STICK};
            int[] covers = {ITEM_EXPORT, ITEM_IMPORT, ITEM_STORAGE, EXPORT, IMPORT, STORAGE, DUMP};
            for (int round = 0; round < 40; round++) {
                List<Container> chests = new ArrayList<>();
                site.line(5);
                for (int i = 1; i <= 5; i += 2) {
                    for (Direction side : new Direction[] {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH}) {
                        Container chest = site.chest(site.east(i).relative(side));
                        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                            Item item = items[random.nextInt(items.length)];
                            if (random.nextInt(3) > 0) chest.setItem(slot, new ItemStack(item, 1 + random.nextInt(item.getDefaultMaxStackSize())));
                        }
                        chests.add(chest);
                        int cover = covers[random.nextInt(covers.length)];
                        CoverSide hung = cover <= ITEM_STORAGE ? site.hang(site.east(i), side, cover, items[random.nextInt(items.length)]) : site.hang(site.east(i), side, cover);
                        set(hung, random.nextInt(4), random.nextInt(3) == 0 ? 1 + random.nextInt(64) : 0);
                    }
                }
                int[] before = totals(chests, items);
                for (int second = 0; second < 5; second++) site.work();
                assertEquals(List.of(Arrays.stream(before).boxed().toArray()), List.of(Arrays.stream(totals(chests, items)).boxed().toArray()));
                assertFalse(chests.stream().anyMatch(chest -> IntStream.range(0, chest.getContainerSize())
                        .anyMatch(slot -> chest.getItem(slot).getCount() > chest.getItem(slot).getMaxStackSize())));
                assertEquals(List.of(), site.dropped());
                for (int i = 1; i <= 5; i++) site.site.level().removeBlock(site.east(i), false);
            }
        });
    }

    private static int[] totals(List<Container> chests, Item[] items) {
        int[] totals = new int[items.length];
        for (Container chest : chests) for (int i = 0; i < items.length; i++) totals[i] += chest.countItem(items[i]);
        return totals;
    }
}
