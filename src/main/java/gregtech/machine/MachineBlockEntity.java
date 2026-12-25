package gregtech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** A machine with slots. */
public abstract class MachineBlockEntity extends BlockEntity {
    private final MachineInventory inventory;

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int inputSlots, int outputSlots) {
        this(type, pos, state, inputSlots, outputSlots, false, Item.ABSOLUTE_MAX_STACK_SIZE);
    }

    /** @param hasPlanSlot see {@link MachineInventory#hasPlanSlot} */
    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int inputSlots, int outputSlots, boolean hasPlanSlot) {
        this(type, pos, state, inputSlots, outputSlots, hasPlanSlot, Item.ABSOLUTE_MAX_STACK_SIZE);
    }

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int inputSlots, int outputSlots, int slotLimit) {
        this(type, pos, state, inputSlots, outputSlots, false, slotLimit);
    }

    private MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int inputSlots, int outputSlots, boolean hasPlanSlot, int slotLimit) {
        super(type, pos, state);
        this.inventory = new MachineInventory(inputSlots, outputSlots, hasPlanSlot, slotLimit, this::onInventoryChanged);
    }

    public final MachineInventory inventory() {
        return inventory;
    }

    /** What pipes and hoppers can use on a side, or null if nothing. No side means access without a direction. */
    public abstract @Nullable IItemHandler automationAccess(@Nullable Direction side);

    protected void onInventoryChanged() {
        setChanged();
    }

    protected final Direction facing() {
        return getBlockState().getValue(MachineBlock.FACING);
    }

    final void dropContents() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    inventory.getStackInSlot(slot));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
    }
}
