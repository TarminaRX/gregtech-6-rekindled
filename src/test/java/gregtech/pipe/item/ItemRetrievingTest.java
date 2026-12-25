package gregtech.pipe.item;

import gregtech.GregTech;
import gregtech.cover.CoverTicker;
import gregtech.cover.Covers;
import gregtech.machine.TestSite;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTCovers;
import gregtech.registry.GTTechnology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The item retriever cover on real pipes, between real chests. */
@ExtendWith(EphemeralTestServerProvider.class)
class ItemRetrievingTest {
    /** A row of pipes to the east. The first has the retriever on its west side, the others have something above them. */
    private static final class Row {
        private final TestSite site;
        private long time = 1200;

        private Row(TestSite site, String... pipes) {
            this.site = site;
            for (int i = 0; i < pipes.length; i++) {
                BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id("item_pipe/" + pipes[i])).defaultBlockState();
                state = ConnectorBlock.withConnection(state, Direction.WEST, true);
                if (i < pipes.length - 1) state = ConnectorBlock.withConnection(state, Direction.EAST, true);
                if (i > 0) state = ConnectorBlock.withConnection(state, Direction.UP, true);
                site.level.setBlock(at(i), state, Block.UPDATE_CLIENTS);
            }
            assertTrue(Covers.install(pipe(0), Direction.WEST, new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("cover/item_retriever")))));
        }

        BlockPos at(int number) {
            return site.center().west(3).east(number);
        }

        ItemPipeBlockEntity pipe(int number) {
            return (ItemPipeBlockEntity) site.level.getBlockEntity(at(number));
        }

        ChestBlockEntity chest(BlockPos pos, ItemStack... stacks) {
            site.level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
            ChestBlockEntity chest = (ChestBlockEntity) site.level.getBlockEntity(pos);
            for (int slot = 0; slot < stacks.length; slot++) chest.setItem(slot, stacks[slot]);
            return chest;
        }

        ChestBlockEntity source(int number, ItemStack... stacks) {
            return chest(at(number).above(), stacks);
        }

        ChestBlockEntity target() {
            return chest(at(0).west());
        }

        void filter(Item item) {
            Covers.at(pipe(0), Direction.WEST).stack().set(GTCovers.FILTERED_ITEM, item);
        }

        /** In the order of the game: first the covers, then the pipes. */
        void seconds(int count) {
            for (long end = time + 20L * count; time < end; time++) {
                CoverTicker.tick(site.level, time);
                ItemPipeTicker.tick(site.level, time);
            }
        }

        long used(int number) {
            ItemPipeBlockEntity pipe = pipe(number);
            return pipe.saveWithoutMetadata(site.level.registryAccess()).getLong("used");
        }
    }

    private static void on(MinecraftServer server, Consumer<TestSite> test) {
        TestSite.on(server, test);
    }

    @Test
    void fetchesAStackASecondFromTheNearestChest(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/huge", "brass/huge", "brass/huge", "brass/huge");
            ChestBlockEntity target = row.target();
            ChestBlockEntity near = row.source(1, new ItemStack(Items.APPLE, 10));
            ChestBlockEntity far = row.source(3, new ItemStack(Items.APPLE, 20), new ItemStack(Items.APPLE, 30));
            row.seconds(1);
            assertEquals(List.of(10, 0, 50), List.of(target.countItem(Items.APPLE), near.countItem(Items.APPLE), far.countItem(Items.APPLE)));
            assertEquals(List.of(1L, 1L, 0L, 0L), List.of(row.used(0), row.used(1), row.used(2), row.used(3)), "Up to the pipe at the chest");
            row.seconds(1);
            assertEquals(30, target.countItem(Items.APPLE));
            assertEquals(List.of(1L, 1L, 1L, 1L), List.of(row.used(0), row.used(1), row.used(2), row.used(3)));
            row.seconds(1);
            assertEquals(60, target.countItem(Items.APPLE));
            assertTrue(row.pipe(0).isEmpty(), "Nothing lies in the pipes");
        });
    }

    @Test
    void movingAStackOntoItselfDoesNotCount(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/huge", "brass/huge", "brass/huge");
            ChestBlockEntity target = row.target();
            target.setItem(0, new ItemStack(Items.APPLE, 5));
            // A second way to the target: a pipe above it that belongs to the same network.
            BlockState pipe = BuiltInRegistries.BLOCK.get(GregTech.id("item_pipe/brass/huge")).defaultBlockState();
            site.level.setBlock(row.at(0), ConnectorBlock.withConnection(site.level.getBlockState(row.at(0)), Direction.UP, true), Block.UPDATE_CLIENTS);
            site.level.setBlock(row.at(0).above(), ConnectorBlock.withConnection(ConnectorBlock.withConnection(pipe, Direction.DOWN, true), Direction.WEST, true), Block.UPDATE_CLIENTS);
            site.level.setBlock(row.at(0).above().west(), ConnectorBlock.withConnection(ConnectorBlock.withConnection(pipe, Direction.EAST, true), Direction.DOWN, true), Block.UPDATE_CLIENTS);
            ChestBlockEntity far = row.source(2, new ItemStack(Items.APPLE, 7));
            row.seconds(1);
            assertEquals(List.of(12, 0), List.of(target.countItem(Items.APPLE), far.countItem(Items.APPLE)));
        });
    }

    /** The one that is nearer in blocks is behind a ring of steel. */
    @Test
    void restrictivePipesAreFartherAway(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/medium", "brass/medium", "brass/medium");
            ChestBlockEntity target = row.target();
            BlockPos side = row.at(0).south();
            site.level.setBlock(row.at(0), ConnectorBlock.withConnection(site.level.getBlockState(row.at(0)), Direction.SOUTH, true), Block.UPDATE_CLIENTS);
            BlockState restrictive = BuiltInRegistries.BLOCK.get(GregTech.id("item_pipe/brass/restrictive_medium")).defaultBlockState();
            restrictive = ConnectorBlock.withConnection(ConnectorBlock.withConnection(restrictive, Direction.NORTH, true), Direction.UP, true);
            site.level.setBlock(side, restrictive, Block.UPDATE_CLIENTS);
            row.chest(side.above(), new ItemStack(Items.CARROT));
            row.source(2, new ItemStack(Items.APPLE));
            row.seconds(1);
            assertEquals(List.of(1, 0), List.of(target.countItem(Items.APPLE), target.countItem(Items.CARROT)));
            row.seconds(1);
            assertEquals(1, target.countItem(Items.CARROT));
        });
    }

    @Test
    void fullPipesLeadNowhere(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/medium", "brass/medium", "brass/medium");
            ChestBlockEntity target = row.target();
            row.source(2, new ItemStack(Items.APPLE, 5));
            ItemPipeTicker.tick(site.level, 1215);
            row.pipe(1).count();
            CoverTicker.tick(site.level, 1215);
            assertEquals(0, target.countItem(Items.APPLE));
            ItemPipeTicker.tick(site.level, 1235);
            CoverTicker.tick(site.level, 1235);
            assertEquals(5, target.countItem(Items.APPLE));
        });
    }

    @Test
    void itsFilterCountsButSwitchesAndOtherFiltersDoNot(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/huge", "brass/huge", "brass/huge");
            ChestBlockEntity target = row.target();
            ChestBlockEntity near = row.source(1, new ItemStack(Items.CARROT, 8), new ItemStack(Items.APPLE, 9));
            ChestBlockEntity far = row.source(2, new ItemStack(Items.APPLE, 7));
            row.pipe(1).setSwitch(Direction.UP, new SideSwitch(true, true));
            ItemStack other = GTTechnology.get(1023).toStack();
            other.set(GTCovers.FILTERED_ITEM, Items.CARROT);
            assertTrue(Covers.install(row.pipe(2), Direction.UP, other));
            row.filter(Items.APPLE);
            row.seconds(1);
            assertEquals(List.of(9, 8), List.of(target.countItem(Items.APPLE), near.countItem(Items.CARROT)));
            row.seconds(1);
            assertEquals(16, target.countItem(Items.APPLE));
            assertTrue(far.isEmpty());
            row.seconds(3);
            assertEquals(8, near.countItem(Items.CARROT));
            assertEquals(0, target.countItem(Items.CARROT));
        });
    }

    @Test
    void onlyConnectedSidesAndNeverItsOwn(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/huge", "brass/huge");
            ChestBlockEntity target = row.target();
            target.setItem(0, new ItemStack(Items.APPLE, 3));
            ChestBlockEntity unconnected = row.chest(row.at(1).below(), new ItemStack(Items.CARROT, 3));
            row.seconds(2);
            assertEquals(3, target.getItem(0).getCount());
            assertEquals(3, unconnected.countItem(Items.CARROT));
            assertEquals(0, row.used(0));
        });
    }

    @Test
    void withoutATargetItDropsThem(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "brass/huge", "brass/huge");
            ChestBlockEntity source = row.source(1, new ItemStack(Items.APPLE, 12));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> row.seconds(2));
            assertEquals(12, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
            assertTrue(source.isEmpty());
        });
    }

    /** Things are sent and fetched through the same pipes at once, and into a chest that gets full. */
    @Test
    void nothingIsLostOrDoubled(MinecraftServer server) {
        on(server, site -> {
            Row row = new Row(site, "osmiridium/medium", "platinum/huge", "brass/restrictive_large", "electrum/medium", "brass/huge");
            ChestBlockEntity target = row.target();
            for (int slot = 0; slot < 15; slot++) target.setItem(slot, new ItemStack(Items.DIRT, 64));
            ChestBlockEntity[] sources = new ChestBlockEntity[4];
            int expected = 0;
            for (int i = 0; i < sources.length; i++) {
                sources[i] = row.source(i + 1);
                for (int slot = 0; slot < 8; slot++) {
                    int count = 1 + (i * 17 + slot * 29) % 64;
                    sources[i].setItem(slot, new ItemStack(slot % 3 == 0 ? Items.CARROT : Items.APPLE, count));
                    expected += count;
                }
            }
            for (int second = 0; second < 60; second++) {
                ItemStack sent = new ItemStack(Items.CARROT, 1 + second % 64);
                expected += sent.getCount() - row.pipe(1).access(Direction.UP).insertItem(0, sent, false).getCount();
                row.seconds(1);
                assertEquals(expected, count(row, target, sources), "after " + second + " seconds");
            }
            assertEquals(12 * 64, target.countItem(Items.APPLE) + target.countItem(Items.CARROT), "The chest is full");
            assertFalse(sources[3].isEmpty());
        });
    }

    private static int count(Row row, ChestBlockEntity target, ChestBlockEntity... sources) {
        int count = target.countItem(Items.APPLE) + target.countItem(Items.CARROT);
        for (ChestBlockEntity source : sources) count += source.countItem(Items.APPLE) + source.countItem(Items.CARROT);
        for (int i = 0; i < 5; i++) {
            var inside = row.pipe(i).inventory();
            for (int slot = 0; slot < inside.getSlots(); slot++) count += inside.getStackInSlot(slot).getCount();
        }
        return count;
    }
}
