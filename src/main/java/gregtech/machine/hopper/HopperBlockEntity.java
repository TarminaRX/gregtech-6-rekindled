package gregtech.machine.hopper;

import gregtech.machine.CustomNames;
import gregtech.block.anvil.AnvilBlockEntity;
import gregtech.cover.CoverAccess;
import gregtech.machine.AutomationAccess;
import gregtech.machine.basic.ItemNeighbour;
import gregtech.pipe.item.StackTransfer;
import gregtech.pipe.item.StackTransfer.Rule;
import gregtech.registry.GTHoppers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * What both kinds of hoppers have in common: they take from above, give to where they point, and rest in between.
 *
 * <p>After moving something they wait for three ticks. If there was nothing to do they fall asleep, until something changes
 * or a second has passed.
 */
public abstract class HopperBlockEntity extends BlockEntity implements ItemNeighbour, MenuProvider {
    private static final int PAUSE = 3;
    private static final int ASLEEP = -1;
    private static final int TICKS_PER_SECOND = 20;

    /** Its slots, whose size depends on the setting. */
    private final class Slots extends ItemStackHandler {
        private Slots(int size) {
            super(size);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slotLimit();
        }

        @Override
        protected void onContentsChanged(int slot) {
            inventoryChanged = true;
            setChanged();
        }
    }

    private final HopperKind kind;
    private final Slots inventory;
    private final Map<Direction, IItemHandler> accesses = new EnumMap<>(Direction.class);
    private final IItemHandler accessWithoutSide;
    private final Map<Direction, BlockCapabilityCache<IItemHandler, @Nullable Direction>> neighbours = new EnumMap<>(Direction.class);
    private HopperSetting setting;
    private int pause = PAUSE;
    private boolean inventoryChanged;
    private boolean neighbourChanged;

    protected HopperBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        GTHopperBlock block = (GTHopperBlock) state.getBlock();
        kind = block.kind();
        setting = kind.standard();
        inventory = new Slots(block.slots());
        for (Direction side : Direction.values()) accesses.put(side, accessFrom(side));
        accessWithoutSide = accessFrom(null);
    }

    private IItemHandler accessFrom(@Nullable Direction side) {
        return new AutomationAccess(inventory, (slot, stack) -> mayInsert(slot, side), slot -> mayExtract(slot, side));
    }

    /** What pipes and other hoppers may do. */
    protected abstract boolean mayInsert(int slot, @Nullable Direction side);

    protected abstract boolean mayExtract(int slot, @Nullable Direction side);

    protected abstract int slotLimit();

    /** Moves items to where it points, or drops them there. Returns how many. */
    protected abstract int push(Direction front);

    /** Whether items from the ground go into this slot. */
    protected abstract boolean collectsInto(int slot);

    /** Tidies up after its contents have changed. Returns how many items it moved. */
    protected abstract int sort(boolean hasWorked);

    public final ItemStackHandler inventory() {
        return inventory;
    }

    public final IItemHandler access(@Nullable Direction side) {
        return side == null ? accessWithoutSide : accesses.get(side);
    }

    public final HopperSetting setting() {
        return setting;
    }

    final void set(HopperSetting setting) {
        this.setting = setting;
        setChanged();
    }

    protected final Direction front() {
        return getBlockState().getValue(GTHopperBlock.FACING);
    }

    protected final boolean isEmpty() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) if (!inventory.getStackInSlot(slot).isEmpty()) return false;
        return true;
    }

    final void onNeighbourBlockChanged() {
        neighbourChanged = true;
    }

    @Override
    public final void onNeighbourItemsChanged(Direction side) {
        if (pause < 0 && (side == Direction.UP || side == front())) pause = 0;
    }

    final void tick() {
        int moved = 0;
        boolean works = false;
        if (pause > 0) {
            pause--;
        } else if ((pause == 0 || inventoryChanged || neighbourChanged || level.getGameTime() % TICKS_PER_SECOND == 0) && !isPowered()) {
            works = true;
            if (front() != Direction.UP && !isEmpty()) moved += push(front());
            moved += pull();
            pause = moved > 0 ? PAUSE : ASLEEP;
        }
        if (inventoryChanged) moved += sort(works);
        if (moved > 0) tellNeighbours();
        inventoryChanged = false;
        neighbourChanged = false;
    }

    /** Rails with a signal may lead past it. */
    private boolean isPowered() {
        for (Direction side : Direction.values()) {
            BlockPos pos = worldPosition.relative(side);
            if (!(level.getBlockState(pos).getBlock() instanceof BaseRailBlock) && level.getSignal(pos, side) > 0) return true;
        }
        return false;
    }

    private void tellNeighbours() {
        for (Direction side : Direction.values()) {
            BlockPos pos = worldPosition.relative(side);
            if (side != Direction.UP && side != front() && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ItemNeighbour neighbour) {
                neighbour.onNeighbourItemsChanged(side.getOpposite());
            }
        }
    }

    // Above it

    private int pull() {
        BlockPos above = worldPosition.above();
        BlockEntity block = level.getBlockEntity(above);
        boolean isAnvil = block instanceof AnvilBlockEntity;
        IItemHandler source = isAnvil ? null : slotsAt(Direction.UP);
        if (source != null) return StackTransfer.move(source, CoverAccess.items(this, Direction.UP, access(Direction.UP)), Rule.ANYTHING);
        // Something else is up there, or the items lie inside of a wall.
        if (block != null && !isAnvil || level.getBlockState(above).isSolidRender(level, above)) return 0;
        for (int slot = inventory.getSlots() - 1; slot >= 0; slot--) {
            if (!collectsInto(slot) || !inventory.getStackInSlot(slot).isEmpty()) continue;
            return collect(above, slot);
        }
        return 0;
    }

    /** Takes one stack from the ground, however large it is. */
    private int collect(BlockPos pos, int slot) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos), Entity::isAlive)) {
            ItemStack stack = item.getItem().copy();
            if (stack.isEmpty()) continue;
            item.discard();
            inventory.setStackInSlot(slot, stack);
            return stack.getCount();
        }
        return 0;
    }

    /** What has slots on a side: a block, or a cart on a rail. */
    private @Nullable IItemHandler slotsAt(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        if (level.getBlockState(pos).getBlock() instanceof BaseRailBlock) {
            for (Entity entity : level.getEntities((Entity) null, new AABB(pos), Entity::isAlive)) {
                IItemHandler slots = entity.getCapability(Capabilities.ItemHandler.ENTITY_AUTOMATION, side.getOpposite());
                if (slots != null) return slots;
            }
        }
        return neighbours.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, (ServerLevel) level,
                pos, side.getOpposite(), () -> !isRemoved(), () -> {})).getCapability();
    }

    // In front of it

    /** Moves items on once, from one slot. If there is only open space in front, they drop out. */
    protected final int pushOnce(Direction front, IItemHandler from, Rule rule) {
        IItemHandler target = slotsAt(front);
        if (target != null) return StackTransfer.move(from, target, rule);
        BlockPos pos = worldPosition.relative(front);
        BlockState state = level.getBlockState(pos);
        if (!level.isLoaded(pos) || state.getBlock() instanceof BaseRailBlock) return 0;
        boolean isDestroyed = state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA)
                || state.isAir() && pos.getY() <= level.getMinBuildHeight();
        if (!isDestroyed && !state.getCollisionShape(level, pos).isEmpty()) return 0;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            ItemStack offered = StackTransfer.offer(from, slot, rule);
            if (offered.isEmpty()) continue;
            ItemStack dropped = from.extractItem(slot, offered.getCount(), false);
            int count = dropped.getCount();
            if (!isDestroyed) {
                Vec3 center = Vec3.atCenterOf(pos);
                level.addFreshEntity(new ItemEntity(level, center.x, center.y, center.z, dropped, 0, 0, 0));
            }
            return count;
        }
        return 0;
    }

    // Between its slots

    /**
     * Moves as much as possible from one slot to another. As in the original, only what goes into an empty slot is limited by
     * the setting.
     */
    protected final int shift(int from, int to) {
        ItemStack moving = inventory.getStackInSlot(from);
        ItemStack present = inventory.getStackInSlot(to);
        if (moving.isEmpty() || !present.isEmpty() && !ItemStack.isSameItemSameComponents(moving, present)) return 0;
        int room = moving.getMaxStackSize() - present.getCount();
        int count = Math.min(moving.getCount(), Math.min(slotLimit(), room));
        if (count <= 0) return 0;
        inventory.setStackInSlot(to, moving.copyWithCount(present.getCount() + count));
        inventory.setStackInSlot(from, moving.copyWithCount(moving.getCount() - count));
        return count;
    }

    /** A snow golem leaves a snowball with every step, as far as there is room. */
    abstract void addSnowball();

    // Screen

    @Override
    public final Component getDisplayName() {
        return CustomNames.of(this, getBlockState().getBlock().getName());
    }

    @Override
    public final AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new HopperMenu(id, playerInventory, this);
    }

    // Loading and saving

    @Override
    public void setRemoved() {
        super.setRemoved();
        neighbours.clear();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!setting.equals(kind.standard())) components.set(GTHoppers.SETTING, setting);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        setting = components.getOrDefault(GTHoppers.SETTING, kind.standard());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putInt("amount", setting.amount());
        tag.putBoolean("exact", setting.exact());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag contents = tag.getCompound("inventory");
        // The size is that of the block, whatever was saved.
        contents.putInt("Size", inventory.getSlots());
        inventory.deserializeNBT(registries, contents);
        if (tag.contains("amount")) setting = new HopperSetting(tag.getInt("amount"), tag.getBoolean("exact"));
    }
}
