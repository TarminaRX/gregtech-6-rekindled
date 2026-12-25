package gregtech.wire.redstone;

import gregtech.cover.Adjustable;
import gregtech.cover.Gauge;
import gregtech.cover.ProgressSource;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTRedstoneWires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The signal in one piece of wire.
 *
 * <p>Inside of wires, a signal is counted in tiny steps, so that it can lose less than one level in each block. A wire takes
 * the strongest signal from around it and remembers on which side that was, because it must not give it back there. When
 * its signal changes, all wires that depend on it follow in the same tick.
 *
 * <p>A selector cover gives it a signal of its own.
 */
public final class RedstoneWireBlockEntity extends BlockEntity implements Adjustable, ProgressSource {
    /** One level of a redstone signal. */
    public static final long FULL_STEP = Integer.MAX_VALUE;
    private static final Direction[] SIDES = Direction.values();
    private static final int STRONGEST = 15;
    private static final int THOUSANDTHS = 1000;

    private final long loss;
    private long redstone;
    /** Where its signal comes from, or null if nowhere. */
    private @Nullable Direction received;
    private int setting;
    /** Whether anything but another wire could notice a change. */
    private boolean isConnectedToOthers = true;
    private boolean needsLook = true;

    public RedstoneWireBlockEntity(BlockPos pos, BlockState state) {
        super(GTRedstoneWires.ENTITY.get(), pos, state);
        loss = ((RedstoneWireBlock) state.getBlock()).type().loss();
    }

    /** In parts of {@link #FULL_STEP}. Without a signal it is 0 or less. */
    public long redstone() {
        return redstone;
    }

    private boolean isConnected(Direction side) {
        return ConnectorBlock.isConnected(getBlockState(), side);
    }

    private @Nullable RedstoneWireBlockEntity wireAt(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RedstoneWireBlockEntity wire ? wire : null;
    }

    void onNeighbourChanged() {
        needsLook = true;
    }

    /** Signals from other blocks are only looked at here, once per tick. */
    void tick() {
        if (needsLook) {
            needsLook = false;
            findOthers();
        } else if (!isConnectedToOthers) {
            showPower();
            return;
        }
        update();
        showPower();
    }

    private void findOthers() {
        isConnectedToOthers = false;
        for (Direction side : SIDES) if (isConnected(side) && wireAt(side) == null) isConnectedToOthers = true;
    }

    /** Looks for a new signal and hands it on. */
    private void update() {
        if (!lookForSignal()) return;
        Set<RedstoneWireBlockEntity> updating = Set.of(this);
        while (!updating.isEmpty()) {
            Set<RedstoneWireBlockEntity> next = new LinkedHashSet<>();
            for (RedstoneWireBlockEntity wire : updating) {
                for (Direction side : SIDES) {
                    RedstoneWireBlockEntity other = wire.isConnected(side) ? wire.wireAt(side) : null;
                    if (other != null && other.isConnected(side.getOpposite()) && other.lookForSignal()) next.add(other);
                }
            }
            updating = next;
        }
    }

    /** @return whether it is another one now */
    private boolean lookForSignal() {
        long before = redstone;
        Direction source = received;
        long own = setting * FULL_STEP - loss;
        redstone = source == null ? 0 : signalFrom(source);
        if (redstone <= own) {
            redstone = own;
            received = null;
        }
        for (Direction side : SIDES) {
            if (side == source) continue;
            long offered = signalFrom(side);
            if (offered <= redstone) continue;
            redstone = offered;
            received = side;
        }
        if (redstone == before) return false;
        setChanged();
        if (isConnectedToOthers) tellOthers();
        return true;
    }

    /** The signal also goes through solid blocks. */
    private void tellOthers() {
        Block block = getBlockState().getBlock();
        level.updateNeighborsAt(worldPosition, block);
        for (Direction side : SIDES) {
            BlockPos pos = worldPosition.relative(side);
            if (level.isLoaded(pos) && level.getBlockState(pos).isRedstoneConductor(level, pos)) level.updateNeighborsAtExceptFromFacing(pos, block, side.getOpposite());
        }
    }

    private long signalFrom(Direction side) {
        if (!isConnected(side)) return 0;
        RedstoneWireBlockEntity wire = wireAt(side);
        if (wire != null) return wire.isConnected(side.getOpposite()) ? wire.redstone - wire.loss : 0;
        BlockPos pos = worldPosition.relative(side);
        if (!level.isLoaded(pos) || onlyTakes(level.getBlockState(pos))) return 0;
        return FULL_STEP * level.getSignal(pos, side) - loss;
    }

    /** Blocks that only use a signal. What they pass on comes from this wire more often than not. */
    private static boolean onlyTakes(BlockState state) {
        return state.is(Blocks.TNT) || state.is(Blocks.POWERED_RAIL) || state.is(Blocks.NOTE_BLOCK) || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.DOORS) || state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON) || state.is(Blocks.DISPENSER)
                || state.is(Blocks.DROPPER) || state.is(Blocks.CRAFTER) || state.is(Blocks.REDSTONE_LAMP);
    }

    /** What a block on a side gets. Dust and solid blocks get one less, because they pass it on. */
    int signalTo(Direction side) {
        if (redstone <= 0 || side == received || !isConnected(side) || wireAt(side) != null) return 0;
        BlockPos pos = worldPosition.relative(side);
        BlockState neighbour = level.getBlockState(pos);
        boolean passesOn = neighbour.is(Blocks.REDSTONE_WIRE) || neighbour.isRedstoneConductor(level, pos);
        return Math.max(0, power() - (passesOn ? 1 : 0));
    }

    /** From 0 to 15, rounded up. */
    private int power() {
        return Math.clamp(Math.ceilDiv(redstone, FULL_STEP), 0, STRONGEST);
    }

    int comparatorSignal() {
        return Math.clamp(redstone / FULL_STEP, 0, STRONGEST);
    }

    private void showPower() {
        BlockState state = getBlockState();
        if (!state.hasProperty(BareRedstoneWireBlock.POWER) || state.getValue(BareRedstoneWireBlock.POWER) == power()) return;
        // Whoever cares about the signal knows already.
        level.setBlock(worldPosition, state.setValue(BareRedstoneWireBlock.POWER, power()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    @Override
    public void adjust(int newSetting) {
        if (setting == newSetting) return;
        setting = newSetting;
        needsLook = true;
        setChanged();
    }

    @Override
    public int setting() {
        return setting;
    }

    @Override
    public Gauge progress() {
        return new Gauge(THOUSANDTHS * redstone / FULL_STEP, THOUSANDTHS * (STRONGEST + 1));
    }

    /** Opening and closing sides counts as well. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean isOnlyPower = state.hasProperty(BareRedstoneWireBlock.POWER)
                && state.setValue(BareRedstoneWireBlock.POWER, 0) == getBlockState().setValue(BareRedstoneWireBlock.POWER, 0);
        super.setBlockState(state);
        if (!isOnlyPower && level != null && !level.isClientSide) {
            findOthers();
            update();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("redstone", redstone);
        if (received != null) tag.putString("received", received.getSerializedName());
        if (setting != 0) tag.putInt("setting", setting);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        redstone = tag.getLong("redstone");
        received = Direction.byName(tag.getString("received"));
        setting = tag.getInt("setting");
        needsLook = true;
    }
}
