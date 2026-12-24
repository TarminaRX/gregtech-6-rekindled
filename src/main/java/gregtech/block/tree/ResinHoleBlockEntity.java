package gregtech.block.tree;

import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Looks every half minute whether the tree is healthy enough for new resin. */
public final class ResinHoleBlockEntity extends BlockEntity {
    private static final int TICKS_BETWEEN_TRIES = 600;
    private static final int NEAR = 256;
    /** A tree has 86 leaves around its trunk at most. More than these are needed, and every further one helps. */
    private static final int LEAVES_WITHOUT_RESIN = 60;
    private static final int CHANCE = 260;
    private static final int HIGHEST_LOG_ABOVE = 9;

    /**
     * Everything that is loaded, on any server. Chunks are generated on other threads, which ask as well. A server that
     * stops does not say goodbye to its chunks, so this must not hold on to them.
     */
    private static final Set<ResinHoleBlockEntity> LOADED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private int ticks;

    public ResinHoleBlockEntity(BlockPos pos, BlockState state) {
        super(GTTrees.RESIN_HOLE_ENTITY.get(), pos, state);
    }

    /** Whether there is a hole in the loaded part of the world, less than 256 blocks away. Height does not matter. */
    static boolean isAnyNear(Level level, BlockPos pos) {
        synchronized (LOADED) {
            return LOADED.stream().anyMatch(hole -> hole.level == level
                    && Math.abs(hole.worldPosition.getX() - pos.getX()) < NEAR && Math.abs(hole.worldPosition.getZ() - pos.getZ()) < NEAR);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) LOADED.add(this);
    }

    /** Also called when the chunk goes away. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        if (++ticks % TICKS_BETWEEN_TRIES != 0 || state.getValue(ResinHoleBlock.HAS_RESIN)) return;
        int leaves = countLeaves(level, pos);
        if (leaves > LEAVES_WITHOUT_RESIN && level.random.nextInt(CHANCE) < leaves - LEAVES_WITHOUT_RESIN) {
            level.setBlock(pos, state.setValue(ResinHoleBlock.HAS_RESIN, true), Block.UPDATE_ALL);
        }
    }

    /** Leaves that players have placed do not count, and neither do those of other trees. */
    static int countLeaves(Level level, BlockPos hole) {
        TreeBlocks tree = GTTrees.get(TreeTypes.RUBBER);
        BlockPos top = hole.above();
        for (int i = 0; i < HIGHEST_LOG_ABOVE && tree.isTrunk(level.getBlockState(top)); i++) top = top.above();

        int leaves = isLeaves(level, top) ? 1 : 0;
        if (isLeaves(level, top.above())) leaves++;
        for (int below = 1; below <= 5; below++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (RubberTreeShape.hasLeaves(x, z, below) && isLeaves(level, top.offset(x, -below, z))) leaves++;
                }
            }
        }
        return leaves;
    }

    private static boolean isLeaves(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(GTTrees.get(TreeTypes.RUBBER).leaves().get()) && !state.getValue(TreeLeavesBlock.PERSISTENT);
    }
}
