package gregtech.machine.pipeline;

import gregtech.cover.Switchable;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * Remembers where its pipeline leads to. It only looks for that when it is needed, and again when a part of the pipeline
 * changes. Another end that is built later has to be found with a soft hammer, as in the original.
 *
 * @param <T> what goes through, as others see it
 */
public abstract class PipelineEndBlockEntity<T> extends BlockEntity implements Switchable {
    private final BlockCapability<T, @Nullable Direction> capability;
    private boolean switchedOff;
    private @Nullable PipelineEndBlockEntity<T> target;
    private @Nullable PipelineEndBlockEntity<T> sender;
    /** Its own position if there is no other end. */
    private @Nullable BlockPos targetPos;
    private @Nullable PipelineBlock pipe;
    private LongSet seen = LongSets.EMPTY_SET;
    /** Two pipelines can lead into each other, which would never end. */
    private boolean isAsking;

    protected PipelineEndBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, BlockCapability<T, @Nullable Direction> capability) {
        super(type, pos, state);
        this.capability = capability;
    }

    /** Whether it can use such a pipeline. */
    protected abstract boolean fits(PipelineBlock pipe);

    protected final Direction facing() {
        return getBlockState().getValue(PipelineEndBlock.FACING);
    }

    /** What the pipeline is made of, once it has found the other end. */
    protected final @Nullable PipelineBlock pipe() {
        return pipe;
    }

    /** Where the pipeline ends, or null. Looks for it if necessary, and claims it if nobody else has. */
    final @Nullable PipelineEndBlockEntity<T> target() {
        if (switchedOff || !(level instanceof ServerLevel)) return null;
        if (targetPos == null) search();
        else if (target == null || target.isRemoved()) findAgain();
        if (target == null || target == this) return null;
        if (target.validSender() == null) target.sender = this;
        return target.sender == this ? target : null;
    }

    /** After its chunk was gone for a while. */
    private void findAgain() {
        target = null;
        if (!level.isLoaded(targetPos)) return;
        BlockEntity found = level.getBlockEntity(targetPos);
        if (isSameKind(found)) target = cast(found);
        else targetPos = null;
    }

    private boolean isSameKind(@Nullable BlockEntity other) {
        return other != null && other.getType() == getType();
    }

    @SuppressWarnings("unchecked")
    private PipelineEndBlockEntity<T> cast(BlockEntity other) {
        return (PipelineEndBlockEntity<T>) other;
    }

    private @Nullable PipelineEndBlockEntity<T> validSender() {
        return sender != null && !sender.isRemoved() && sender.target == this ? sender : null;
    }

    final @Nullable BlockPos senderPos() {
        return validSender() == null ? null : sender.getBlockPos();
    }

    final @Nullable BlockPos targetPos() {
        return targetPos;
    }

    /** Follows the pipeline, through chunks that are not loaded as well. An end that gets something does not send. */
    final void search() {
        if (validSender() != null || !(level instanceof ServerLevel serverLevel)) return;
        targetPos = worldPosition;
        target = this;
        sender = null;
        pipe = null;
        BlockPos start = worldPosition.relative(facing().getOpposite());
        seen = LongSets.singleton(start.asLong());
        if (!(level.getBlockState(start).getBlock() instanceof PipelineBlock first) || !fits(first)) return;
        pipe = first;
        PipelineSearch.Result result = PipelineSearch.from(start.asLong(), new Surroundings(serverLevel, first));
        seen = result.seen();
        if (!result.isFound()) return;
        targetPos = BlockPos.of(result.end());
        target = cast(level.getBlockEntity(targetPos));
    }

    private final class Surroundings implements PipelineSearch.Surroundings {
        private final ServerLevel level;
        private final PipelineBlock pipe;

        private Surroundings(ServerLevel level, PipelineBlock pipe) {
            this.level = level;
            this.pipe = pipe;
        }

        @Override
        public boolean isPipe(long pos) {
            return level.getBlockState(BlockPos.of(pos)).is(pipe);
        }

        @Override
        public boolean isEnd(long pos) {
            return pos != worldPosition.asLong() && level.getBlockState(BlockPos.of(pos)).getBlock() instanceof PipelineEndBlock
                    && isSameKind(level.getBlockEntity(BlockPos.of(pos)));
        }

        @Override
        public long inFrontOf(long end) {
            return BlockPos.offset(end, level.getBlockState(BlockPos.of(end)).getValue(PipelineEndBlock.FACING));
        }

        @Override
        public long neighbour(long pos, int side) {
            return BlockPos.offset(pos, Direction.from3DDataValue(side));
        }
    }

    final void onPipelineChanged(BlockPos pos) {
        if (!seen.contains(pos.asLong()) && !worldPosition.relative(facing().getOpposite()).equals(pos)) return;
        targetPos = null;
        target = null;
        sender = null;
        seen = LongSets.EMPTY_SET;
    }

    /** What is behind the other end, or null if nothing can go there at the moment. */
    protected final @Nullable T destination() {
        if (isAsking) return null;
        isAsking = true;
        try {
            PipelineEndBlockEntity<T> end = target();
            if (end == null) return null;
            BlockPos pos = end.getBlockPos().relative(end.facing().getOpposite());
            return level.isLoaded(pos) ? level.getCapability(capability, pos, end.facing()) : null;
        } finally {
            isAsking = false;
        }
    }

    /** Runs something at the destination, which may be a pipeline itself. */
    protected final <R> R atDestination(R otherwise, Function<T, R> action) {
        T destination = destination();
        if (destination == null) return otherwise;
        isAsking = true;
        try {
            return action.apply(destination);
        } finally {
            isAsking = false;
        }
    }

    @Override
    public final boolean isSwitchedOn() {
        return !switchedOff;
    }

    @Override
    public final void switchOn(boolean on) {
        switchedOff = !on;
        setChanged();
    }

    @Override
    public final void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) LoadedEnds.add(serverLevel, this);
    }

    @Override
    public final void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) LoadedEnds.remove(serverLevel, this);
    }

    /** Where it leads to is not saved, because the pipeline may have changed while its chunk was gone. */
    @Override
    protected final void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("switched_off", switchedOff);
    }

    @Override
    protected final void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        switchedOff = tag.getBoolean("switched_off");
    }
}
