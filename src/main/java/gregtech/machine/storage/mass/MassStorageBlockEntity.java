package gregtech.machine.storage.mass;

import gregtech.logistics.LogisticsStorage;
import gregtech.logistics.SemiFiltered;
import gregtech.machine.storage.ConnectedInventory;
import gregtech.registry.GTMassStorage;
import gregtech.registry.GTTools;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

import static gregtech.machine.storage.mass.MassStorageContents.EMITS_OVERFLOW;
import static gregtech.machine.storage.mass.MassStorageContents.FILLS_BELOW;
import static gregtech.machine.storage.mass.MassStorageContents.FORGETS_KIND;
import static gregtech.machine.storage.mass.MassStorageContents.TAPED;

/** The items of a mass storage, and how they get in and out. */
public final class MassStorageBlockEntity extends BlockEntity implements LogisticsStorage, SemiFiltered, ConnectedInventory {
    private static final String CONTENTS_TAG = "contents";
    /** Room for what goes on to the inventory below. */
    private static final int OVERFLOW = 256;
    private static final int TICKS_BETWEEN_LOOKS = 100;
    private static final int STACK = 64;
    /** A broken block does not flood the world with more than this. The rest is gone, as in the original. */
    private static final int MOST_STACKS_DROPPED = 512;
    private static final int STACKS_PER_HIT = 128;
    private static final int LARGE_CHANGE = 64;
    private static final int TICKS_FOR_LARGE_CHANGES = 5;
    private static final int TICKS_FOR_SMALL_CHANGES = 20;
    private static final long EMPTYING_EFFORT = 2000;
    private static final long UNTAPING_EFFORT = 1000;
    private static final long TAKING_EFFORT = 10;
    static final int LEAST_TAPE = 100;

    private ItemStack kind = ItemStack.EMPTY;
    private int amount;
    private long partialUnits;
    private int settings;

    private boolean changed = true;
    private int ticks;
    private int shownAmount = -1;

    public MassStorageBlockEntity(BlockPos pos, BlockState state) {
        super(GTMassStorage.MASS_STORAGE_ENTITY.get(), pos, state);
    }

    public MassStorageBlock block() {
        return (MassStorageBlock) getBlockState().getBlock();
    }

    /** One of the stored items, or empty if it takes anything. */
    public ItemStack storedKind() {
        return kind;
    }

    public int amount() {
        return amount;
    }

    long partialUnits() {
        return partialUnits;
    }

    boolean isTaped() {
        return has(TAPED);
    }

    boolean has(int setting) {
        return (settings & setting) != 0;
    }

    private int space() {
        return has(EMITS_OVERFLOW) ? block().capacity() + OVERFLOW : block().capacity();
    }

    // Putting in and taking out

    /** What pipes, hoppers and other mods use. All sides are alike, but nothing comes back in from below. */
    public IItemHandler itemAccess(@Nullable Direction side) {
        return new MassStorageSlots(this, side);
    }

    boolean accepts(ItemStack stack) {
        if (stack.isEmpty() || isTaped()) return false;
        return kind.isEmpty() || amount < space() && (ItemStack.isSameItemSameComponents(kind, stack) || partialUnitsIn(stack) > 0);
    }

    /** Pieces only get in while less than one item is waiting to be completed. */
    private long partialUnitsIn(ItemStack stack) {
        return partialUnits < PartialUnits.perItem(kind) ? PartialUnits.added(kind, stack) : 0;
    }

    /** @return how many of the stack go in. The stack itself stays as it is */
    public int insert(ItemStack stack, boolean simulate) {
        if (!accepts(stack)) return 0;
        boolean isSame = kind.isEmpty() || ItemStack.isSameItemSameComponents(kind, stack);
        int fits = isSame ? Math.min(stack.getCount(), space() - amount) : stack.getCount();
        if (simulate || fits <= 0) return Math.max(0, fits);
        if (isSame) {
            if (kind.isEmpty()) setKind(stack.copyWithCount(1));
            amount += fits;
        } else {
            partialUnits += partialUnitsIn(stack) * fits;
            completeItems();
        }
        onChanged();
        if (has(EMITS_OVERFLOW)) emitOverflow();
        return fits;
    }

    /** @return the items taken, at most one stack */
    ItemStack extract(int wanted, boolean simulate) {
        int taken = Math.min(Math.min(wanted, kind.getMaxStackSize()), amount);
        if (isTaped() || taken <= 0) return ItemStack.EMPTY;
        ItemStack stack = kind.copyWithCount(taken);
        if (!simulate) remove(taken);
        return stack;
    }

    // Next to a crafting table

    @Override
    public long countConnected(ItemStack wanted, long limit) {
        return !isTaped() && ItemStack.isSameItemSameComponents(kind, wanted) ? Math.min(amount, limit) : 0;
    }

    @Override
    public void takeConnected(ItemStack wanted) {
        if (countConnected(wanted, 1) == 0) throw new IllegalStateException("There is no " + wanted + " to take");
        remove(1);
    }

    @Override
    public ItemStack addConnected(ItemStack stack) {
        // One that is empty but remembers its kind counts as well.
        if (kind.isEmpty()) return stack;
        return stack.copyWithCount(stack.getCount() - insert(stack, false));
    }

    private void remove(int count) {
        amount -= count;
        forgetKindIfEmpty();
        onChanged();
    }

    private void forgetKindIfEmpty() {
        if (amount <= 0 && has(FORGETS_KIND) && partialUnits <= 0) setKind(ItemStack.EMPTY);
    }

    private void setKind(ItemStack kind) {
        this.kind = kind;
        shownAmount = -1;
    }

    /** Makes whole items out of the pieces. */
    private void completeItems() {
        long perItem = PartialUnits.perItem(kind);
        if (partialUnits <= 0 || perItem <= 0 || amount >= space()) return;
        long complete = Math.min(partialUnits / perItem, space() - amount);
        if (complete <= 0) return;
        partialUnits -= complete * perItem;
        amount += (int) complete;
        onChanged();
    }

    private void onChanged() {
        changed = true;
        setChanged();
    }

    // Working by itself

    void tick() {
        ticks++;
        if (!isTaped()) work();
        changed = false;
        if (isWorthShowing()) show();
    }

    private void work() {
        boolean hasMoved = false;
        if ((changed || ticks % TICKS_BETWEEN_LOOKS == 0) && !kind.isEmpty()) {
            if (has(FILLS_BELOW) && amount > 0) hasMoved = moveDown(STACK) > 0;
            else if (has(EMITS_OVERFLOW)) emitOverflow();
        }
        // A storage above may be waiting for room in this one.
        if ((changed || hasMoved) && level.getBlockEntity(worldPosition.above()) instanceof MassStorageBlockEntity above) above.changed = true;
    }

    private void emitOverflow() {
        while (amount > block().capacity() && moveDown(Math.min(STACK, amount - block().capacity())) > 0) {
            // Everything happens in the condition.
        }
    }

    /** Moves up to one stack into one slot of the inventory below. */
    private int moveDown(int most) {
        IItemHandler from = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition, Direction.DOWN);
        IItemHandler to = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.below(), Direction.UP);
        if (from == null || to == null) return 0;
        ItemStack offered = from.extractItem(MassStorageSlots.CONTENT, most, true);
        for (int slot = 0; slot < to.getSlots() && !offered.isEmpty(); slot++) {
            int fits = offered.getCount() - to.insertItem(slot, offered.copy(), true).getCount();
            if (fits <= 0) continue;
            ItemStack rest = to.insertItem(slot, from.extractItem(MassStorageSlots.CONTENT, fits, false), false);
            if (!rest.isEmpty()) giveBack(rest);
            return fits - rest.getCount();
        }
        return 0;
    }

    /** Whoever promises to take something and then does not, gets nothing. */
    private void giveBack(ItemStack stack) {
        if (kind.isEmpty()) setKind(stack.copyWithCount(1));
        amount += stack.getCount();
    }

    // Clicks and tools

    void click(Player player, FrontArea area) {
        completeItems();
        ItemStack held = player.getMainHandItem();
        if (!kind.isEmpty() && area.amount() > 0) {
            int wanted = Math.min(area.amount(), amount);
            if (wanted > 0) {
                for (int left = wanted; left > 0; ) {
                    ItemStack stack = kind.copyWithCount(Math.min(left, kind.getMaxStackSize()));
                    left -= stack.getCount();
                    placeInFront(stack);
                }
                amount -= wanted;
                onChanged();
                playCollect();
            }
        } else if (!held.isEmpty()) {
            if (insertFrom(held)) playCollect();
        } else if (area == FrontArea.ITEM && !kind.isEmpty()) {
            insertEverythingFrom(player.getInventory());
        }
        forgetKindIfEmpty();
        completeItems();
    }

    /** @return whether any got in */
    private boolean insertFrom(ItemStack stack) {
        int inserted = insert(stack, false);
        stack.shrink(inserted);
        return inserted > 0;
    }

    private void insertEverythingFrom(Inventory inventory) {
        boolean hasMoved = false;
        for (ItemStack stack : inventory.items) if (accepts(stack)) hasMoved |= insertFrom(stack);
        inventory.setChanged();
        if (hasMoved) playCollect();
    }

    private void playCollect() {
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2F, 1);
    }

    /** They lie still, so that they do not have to be searched for. */
    private void placeInFront(ItemStack stack) {
        Vec3 center = Vec3.atCenterOf(worldPosition.relative(getBlockState().getValue(MassStorageBlock.FACING)));
        level.addFreshEntity(new ItemEntity(level, center.x, center.y, center.z, stack, 0, 0, 0));
    }

    long useTool(ToolProperties tool, UseOnContext context) {
        // There are no pincers and scissors yet. They work as soon as something is in their tag.
        if (context.getItemInHand().is(GTTools.usableAs("pincers"))) return takePieces(context.getPlayer());
        if (tool == ToolTypes.SOFT_HAMMER) return isTaped() ? 0 : empty();
        if (tool == ToolTypes.KNIFE || context.getItemInHand().is(GTTools.usableAs("scissors"))) {
            if (!isTaped()) return 0;
            change(TAPED);
            return UNTAPING_EFFORT;
        }
        if (tool == ToolTypes.WIRE_CUTTER) {
            change(EMITS_OVERFLOW);
            tellOverflow(context);
        } else if (tool == ToolTypes.SCREWDRIVER) {
            change(FORGETS_KIND);
            forgetKindIfEmpty();
            tellFilter(context);
        } else if (tool == ToolTypes.MONKEY_WRENCH) {
            change(FILLS_BELOW);
            tellFilling(context);
        } else if (tool == ToolTypes.MAGNIFYING_GLASS) {
            if (kind.isEmpty()) ToolTarget.tell(context, "mass_storage.empty");
            else ToolTarget.tell(context, "mass_storage.contains", amount, kind.getHoverName());
            tellFilling(context);
            tellFilter(context);
            tellOverflow(context);
            if (isTaped()) ToolTarget.tell(context, "mass_storage.taped");
            return ToolTarget.LOOKING;
        } else {
            return 0;
        }
        return Hammerable.NORMAL_EFFORT;
    }

    private void tellFilling(UseOnContext context) {
        ToolTarget.tell(context, has(FILLS_BELOW) ? "mass_storage.fills_below" : "mass_storage.fills_nothing");
    }

    private void tellFilter(UseOnContext context) {
        ToolTarget.tell(context, has(FORGETS_KIND) ? "mass_storage.filter_resets" : "mass_storage.filter_stays");
    }

    private void tellOverflow(UseOnContext context) {
        ToolTarget.tell(context, has(EMITS_OVERFLOW) ? "mass_storage.emits_overflow" : "mass_storage.keeps_overflow");
    }

    private void change(int setting) {
        settings ^= setting;
        shownAmount = -1;
        onChanged();
        showTape();
    }

    /** Only gives the pieces that are not a whole item. The original means to fetch items as well, but looks in the wrong slot. */
    private long takePieces(@Nullable Player player) {
        if (isTaped()) return 0;
        ItemStack pieces = PartialUnits.stackOf(kind, partialUnits);
        if (partialUnits <= 0 || player == null) return ToolTarget.LOOKING;
        partialUnits = 0;
        if (!player.getInventory().add(pieces)) placeInFront(pieces);
        onChanged();
        playCollect();
        return TAKING_EFFORT;
    }

    /** Knocks out many stacks at once, and in the end the kind of item it takes. */
    private long empty() {
        if (kind.isEmpty()) return 0;
        int stack = kind.getMaxStackSize();
        for (int i = 0; i < STACKS_PER_HIT && amount > stack; i++) {
            placeInFront(kind.copyWithCount(stack));
            amount -= stack;
        }
        dropPieces();
        if (amount <= stack) {
            if (amount > 0) placeInFront(kind.copyWithCount(amount));
            amount = 0;
            setKind(ItemStack.EMPTY);
        }
        onChanged();
        return EMPTYING_EFFORT;
    }

    /**
     * Tape keeps the items in when the block is broken.
     *
     * @param available how much tape there is
     * @return how much of it was used, or 0 if there is nothing to do or not enough
     */
    long tape(long available, UseOnContext context) {
        if (isTaped() || kind.isEmpty()) return 0;
        if (amount > available) {
            ToolTarget.tell(context, "mass_storage.too_little_tape");
            return 0;
        }
        change(TAPED);
        return Math.max(LEAST_TAPE, amount);
    }

    // Breaking

    void destroyItems() {
        if (isTaped()) return;
        amount = 0;
        setKind(kind.isEmpty() || partialUnits > 0 ? kind : ItemStack.EMPTY);
    }

    void dropItems() {
        dropPieces();
        if (isTaped()) return;
        int stack = Math.max(1, kind.getMaxStackSize());
        for (int left = (int) Math.min(amount, (long) MOST_STACKS_DROPPED * stack); left > 0; left -= stack) {
            drop(kind.copyWithCount(Math.min(left, stack)));
        }
        amount = 0;
        setKind(ItemStack.EMPTY);
    }

    private void dropPieces() {
        drop(PartialUnits.stackOf(kind, partialUnits));
        partialUnits = 0;
    }

    private void drop(ItemStack stack) {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
    }

    // Logistics

    @Override
    public boolean connectsToLogistics(Direction side) {
        return block().kind() == MassStorageBlock.Kind.LOGISTICS;
    }

    /** It knows more than one item that fits, because it also takes pieces. So the network has to try. */
    @Override
    public Priority itemPriority() {
        if (block().kind() != MassStorageBlock.Kind.LOGISTICS) return Priority.DISABLED;
        return kind.isEmpty() ? Priority.GENERIC : Priority.SEMI_FILTERED;
    }

    /**
     * Its own kind and all pieces of it, for every mass storage. As in the original, it does not matter whether they still fit.
     */
    @Override
    public @Nullable Predicate<ItemStack> logisticsFilter(@Nullable Direction side) {
        if (kind.isEmpty()) return null;
        ItemStack preferred = kind;
        return stack -> ItemStack.isSameItem(preferred, stack) || PartialUnits.added(preferred, stack) > 0;
    }

    // Saving and showing

    public MassStorageContents contents() {
        return new MassStorageContents(kind, amount, partialUnits, settings);
    }

    void setContents(MassStorageContents contents) {
        kind = contents.kind().copy();
        amount = contents.amount();
        partialUnits = contents.partialUnits();
        settings = contents.settings();
        shownAmount = -1;
        changed = true;
    }

    /** Large changes show sooner than small ones. */
    private boolean isWorthShowing() {
        if (shownAmount == amount) return false;
        if (shownAmount < 0) return true;
        return ticks % (Math.abs(amount - shownAmount) > LARGE_CHANGE ? TICKS_FOR_LARGE_CHANGES : TICKS_FOR_SMALL_CHANGES) == 0;
    }

    private void show() {
        shownAmount = amount;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void showTape() {
        BlockState state = getBlockState().setValue(MassStorageBlock.TAPED, isTaped());
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_ALL);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        write(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(CONTENTS_TAG, MassStorageContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents()).getOrThrow());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        setContents(MassStorageContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(CONTENTS_TAG))
                .result().orElse(MassStorageContents.EMPTY));
    }

    /** Without tape only the settings stay with the item. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        MassStorageContents kept = isTaped() ? new MassStorageContents(kind, amount, 0, settings) : new MassStorageContents(ItemStack.EMPTY, 0, 0, settings);
        if (!kept.equals(MassStorageContents.EMPTY)) components.set(GTMassStorage.CONTENTS, kept);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        setContents(components.getOrDefault(GTMassStorage.CONTENTS, MassStorageContents.EMPTY));
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(CONTENTS_TAG);
    }
}
