package gregtech.pipe.item;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.cover.CoverTicker;
import gregtech.cover.Covers;
import gregtech.machine.TestSite;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTCovers;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ItemPipesTest {
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    /** Item pipes on a {@link TestSite}, with a clock of their own that begins at a full second. */
    private static final class Pipes {
        private final TestSite site;
        private final List<String> messages = new ArrayList<>();
        private long time = 1200;

        private Pipes(TestSite site) {
            this.site = site;
            ItemPipeTicker.tick(site.level, time);
        }

        ItemPipeBlockEntity place(BlockPos pos, String pipe, Direction... connections) {
            BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id("item_pipe/" + pipe)).defaultBlockState();
            for (Direction side : connections) state = ConnectorBlock.withConnection(state, side, true);
            site.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            return (ItemPipeBlockEntity) site.level.getBlockEntity(pos);
        }

        /** Pipes to the east that are connected to each other, with a chest above each but the first. */
        List<ChestBlockEntity> row(String... pipes) {
            List<ChestBlockEntity> chests = new ArrayList<>();
            for (int i = 0; i < pipes.length; i++) {
                BlockPos pos = at(i);
                place(pos, pipes[i], i == 0 ? new Direction[] {Direction.EAST, Direction.WEST}
                        : i == pipes.length - 1 ? new Direction[] {Direction.WEST, Direction.UP}
                        : new Direction[] {Direction.WEST, Direction.EAST, Direction.UP});
                if (i > 0) chests.add(chest(pos.above()));
            }
            return chests;
        }

        BlockPos at(int number) {
            return site.center().west(4).east(number);
        }

        ItemPipeBlockEntity pipe(int number) {
            return (ItemPipeBlockEntity) site.level.getBlockEntity(at(number));
        }

        ChestBlockEntity chest(BlockPos pos) {
            site.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            site.level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
            return (ChestBlockEntity) site.level.getBlockEntity(pos);
        }

        IItemHandler side(BlockPos pos, Direction side) {
            return site.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        }

        /** Puts something into the first pipe of a row, and returns what is left. */
        ItemStack insert(int slot, ItemStack stack) {
            return side(at(0), Direction.WEST).insertItem(slot, stack, false);
        }

        void halfSeconds(int count) {
            for (int i = 0; i < count; i++) ItemPipeTicker.tick(site.level, time += 10);
        }

        void use(MaterialToolItem tool, BlockPos pos, Direction face) {
            ServerPlayer player = TestPlayers.holding(site.level, tool.create(ToolMaterials.of("Steel", "Steel")), messages::add);
            player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atLowerCornerOf(pos).add(MIDDLE), face, pos, false));
        }
    }

    private static void on(MinecraftServer server, Consumer<Pipes> test) {
        TestSite.on(server, site -> test.accept(new Pipes(site)));
    }

    private static int count(ChestBlockEntity chest) {
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) count += chest.getItem(slot).getCount();
        return count;
    }

    private static void fill(ChestBlockEntity chest) {
        for (int slot = 0; slot < chest.getContainerSize(); slot++) chest.setItem(slot, new ItemStack(Items.DIRT, 64));
    }

    @Test
    void itemsWaitForHalfASecondAndGoToTheNearestChest(MinecraftServer server) {
        on(server, pipes -> {
            List<ChestBlockEntity> chests = pipes.row("brass/medium", "brass/medium", "brass/medium", "brass/medium");
            assertTrue(pipes.insert(0, new ItemStack(Items.APPLE, 40)).isEmpty());
            pipes.halfSeconds(1);
            assertEquals(40, pipes.pipe(0).inventory().getStackInSlot(0).getCount());
            pipes.halfSeconds(1);
            assertTrue(pipes.pipe(0).isEmpty());
            assertEquals(List.of(40, 0, 0), chests.stream().map(ItemPipesTest::count).toList());
        });
    }

    @Test
    void aFullChestSendsThemOn(MinecraftServer server) {
        on(server, pipes -> {
            List<ChestBlockEntity> chests = pipes.row("brass/medium", "brass/medium", "brass/medium");
            fill(chests.getFirst());
            pipes.insert(0, new ItemStack(Items.APPLE, 40));
            pipes.halfSeconds(2);
            assertEquals(40, count(chests.getLast()));
        });
    }

    /** One way leads through a ring of steel, the other is longer. */
    @Test
    void restrictivePipesAreAvoided(MinecraftServer server) {
        on(server, pipes -> {
            BlockPos start = pipes.site.center();
            pipes.place(start, "brass/medium", Direction.WEST, Direction.EAST, Direction.SOUTH);
            pipes.place(start.east(), "brass/restrictive_medium", Direction.WEST, Direction.UP);
            ChestBlockEntity near = pipes.chest(start.east().above());
            pipes.place(start.south(), "brass/medium", Direction.NORTH, Direction.SOUTH);
            pipes.place(start.south(2), "brass/medium", Direction.NORTH, Direction.UP);
            ChestBlockEntity far = pipes.chest(start.south(2).above());
            pipes.side(start, Direction.WEST).insertItem(0, new ItemStack(Items.APPLE), false);
            pipes.halfSeconds(2);
            assertEquals(1, count(far));
            fill(far);
            pipes.side(start, Direction.WEST).insertItem(0, new ItemStack(Items.APPLE), false);
            pipes.halfSeconds(3);
            assertEquals(1, count(near));
        });
    }

    @Test
    void onlyOneSideFillsAPipeAndNothingGoesBackThere(MinecraftServer server) {
        on(server, pipes -> {
            BlockPos pos = pipes.site.center();
            ItemPipeBlockEntity pipe = pipes.place(pos, "platinum/medium", Direction.WEST, Direction.EAST);
            ChestBlockEntity source = pipes.chest(pos.west());
            assertEquals(4, pipe.inventory().getSlots());
            assertEquals(1, pipes.side(pos, Direction.UP).insertItem(0, new ItemStack(Items.APPLE), false).getCount(), "Not connected");
            assertEquals(1, pipes.side(pos, null).insertItem(0, new ItemStack(Items.APPLE), false).getCount(), "From nowhere");
            assertTrue(pipes.side(pos, Direction.WEST).insertItem(0, new ItemStack(Items.APPLE), false).isEmpty());
            assertEquals(1, pipes.side(pos, Direction.WEST).insertItem(0, new ItemStack(Items.APPLE), false).getCount(), "Used slots take no more");
            assertTrue(pipes.side(pos, Direction.WEST).insertItem(1, new ItemStack(Items.APPLE), false).isEmpty());
            assertEquals(1, pipes.side(pos, Direction.EAST).insertItem(2, new ItemStack(Items.APPLE), true).getCount(), "The other side has to wait");
            pipes.halfSeconds(5);
            assertEquals(0, count(source));
            assertFalse(pipe.isEmpty());
            assertEquals(1, pipes.side(pos, Direction.EAST).extractItem(0, 1, false).getCount());
            assertEquals(1, pipes.side(pos, null).extractItem(1, 1, false).getCount());
            pipes.halfSeconds(1);
            assertTrue(pipes.side(pos, Direction.EAST).insertItem(2, new ItemStack(Items.APPLE), false).isEmpty());
            pipes.halfSeconds(2);
            assertEquals(1, count(source));
        });
    }

    @Test
    void bandwidthLimitsStacksPerSecond(MinecraftServer server) {
        on(server, pipes -> {
            List<ChestBlockEntity> chests = pipes.row("platinum/huge", "brass/medium");
            for (int slot = 0; slot < 3; slot++) pipes.insert(slot, new ItemStack(Items.APPLE, 64));
            pipes.halfSeconds(2);
            assertEquals(64, count(chests.getFirst()), "One in this second");
            pipes.halfSeconds(1);
            assertEquals(64, count(chests.getFirst()));
            pipes.halfSeconds(1);
            assertEquals(128, count(chests.getFirst()));
        });
    }

    @Test
    void aMonkeyWrenchClosesSides(MinecraftServer server) {
        on(server, pipes -> {
            List<ChestBlockEntity> chests = pipes.row("brass/medium", "brass/medium", "brass/medium");
            pipes.use(GTTools.MONKEY_WRENCH.get(), pipes.at(1), Direction.UP);
            assertEquals(List.of("message.gregtech.item_pipe.input_on", "message.gregtech.item_pipe.output_off"), pipes.messages);
            pipes.insert(0, new ItemStack(Items.APPLE, 40));
            pipes.halfSeconds(2);
            assertEquals(List.of(0, 40), chests.stream().map(ItemPipesTest::count).toList());
            pipes.use(GTTools.MONKEY_WRENCH.get(), pipes.at(1), Direction.UP);
            IItemHandler top = pipes.side(pipes.at(1), Direction.UP);
            assertEquals(1, top.insertItem(0, new ItemStack(Items.APPLE), true).getCount(), "Closed to the inside, open to the outside");
            pipes.use(GTTools.MONKEY_WRENCH.get(), pipes.at(1), Direction.EAST);
            assertEquals("message.gregtech.item_pipe.between_pipes", pipes.messages.getLast());
        });
    }

    @Test
    void aFilterOnlyLetsItsItemOut(MinecraftServer server) {
        on(server, pipes -> {
            List<ChestBlockEntity> chests = pipes.row("brass/medium", "brass/medium", "brass/medium");
            ItemStack filter = new ItemStack(BuiltInRegistries.ITEM.get(GTTechnology.get(1023).getId()));
            filter.set(GTCovers.FILTERED_ITEM, Items.CARROT);
            assertTrue(Covers.install(pipes.pipe(1), Direction.UP, filter));
            pipes.insert(0, new ItemStack(Items.APPLE));
            pipes.halfSeconds(2);
            assertEquals(List.of(0, 1), chests.stream().map(ItemPipesTest::count).toList());
            pipes.insert(0, new ItemStack(Items.CARROT));
            pipes.halfSeconds(2);
            assertEquals(List.of(1, 1), chests.stream().map(ItemPipesTest::count).toList());
        });
    }

    @Test
    void conveyorsAndRobotArmsOnlyFillPipes(MinecraftServer server) {
        on(server, pipes -> {
            for (String cover : List.of("component/conveyor/puv1", "component/robot_arm/puv1")) {
                BlockPos pos = pipes.site.center();
                ItemPipeBlockEntity pipe = pipes.place(pos, "brass/medium", Direction.WEST);
                ChestBlockEntity source = pipes.chest(pos.west());
                source.setItem(0, new ItemStack(Items.APPLE, 20));
                assertTrue(Covers.install(pipe, Direction.WEST, new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id(cover)))));
                assertEquals(1, Covers.at(pipe, Direction.WEST).design(), "It starts turned inwards");
                pipes.use(GTTools.SCREWDRIVER.get(), pos, Direction.WEST);
                pipes.use(GTTools.MONKEY_WRENCH.get(), pos, Direction.WEST);
                assertEquals(1, Covers.at(pipe, Direction.WEST).design(), "and stays like that");
                CoverTicker.tick(pipes.site.level, 0);
                assertEquals(20, pipe.inventory().getStackInSlot(0).getCount(), cover);
                assertEquals(0, count(source));
                pipes.site.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        });
    }

    @Test
    void vanillaHoppersThatPointToAPipeGetNothing(MinecraftServer server) {
        on(server, pipes -> {
            BlockPos pos = pipes.site.center();
            ItemPipeBlockEntity pipe = pipes.place(pos, "brass/medium", Direction.WEST, Direction.EAST);
            BlockState hopper = Blocks.HOPPER.defaultBlockState();
            pipes.site.level.setBlock(pos.east(), hopper.setValue(HopperBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
            pipes.side(pos, Direction.WEST).insertItem(0, new ItemStack(Items.APPLE), false);
            pipes.halfSeconds(4);
            assertFalse(pipe.isEmpty());
            pipes.site.level.setBlock(pos.east(), hopper.setValue(HopperBlock.FACING, Direction.DOWN), Block.UPDATE_CLIENTS);
            pipes.halfSeconds(2);
            assertTrue(pipe.isEmpty());
        });
    }

    @Test
    void connectsToWhateverHasSlots(MinecraftServer server) {
        on(server, pipes -> {
            BlockPos pos = pipes.site.center();
            pipes.chest(pos.east());
            pipes.site.level.setBlock(pos.north(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            pipes.site.level.setBlock(pos.south(), BuiltInRegistries.BLOCK.get(GregTech.id("fluid_pipe/medium/bronze")).defaultBlockState(), Block.UPDATE_CLIENTS);
            pipes.place(pos, "brass/medium");
            ItemPipeBlock block = (ItemPipeBlock) pipes.site.level.getBlockState(pos).getBlock();
            assertTrue(block.connect(pipes.site.level, pos, Direction.EAST));
            assertFalse(block.connect(pipes.site.level, pos, Direction.NORTH));
            assertFalse(block.connect(pipes.site.level, pos, Direction.SOUTH), "Not to pipes for fluids");
            assertTrue(block.connect(pipes.site.level, pos, Direction.WEST), "Air is an open end");
            pipes.halfSeconds(1);
        });
    }

    @Test
    void remembersEverythingAndDropsItWhenBroken(MinecraftServer server) {
        on(server, pipes -> {
            BlockPos pos = pipes.site.center();
            ItemPipeBlockEntity pipe = pipes.place(pos, "platinum/medium", Direction.WEST);
            pipes.side(pos, Direction.WEST).insertItem(2, new ItemStack(Items.APPLE, 33), false);
            pipe.setSwitch(Direction.UP, new SideSwitch(true, false));
            pipe.count();
            CompoundTag saved = pipe.saveWithoutMetadata(server.registryAccess());
            ItemPipeBlockEntity loaded = new ItemPipeBlockEntity(pos, pipe.getBlockState());
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(33, loaded.inventory().getStackInSlot(2).getCount());
            assertFalse(loaded.isEmpty());
            assertEquals(new SideSwitch(true, false), loaded.switchOf(Direction.UP));
            assertEquals(saved, loaded.saveWithoutMetadata(server.registryAccess()));

            List<ItemEntity> dropped = pipes.site.itemsDroppedBy(() -> pipes.site.level.destroyBlock(pos, true));
            assertEquals(33, dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.APPLE)).mapToInt(ItemStack::getCount).sum());
            assertEquals(1, dropped.stream().filter(item -> item.getItem().is(pipe.getBlockState().getBlock().asItem())).count());
        });
    }

    @Test
    void explosionsDestroyAboutTwoThirds(MinecraftServer server) {
        on(server, pipes -> {
            BlockPos pos = pipes.site.center();
            ItemPipeBlockEntity pipe = pipes.place(pos, "vibranium_silver/medium", Direction.WEST);
            for (int slot = 0; slot < 512; slot++) pipe.inventory().setStackInSlot(slot, new ItemStack(Items.IRON_SWORD));
            Level level = pipes.site.level;
            List<ItemEntity> dropped = pipes.site.itemsDroppedBy(() -> pipe.getBlockState().onBlockExploded(level, pos,
                    new Explosion(level, null, pos.getX(), pos.getY(), pos.getZ(), 4, false,
                            Explosion.BlockInteraction.DESTROY)));
            assertTrue(dropped.size() > 100 && dropped.size() < 250, dropped.size() + " are left");
        });
    }

    /** Whatever happens in a network, nothing appears or vanishes. */
    @Test
    void noItemIsLostOrDoubled(MinecraftServer server) {
        on(server, pipes -> {
            List<ChestBlockEntity> chests = pipes.row("platinum/huge", "brass/large", "osmiridium/medium", "brass/restrictive_medium", "electrum/huge");
            for (int slot = 0; slot < 26; slot++) chests.getFirst().setItem(slot, new ItemStack(Items.DIRT, 64));
            int inserted = 0;
            int slots = pipes.pipe(0).inventory().getSlots();
            for (int round = 0; round < 40; round++) {
                for (int slot = 0; slot < slots; slot++) {
                    int offered = 1 + (round * 7 + slot * 13) % 64;
                    inserted += offered - pipes.insert(slot, new ItemStack(slot % 2 == 0 ? Items.APPLE : Items.CARROT, offered)).getCount();
                }
                pipes.halfSeconds(1);
            }
            int found = -26 * 64 + chests.stream().mapToInt(ItemPipesTest::count).sum();
            for (int i = 0; i < 5; i++) {
                IItemHandler inside = pipes.pipe(i).inventory();
                for (int slot = 0; slot < inside.getSlots(); slot++) found += inside.getStackInSlot(slot).getCount();
            }
            assertEquals(inserted, found);
            assertTrue(inserted > 1000);
        });
    }
}
