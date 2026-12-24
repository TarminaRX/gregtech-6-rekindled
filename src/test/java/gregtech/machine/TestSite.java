package gregtech.machine;

import gregtech.TestLevels;
import gregtech.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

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

    public final ServerLevel level;

    private TestSite(ServerLevel level) {
        this.level = level;
    }

    public static void on(MinecraftServer server, Consumer<TestSite> test) {
        server.submit(() -> {
            TestSite site = new TestSite(TestLevels.overworld(server));
            TestLevels.loadEntities(site.level, CENTER);
            site.clear();
            try {
                test.accept(site);
            } finally {
                TestPlayers.dismissAll();
                site.clear();
            }
        }).join();
    }

    public BlockPos center() {
        return CENTER;
    }

    /** Places a machine of this mod, with its front to the north if it has one, and returns its block entity. */
    public <T extends BlockEntity> T place(BlockPos pos, String machine, Class<T> type) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("gregtech", machine));
        level.setBlockAndUpdate(pos, block.defaultBlockState().trySetValue(MachineBlock.FACING, Direction.NORTH));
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

    /** Everyone shares this place, so blocks and creatures of one test must not disturb the next. */
    private void clear() {
        AABB everything = AABB.ofSize(Vec3.atCenterOf(CENTER), 4 * RADIUS, 4 * RADIUS, 4 * RADIUS);
        level.getEntities((Entity) null, everything, entity -> !(entity instanceof Player)).forEach(Entity::discard);
        BlockPos.betweenClosed(CENTER.offset(-RADIUS, -RADIUS, -RADIUS), CENTER.offset(RADIUS, RADIUS, RADIUS))
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
        // The game keeps what is planned for a block that is gone, and then plans nothing new for one of the same kind.
        level.getBlockTicks().clearArea(BoundingBox.fromCorners(CENTER.offset(-RADIUS, -RADIUS, -RADIUS), CENTER.offset(RADIUS, RADIUS, RADIUS)));
        // Machines that catch items would find what an earlier test left behind.
        level.getEntitiesOfClass(ItemEntity.class, new AABB(CENTER).inflate(RADIUS)).forEach(ItemEntity::discard);
    }
}
