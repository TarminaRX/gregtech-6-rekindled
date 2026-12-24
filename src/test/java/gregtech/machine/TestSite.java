package gregtech.machine;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * An empty space on a real server where tests can build machines.
 *
 * <p>Tests tick the machines by hand and on the server thread, so the exact number of ticks is known.
 */
public final class TestSite {
    private static final BlockPos CENTER = new BlockPos(8, 200, 8);
    private static final int RADIUS = 5;

    private static ServerLevel sharedLevel;

    public final ServerLevel level;

    private TestSite(ServerLevel level) {
        this.level = level;
    }

    public static void on(MinecraftServer server, Consumer<TestSite> test) {
        server.submit(() -> {
            TestSite site = new TestSite(levelOf(server));
            site.clear();
            try {
                test.accept(site);
            } finally {
                site.clear();
            }
        }).join();
    }

    /** The server for unit tests has no world of its own, so this makes a flat one. It lives as long as the server. */
    private static ServerLevel levelOf(MinecraftServer server) {
        if (sharedLevel != null && sharedLevel.getServer() == server) return sharedLevel;
        try {
            Field storage = MinecraftServer.class.getDeclaredField("storageSource");
            storage.setAccessible(true);
            LevelStem overworld = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).get(LevelStem.OVERWORLD);
            ChunkProgressListener quiet = LoggerChunkProgressListener.create(0);
            sharedLevel = new ServerLevel(server, Util.backgroundExecutor(),
                    (LevelStorageSource.LevelStorageAccess) storage.get(server), server.getWorldData().overworldData(),
                    Level.OVERWORLD, overworld, quiet, false, 0, List.of(), false, null);
            return sharedLevel;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create a world for tests", e);
        }
    }

    public BlockPos center() {
        return CENTER;
    }

    /** Places a machine of this mod with its front to the north, and returns its block entity. */
    public <T extends BlockEntity> T place(BlockPos pos, String machine, Class<T> type) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("gregtech", machine));
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return type.cast(level.getBlockEntity(pos));
    }

    /** Ticks machines in the given order. */
    public void tick(int times, BlockEntity... machines) {
        for (int i = 0; i < times; i++) {
            for (BlockEntity machine : machines) tickOnce(machine);
        }
    }

    private <T extends BlockEntity> void tickOnce(T machine) {
        BlockState state = machine.getBlockState();
        @SuppressWarnings("unchecked")
        BlockEntityTicker<T> ticker = (BlockEntityTicker<T>) state.getTicker(level, machine.getType());
        ticker.tick(level, machine.getBlockPos(), state, machine);
    }

    /** Runs something and returns the items it dropped. Nothing is near enough to load entities, so events have to do. */
    public List<ItemEntity> itemsDroppedBy(Runnable action) {
        List<ItemEntity> dropped = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> listener = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item) dropped.add(item);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        action.run();
        NeoForge.EVENT_BUS.unregister(listener);
        return dropped;
    }

    private void clear() {
        BlockPos.betweenClosed(CENTER.offset(-RADIUS, -RADIUS, -RADIUS), CENTER.offset(RADIUS, RADIUS, RADIUS))
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
    }
}
