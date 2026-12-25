package gregtech.machine.computer;

import gregtech.machine.CustomNames;
import gregtech.cover.Adjustable;
import gregtech.item.UsbData;
import gregtech.machine.AutomationAccess;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.extender.Neighbour;
import gregtech.registry.GTComputers;
import gregtech.registry.GTDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** The files in a {@link DataSwitchBlock}. Its setting is the number of the one that can be read and written. */
public final class DataSwitchBlockEntity extends BlockEntity implements UsbPort, Adjustable, MenuProvider {
    private final DataSwitchBlock.Kind kind;
    private final ItemStackHandler inventory;
    private final IItemHandler access;
    private int selected;

    public DataSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(GTComputers.DATA_SWITCH_ENTITY.get(), pos, state);
        kind = ((DataSwitchBlock) state.getBlock()).kind();
        inventory = new ItemStackHandler(kind.slots()) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        access = new AutomationAccess(inventory, (slot, stack) -> kind.media().includes(stack, 0), slot -> true);
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public IItemHandler automationAccess(@Nullable Direction side) {
        return access;
    }

    // Data

    @Override
    public @Nullable UsbData readUsb(Direction side, int tier) {
        ItemStack medium = medium();
        if (!kind.media().includes(medium, tier)) return null;
        UsbData data = kind == DataSwitchBlock.Kind.USB ? medium.get(GTDataComponents.USB_DATA.get()) : UsbDrive.of(medium).files().get(selected);
        return data == null || data.tier() > tier ? null : data;
    }

    @Override
    public boolean writeUsb(Direction side, int tier, @Nullable UsbData data) {
        ItemStack medium = medium();
        if (!kind.media().includes(medium, tier)) return false;
        if (kind == DataSwitchBlock.Kind.HDD) UsbDrive.of(medium).with(selected, data).writeTo(medium);
        else if (data == null) medium.remove(GTDataComponents.USB_DATA.get());
        else medium.set(GTDataComponents.USB_DATA.get(), data);
        setChanged();
        return true;
    }

    private ItemStack medium() {
        return inventory.getStackInSlot(kind == DataSwitchBlock.Kind.USB ? selected : 0);
    }

    /** An empty stick deletes what is selected. */
    void copyFrom(ItemStack stick, Direction side) {
        UsbData data = stick.get(GTDataComponents.USB_DATA.get());
        writeUsb(side, data == null ? 0 : data.tier(), data);
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, 1);
    }

    // Selecting

    @Override
    public void adjust(int setting) {
        if (setting == selected || setting < 0 || setting > HIGHEST) return;
        selected = setting;
        setChanged();
        if (level == null || level.isClientSide) return;
        // Machines only look for another recipe if somebody tells them to.
        for (Direction direction : Direction.values()) {
            if (Neighbour.next(level, worldPosition, direction).block() instanceof BasicMachineBlockEntity machine && hasCable(machine)) machine.onRecipeSelectionChanged();
        }
    }

    private static boolean hasCable(BasicMachineBlockEntity machine) {
        for (int slot = 0; slot < machine.inventory().getSlots(); slot++) if (UsbItems.CABLE.includes(machine.inventory().getStackInSlot(slot), 0)) return true;
        return false;
    }

    @Override
    public int setting() {
        return selected;
    }

    // Screen, saving

    void dropContents() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), inventory.getStackInSlot(slot));
        }
    }

    @Override
    public Component getDisplayName() {
        return CustomNames.of(this, getBlockState().getBlock().getName());
    }

    @Override
    public DataSwitchMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new DataSwitchMenu(id, playerInventory, this, kind, inventory);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putInt("selected", selected);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        selected = Math.clamp(tag.getInt("selected"), 0, HIGHEST);
    }
}
