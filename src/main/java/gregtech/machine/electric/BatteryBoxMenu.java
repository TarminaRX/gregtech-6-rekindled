package gregtech.machine.electric;

import gregtech.registry.GTElectric;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/** The slots of a battery box, a crystal charger or a decharger, a square of them. As in the original, there is nothing else to see. */
public final class BatteryBoxMenu extends AbstractContainerMenu {
    private static final int SLOT_SIZE = 18;
    private static final int CENTER_X = 88;
    private static final int CENTER_Y = 43;
    private static final int PLAYER_INVENTORY_Y = 84;

    private final BatteryBoxBlockEntity box;
    private final ContainerLevelAccess access;
    private final int batterySlots;

    public BatteryBoxMenu(int id, Inventory playerInventory, BatteryBoxBlockEntity box) {
        super(GTElectric.BATTERY_BOX_MENU.get(), id);
        this.box = box;
        this.access = ContainerLevelAccess.create(box.getLevel(), box.getBlockPos());
        this.batterySlots = box.inventory().getSlots();
        int width = (int) Math.sqrt(batterySlots);
        for (int slot = 0; slot < batterySlots; slot++) {
            // Slots count from the inner corner of their frame, which is a pixel wide.
            addSlot(new SlotItemHandler(box.inventory(), slot,
                    CENTER_X + 1 + (slot % width) * SLOT_SIZE - width * SLOT_SIZE / 2,
                    CENTER_Y + 1 + (slot / width) * SLOT_SIZE - width * SLOT_SIZE / 2) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return ((BatteryBoxBlock) box.getBlockState().getBlock()).takes(stack) && super.mayPlace(stack);
                }
            });
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            boolean isHotbar = slot < Inventory.getSelectionSize();
            int row = slot / Inventory.getSelectionSize();
            addSlot(new Slot(playerInventory, slot, 8 + slot % Inventory.getSelectionSize() * SLOT_SIZE,
                    PLAYER_INVENTORY_Y + (isHotbar ? 58 : (row - 1) * SLOT_SIZE)));
        }
    }

    /** Called on the client, which only knows where the box is. */
    public static BatteryBoxMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf data) {
        if (!(playerInventory.player.level().getBlockEntity(data.readBlockPos()) instanceof BatteryBoxBlockEntity box)) {
            throw new IllegalStateException("The battery box is gone");
        }
        return new BatteryBoxMenu(id, playerInventory, box);
    }

    /** 1, 4 or 16. */
    public int batterySlots() {
        return batterySlots;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < batterySlots
                ? moveItemStackTo(stack, batterySlots, slots.size(), true)
                : moveItemStackTo(stack, 0, batterySlots, false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, box.getBlockState().getBlock());
    }
}
