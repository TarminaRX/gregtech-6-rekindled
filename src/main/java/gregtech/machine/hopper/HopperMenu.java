package gregtech.machine.hopper;

import gregtech.registry.GTHoppers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/** The slots of a hopper, from 1 to 36 of them, and nothing else. */
public final class HopperMenu extends AbstractContainerMenu {
    private static final int SLOT_SIZE = 18;
    private static final int CENTER_X = 89;
    private static final int CENTER_Y = 44;
    private static final int PLAYER_INVENTORY_Y = 84;

    private final HopperBlockEntity hopper;
    private final ContainerLevelAccess access;
    private final int hopperSlots;

    public HopperMenu(int id, Inventory playerInventory, HopperBlockEntity hopper) {
        super(GTHoppers.MENU.get(), id);
        this.hopper = hopper;
        this.access = ContainerLevelAccess.create(hopper.getLevel(), hopper.getBlockPos());
        this.hopperSlots = hopper.inventory().getSlots();
        int columns = columnsFor(hopperSlots);
        int rows = Math.ceilDiv(hopperSlots, columns);
        for (int slot = 0; slot < hopperSlots; slot++) {
            addSlot(new SlotItemHandler(hopper.inventory(), slot,
                    CENTER_X - columns * SLOT_SIZE / 2 + slot % columns * SLOT_SIZE,
                    CENTER_Y - rows * SLOT_SIZE / 2 + slot / columns * SLOT_SIZE));
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            boolean isHotbar = slot < Inventory.getSelectionSize();
            int row = slot / Inventory.getSelectionSize();
            addSlot(new Slot(playerInventory, slot, 8 + slot % Inventory.getSelectionSize() * SLOT_SIZE,
                    PLAYER_INVENTORY_Y + (isHotbar ? 58 : (row - 1) * SLOT_SIZE)));
        }
    }

    /** They are in one, two, three or four rows, as on the pictures of the original. */
    static int columnsFor(int slots) {
        return switch (slots) {
            case 1, 2, 3, 5, 7 -> slots;
            case 4, 6, 8, 12, 14, 18 -> slots / 2;
            case 9, 15, 27 -> slots / 3;
            case 16, 36 -> slots / 4;
            default -> throw new IllegalArgumentException("There is no screen with " + slots + " slots");
        };
    }

    /** Called on the client, which only knows where the hopper is. */
    public static HopperMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf data) {
        if (!(playerInventory.player.level().getBlockEntity(data.readBlockPos()) instanceof HopperBlockEntity hopper)) {
            throw new IllegalStateException("The hopper is gone");
        }
        return new HopperMenu(id, playerInventory, hopper);
    }

    public int hopperSlots() {
        return hopperSlots;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < hopperSlots
                ? moveItemStackTo(stack, hopperSlots, slots.size(), true)
                : moveItemStackTo(stack, 0, hopperSlots, false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, hopper.getBlockState().getBlock());
    }
}
