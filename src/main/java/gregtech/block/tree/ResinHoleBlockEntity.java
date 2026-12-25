package gregtech.block.tree;

import gregtech.registry.GTTrees;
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

    /**
     * Every hole of a rubber tree that is loaded, on any server. Chunks are generated on other threads, which ask as well. A server that
     * stops does not say goodbye to its chunks, so this must not hold on to them.
     */
    private static final Set<ResinHoleBlockEntity> LOADED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private int ticks;

    public ResinHoleBlockEntity(BlockPos pos, BlockState state) {
        super(GTTrees.RESIN_HOLE_ENTITY.get(), pos, state);
    }

    /** Whether there is a hole of a rubber tree in the loaded part of the world, less than 256 blocks away. Height does not matter. */
    static boolean isAnyNear(Level level, BlockPos pos) {
        synchronized (LOADED) {
            return LOADED.stream().anyMatch(hole -> hole.level == level
                    && Math.abs(hole.worldPosition.getX() - pos.getX()) < NEAR && Math.abs(hole.worldPosition.getZ() - pos.getZ()) < NEAR);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && getBlockState().is(GTTrees.RUBBER_RESIN_HOLE.get())) LOADED.add(this);
    }

    /** Also called when the chunk goes away. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        if (++ticks % TICKS_BETWEEN_TRIES != 0 || state.getValue(ResinHoleBlock.HAS_RESIN)) return;
        if (state.getBlock() instanceof ResinHoleBlock hole && hole.kind().fillsUp(level, pos)) {
            level.setBlock(pos, state.setValue(ResinHoleBlock.HAS_RESIN, true), Block.UPDATE_ALL);
        }
    }

    /** The leaves of a rubber tree. */
    static int countLeaves(Level level, BlockPos hole) {
        return TreeHole.RUBBER.countLeaves(level, hole);
    }
}
