package gregtech.machine.electric;

import gregtech.cover.MachineStatus;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.electric.LongDistanceLine.Fate;
import gregtech.machine.rotation.RecentActivity;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTPowerItems;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Sends current to the transformer at the other end of its wire, and keeps nothing. It only looks for that when it is needed, and
 * again when a part of the wire changes. A transformer that is built later has to be found with a soft hammer, as in the original.
 */
public final class LongDistanceTransformerBlockEntity extends RotatingBlockEntity implements EnergyReceiver, Switchable, MachineStatus {
    private final RecentActivity activity = new RecentActivity();
    private boolean active;
    private boolean wasActive;
    private boolean switchedOff;
    private @Nullable LongDistanceTransformerBlockEntity target;
    private @Nullable LongDistanceTransformerBlockEntity sender;
    /** Its own position if there is no other end. */
    private @Nullable BlockPos targetPos;
    private long distance;
    private long voltage;
    private LongSet seen = LongSets.EMPTY_SET;
    /** Two wires can lead into each other. */
    private boolean isSending;

    public LongDistanceTransformerBlockEntity(BlockPos pos, BlockState state) {
        super(GTPowerItems.LONG_DISTANCE_TRANSFORMER_ENTITY.get(), pos, state);
    }

    private LongDistanceTransformerBlock block() {
        return (LongDistanceTransformerBlock) getBlockState().getBlock();
    }

    private Direction front() {
        return getBlockState().getValue(LongDistanceTransformerBlock.FACING);
    }

    private Direction back() {
        return front().getOpposite();
    }

    void tick() {
        activity.remember(active);
        wasActive = active;
        active = false;
        show(getBlockState().setValue(LongDistanceTransformerBlock.ACTIVITY, look()));
    }

    private LongDistanceActivity look() {
        if (switchedOff) return LongDistanceActivity.NONE;
        if (target != null && target.isRemoved()) return LongDistanceActivity.UNLOADED;
        if (activity.isAlwaysActive()) return LongDistanceActivity.ALWAYS;
        return activity.isSometimesActive() ? LongDistanceActivity.SOMETIMES : LongDistanceActivity.NONE;
    }

    // Finding the other end

    /** Where the wire ends, or null. Looks for it if necessary, and claims it if nobody else has. */
    @Nullable LongDistanceTransformerBlockEntity target() {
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
        if (level.getBlockEntity(targetPos) instanceof LongDistanceTransformerBlockEntity found) target = found;
        else targetPos = null;
    }

    private @Nullable LongDistanceTransformerBlockEntity validSender() {
        return sender != null && !sender.isRemoved() && sender.target == this ? sender : null;
    }

    @Nullable BlockPos senderPos() {
        return validSender() == null ? null : sender.getBlockPos();
    }

    @Nullable BlockPos targetPos() {
        return targetPos;
    }

    /** Follows the wire, through chunks that are not loaded as well. A transformer that gets something does not send. */
    void search() {
        if (validSender() != null || !(level instanceof ServerLevel serverLevel)) return;
        targetPos = worldPosition;
        target = this;
        sender = null;
        distance = 0;
        voltage = 0;
        BlockPos start = worldPosition.relative(back());
        seen = LongSets.singleton(start.asLong());
        LongDistanceSearch.Result result = follow(serverLevel, start);
        if (result == null) return;
        voltage = ((LongDistanceWireBlock) level.getBlockState(start).getBlock()).maxVoltage();
        seen = result.seen();
        if (!result.isFound() || !(level.getBlockEntity(BlockPos.of(result.end())) instanceof LongDistanceTransformerBlockEntity found)) return;
        distance = result.distance();
        targetPos = found.getBlockPos();
        target = found;
    }

    private LongDistanceSearch.@Nullable Result follow(ServerLevel level, BlockPos start) {
        return level.getBlockState(start).getBlock() instanceof LongDistanceWireBlock wire
                ? LongDistanceSearch.from(start.asLong(), new Surroundings(level, wire)) : null;
    }

    private final class Surroundings implements LongDistanceSearch.Surroundings {
        private final ServerLevel level;
        private final LongDistanceWireBlock wire;

        private Surroundings(ServerLevel level, LongDistanceWireBlock wire) {
            this.level = level;
            this.wire = wire;
        }

        @Override
        public boolean isWire(long pos) {
            return level.getBlockState(BlockPos.of(pos)).is(wire);
        }

        @Override
        public boolean isEnd(long pos) {
            return pos != worldPosition.asLong() && level.getBlockState(BlockPos.of(pos)).getBlock() instanceof LongDistanceTransformerBlock;
        }

        @Override
        public long inFrontOf(long end) {
            return BlockPos.offset(end, level.getBlockState(BlockPos.of(end)).getValue(LongDistanceTransformerBlock.FACING));
        }

        @Override
        public long neighbour(long pos, int side) {
            return BlockPos.offset(pos, Direction.from3DDataValue(side));
        }
    }

    void onWireChanged(BlockPos pos) {
        if (!seen.contains(pos.asLong()) && !worldPosition.relative(back()).equals(pos)) return;
        forgetTarget();
    }

    private void forgetTarget() {
        targetPos = null;
        target = null;
        sender = null;
        seen = LongSets.EMPTY_SET;
    }

    /** Turning it around changes where its wire is. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean isTurned = state.getValue(LongDistanceTransformerBlock.FACING) != front();
        super.setBlockState(state);
        if (isTurned) forgetTarget();
    }

    // Electricity

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == front() ? this : null;
    }

    @Override
    public boolean takes(EnergyType type) {
        return type == EnergyType.ELECTRICITY;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.ELECTRICITY || packetSize == 0 || packets <= 0 || isSending) return 0;
        LongDistanceTransformerBlockEntity end = target();
        if (end == null) return 0;
        LongDistanceLine line = new LongDistanceLine(block().input(), voltage, distance, end.block().output());
        long size = Math.abs(packetSize);
        Fate fate = line.fateOf(size);
        if (fate == Fate.REFUSED) return 0;
        if (simulate) return packets;
        switch (fate) {
            case TOO_STRONG_FOR_INPUT -> playSound(OverchargeSounds.of(type));
            case TOO_STRONG_FOR_OUTPUT -> end.playSound(OverchargeSounds.of(type));
            case BURNS_WIRE -> burnWire();
            case ARRIVES -> {
                return send(end, Long.signum(packetSize) * line.arriving(size), packets);
            }
            default -> {}
        }
        return packets;
    }

    private long send(LongDistanceTransformerBlockEntity end, long size, long packets) {
        isSending = true;
        try {
            long used = end.neighbours().insert(end.back(), EnergyType.ELECTRICITY, size, packets);
            if (used > 0) {
                active = true;
                end.active = true;
            }
            return used;
        } finally {
            isSending = false;
        }
    }

    /** Nothing is left of the whole wire. */
    private void burnWire() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        LongDistanceSearch.Result result = follow(serverLevel, worldPosition.relative(back()));
        if (result == null) return;
        result.wires().forEach(wire -> {
            BlockPos pos = BlockPos.of(wire);
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        });
        result.wires().forEach(wire -> {
            BlockPos above = BlockPos.of(wire).above();
            if (level.isEmptyBlock(above)) level.setBlockAndUpdate(above, BaseFireBlock.getState(level, above));
        });
    }

    // Covers

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    @Override
    public void switchOn(boolean on) {
        switchedOff = !on;
        setChanged();
    }

    @Override
    public boolean couldWork() {
        return true;
    }

    @Override
    public boolean hasPower() {
        return wasActive || active;
    }

    @Override
    public boolean isWorking() {
        return hasPower();
    }

    @Override
    public boolean hasSucceeded() {
        return false;
    }

    /** It never finishes anything. */
    @Override
    public int answers() {
        return 3;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) LoadedTransformers.add(serverLevel, this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) LoadedTransformers.remove(serverLevel, this);
    }

    /** Where it leads to is not saved, because the wire may have changed while its chunk was gone. */
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("switched_off", switchedOff);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        switchedOff = tag.getBoolean("switched_off");
    }
}
