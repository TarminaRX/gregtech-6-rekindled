package gregtech.pipe.item;

import gregtech.cover.CoverAccess;
import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.cover.ItemFilterCover;
import gregtech.cover.Gauge;
import gregtech.cover.ItemNetwork;
import gregtech.cover.ProgressSource;
import gregtech.machine.AutomationAccess;
import gregtech.machine.basic.ItemNeighbour;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.item.StackTransfer.Rule;
import gregtech.registry.GTCovers;
import gregtech.registry.GTItemPipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.Consumer;

/**
 * The inside of an item pipe.
 *
 * <p>Items stay in the pipe that they were put into. Twice a second it sends them straight to the nearest places that take
 * them, wherever those are in the network. Until it is empty it only takes more from the side that the first ones came from,
 * and never gives anything back there.
 */
public final class ItemPipeBlockEntity extends BlockEntity implements ItemRouting.Stop<ItemPipeBlockEntity>, ItemNetwork, ProgressSource {
    private static final Direction[] SIDES = Direction.values();
    private static final int NO_SIDE = -1;

    private final ItemPipeType type;
    private final Bandwidth bandwidth;
    private final ItemStackHandler inventory;
    private final IItemHandler[] accesses = new IItemHandler[SIDES.length];
    private final IItemHandler accessWithoutSide = new Access(null);
    /** Takes out what may leave through any of its open sides, to be put somewhere at the other end of the network. */
    private final IItemHandler departures;
    private final SideSwitch[] switches = new SideSwitch[SIDES.length];
    @SuppressWarnings({"unchecked", "rawtypes"})
    private final BlockCapabilityCache<IItemHandler, @Nullable Direction>[] neighbours = new BlockCapabilityCache[SIDES.length];
    private @Nullable Direction cameFrom;
    /** The same half a second ago. Items wait for at least that long. */
    private @Nullable Direction cameFromBefore;
    private static final int ITEMS_PER_STACK = 64;
    private final BitSet filledSlots = new BitSet();
    /** Whether the {@link ItemPipeTicker} looks after it. */
    boolean isTicking;

    public ItemPipeBlockEntity(BlockPos pos, BlockState state) {
        super(GTItemPipes.ENTITY.get(), pos, state);
        type = ((ItemPipeBlock) state.getBlock()).type();
        bandwidth = new Bandwidth(type.slots());
        inventory = new ItemStackHandler(type.slots()) {
            @Override
            protected void onContentsChanged(int slot) {
                filledSlots.set(slot, !getStackInSlot(slot).isEmpty());
                markUnsaved();
                startTicking();
            }
        };
        for (Direction side : SIDES) accesses[side.ordinal()] = new Access(side);
        Arrays.fill(switches, SideSwitch.OPEN);
        departures = new AutomationAccess(inventory, (slot, stack) -> true, this::mayLeave);
    }

    public ItemPipeType type() {
        return type;
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public IItemHandler access(@Nullable Direction side) {
        return side == null ? accessWithoutSide : accesses[side.ordinal()];
    }

    SideSwitch switchOf(Direction side) {
        return switches[side.ordinal()];
    }

    void setSwitch(Direction side, SideSwitch value) {
        switches[side.ordinal()] = value;
        markUnsaved();
    }

    private boolean isConnected(Direction side) {
        return ConnectorBlock.isConnected(getBlockState(), side);
    }

    public boolean isEmpty() {
        return filledSlots.isEmpty();
    }

    private void startTicking() {
        if (!isTicking && !isEmpty() && level instanceof ServerLevel serverLevel) ItemPipeTicker.add(serverLevel, this);
    }

    // Finding the way

    @Override
    public long stepSize() {
        return type.stepSize();
    }

    /** What has passed in this second, if every stack was full. */
    @Override
    public Gauge progress() {
        return new Gauge(bandwidth.used(ItemPipeTicker.timeIn(level)) * ITEMS_PER_STACK, Math.max(1L, type.slots()) * ITEMS_PER_STACK);
    }

    /** Whether another stack may pass in this second. */
    @Override
    public boolean hasCapacity() {
        return bandwidth.isLeft(ItemPipeTicker.timeIn(level));
    }

    @Override
    public void count() {
        bandwidth.use(ItemPipeTicker.timeIn(level));
        markUnsaved();
    }

    /** Pipes whose chunks are not loaded are no way. */
    @Override
    public void forEachConnected(Consumer<ItemPipeBlockEntity> action) {
        for (Direction side : SIDES) {
            if (!isConnected(side)) continue;
            BlockPos pos = worldPosition.relative(side);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipe && pipe.isConnected(side.getOpposite())) {
                action.accept(pipe);
            }
        }
    }

    /** Called twice a second by the {@link ItemPipeTicker} as long as there is something inside. */
    void send() {
        if (cameFrom == cameFromBefore && ItemRouting.send(this, this::isEmpty, stop -> stop.deliver(this)) && cameFrom != null) {
            tellNeighbour(level, worldPosition, cameFrom);
        }
        if (isEmpty()) cameFrom = null;
        cameFromBefore = cameFrom;
        markUnsaved();
    }

    /** Moves one stack from another pipe, or from this one, into a block next to this one. The order of sides is random. */
    private boolean deliver(ItemPipeBlockEntity from) {
        int first = level.random.nextInt(SIDES.length);
        for (int i = 0; i < SIDES.length; i++) if (deliver(from, SIDES[(first + i) % SIDES.length])) return true;
        return false;
    }

    private boolean deliver(ItemPipeBlockEntity from, Direction side) {
        if (!isConnected(side) || switchOf(side).isOutputClosed() || from == this && side == cameFrom) return false;
        BlockPos pos = worldPosition.relative(side);
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ConnectorBlock || feedsBack(state, side.getOpposite())) return false;
        IItemHandler target = neighbour((ServerLevel) level, side);
        if (target == null) return false;
        Rule rule = Rule.ANYTHING;
        // As in the original, filters are the only covers that are asked where items leave the network.
        CoverSide cover = Covers.at(this, side);
        if (cover != null && cover.cover() instanceof ItemFilterCover) {
            Item wanted = cover.stack().get(GTCovers.FILTERED_ITEM);
            if (wanted == null) return false;
            boolean isInverted = cover.design() != 0;
            rule = rule.only(stack -> stack.is(wanted) != isInverted);
        }
        return StackTransfer.move(from.departures, target, rule) > 0;
    }

    // Fetching items through the network

    /** As in the original it is enough that a side is connected. Neither a monkey wrench nor a cover on it keeps anyone from fetching. */
    @Override
    public List<ItemNetwork.Stop> stops() {
        List<ItemNetwork.Stop> stops = new ArrayList<>();
        for (ItemPipeBlockEntity pipe : ItemRouting.byDistance(this)) {
            for (Direction side : SIDES) {
                IItemHandler slots = pipe.source(side);
                if (slots != null) stops.add(new ItemNetwork.Stop(pipe, side, slots));
            }
        }
        return stops;
    }

    private @Nullable IItemHandler source(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        if (!isConnected(side) || !level.isLoaded(pos) || level.getBlockState(pos).getBlock() instanceof ItemPipeBlock) return null;
        return neighbour((ServerLevel) level, side);
    }

    /** Like a stack that is sent, it counts for all pipes that are nearer, whether they are on the way or not. */
    @Override
    public void onRetrieved(ItemNetwork.Stop from) {
        for (ItemPipeBlockEntity pipe : ItemRouting.byDistance(this)) {
            pipe.count();
            if (pipe == from.pipe()) return;
        }
    }

    /** Hoppers and dispensers that point to a pipe want to fill it. */
    private static boolean feedsBack(BlockState state, Direction towardsPipe) {
        if (state.getBlock() instanceof HopperBlock) return state.getValue(HopperBlock.FACING) == towardsPipe;
        return state.getBlock() instanceof DispenserBlock && state.getValue(DispenserBlock.FACING) == towardsPipe;
    }

    /** It is enough if one open side has no cover that keeps the items back. */
    private boolean mayLeave(int slot) {
        for (Direction side : SIDES) {
            if (isConnected(side) && !CoverAccess.items(this, side, access(side)).extractItem(slot, 1, true).isEmpty()) return true;
        }
        return false;
    }

    private @Nullable IItemHandler neighbour(ServerLevel level, Direction side) {
        BlockCapabilityCache<IItemHandler, @Nullable Direction> neighbour = neighbours[side.ordinal()];
        if (neighbour == null) {
            neighbours[side.ordinal()] = neighbour = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level,
                    worldPosition.relative(side), side.getOpposite(), () -> !isRemoved(), () -> {});
        }
        return neighbour.getCapability();
    }

    /** Says that there is new room for items here. */
    static void tellNeighbour(Level level, BlockPos pos, Direction side) {
        BlockPos neighbour = pos.relative(side);
        if (level.isLoaded(neighbour) && level.getBlockEntity(neighbour) instanceof ItemNeighbour listener) {
            listener.onNeighbourItemsChanged(side.getOpposite());
        }
    }

    /** Unlike {@link #setChanged}, this does not bother comparators next to it, which cannot read pipes. */
    private void markUnsaved() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    /** What machines, hoppers and covers can do on a side. Without a side, things can only be taken out. */
    private final class Access implements IItemHandler {
        private final @Nullable Direction side;

        private Access(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack) || !inventory.getStackInSlot(slot).isEmpty()) return stack;
            if (!simulate && isEmpty()) cameFrom = side;
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return side == null || isConnected(side) ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return side != null && !stack.isEmpty() && isConnected(side) && !switchOf(side).isInputClosed()
                    && (isEmpty() || cameFrom == side);
        }
    }

    // Loading and saving

    @Override
    public void onLoad() {
        super.onLoad();
        startTicking();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // They stop getting news about their neighbours now.
        Arrays.fill(neighbours, null);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!isEmpty()) tag.put("inventory", inventory.serializeNBT(registries));
        tag.putByte("came_from", numberOf(cameFrom));
        tag.putByte("came_from_before", numberOf(cameFromBefore));
        tag.putLong("second", bandwidth.second());
        tag.putLong("used", bandwidth.used(bandwidth.second() * Bandwidth.TICKS_PER_SECOND));
        byte inputs = 0;
        byte outputs = 0;
        for (Direction side : SIDES) {
            if (switchOf(side).isInputClosed()) inputs |= (byte) (1 << side.ordinal());
            if (switchOf(side).isOutputClosed()) outputs |= (byte) (1 << side.ordinal());
        }
        tag.putByte("closed_inputs", inputs);
        tag.putByte("closed_outputs", outputs);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag contents = tag.getCompound("inventory");
        // The size is that of the block, whatever was saved.
        contents.putInt("Size", type.slots());
        inventory.deserializeNBT(registries, contents);
        cameFrom = sideOf(tag, "came_from");
        cameFromBefore = sideOf(tag, "came_from_before");
        bandwidth.load(tag.getLong("second"), tag.getLong("used"));
        byte inputs = tag.getByte("closed_inputs");
        byte outputs = tag.getByte("closed_outputs");
        for (Direction side : SIDES) {
            int bit = 1 << side.ordinal();
            switches[side.ordinal()] = new SideSwitch((inputs & bit) != 0, (outputs & bit) != 0);
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) filledSlots.set(slot, !inventory.getStackInSlot(slot).isEmpty());
        startTicking();
    }

    private static byte numberOf(@Nullable Direction side) {
        return (byte) (side == null ? NO_SIDE : side.ordinal());
    }

    private static @Nullable Direction sideOf(CompoundTag tag, String name) {
        int number = tag.contains(name) ? tag.getByte(name) : NO_SIDE;
        return number < 0 || number >= SIDES.length ? null : SIDES[number];
    }
}
