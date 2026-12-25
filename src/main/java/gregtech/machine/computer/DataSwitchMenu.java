package gregtech.machine.computer;

import gregtech.machine.storage.SlotsMenu;
import gregtech.registry.GTComputers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** The slots of a {@link DataSwitchBlock}: four rows of four for sticks, or a single one for a hard drive. */
public final class DataSwitchMenu extends AbstractContainerMenu {
    private static final int COLUMNS = 4;
    private static final int SLOT_SIZE = 18;
    private static final int STICKS_X = 53;
    private static final int STICKS_Y = 8;
    private static final int DRIVE_X = 80;
    private static final int DRIVE_Y = 35;
    private static final int PLAYER_INVENTORY_Y = 84;

    private final DataSwitchBlock.Kind kind;
    private final @Nullable DataSwitchBlockEntity port;

    DataSwitchMenu(int id, Inventory playerInventory, @Nullable DataSwitchBlockEntity port, DataSwitchBlock.Kind kind, IItemHandler items) {
        super(GTComputers.DATA_SWITCH_MENU.get(), id);
        this.kind = kind;
        this.port = port;
        for (int slot = 0; slot < kind.slots(); slot++) {
            int x = kind == DataSwitchBlock.Kind.USB ? STICKS_X + slot % COLUMNS * SLOT_SIZE : DRIVE_X;
            int y = kind == DataSwitchBlock.Kind.USB ? STICKS_Y + slot / COLUMNS * SLOT_SIZE : DRIVE_Y;
            addSlot(new SlotItemHandler(items, slot, x, y));
        }
        SlotsMenu.addPlayerInventory(playerInventory, PLAYER_INVENTORY_Y, this::addSlot);
    }

    /** Clients only show what the server sends. */
    public static DataSwitchMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        DataSwitchBlock.Kind kind = buffer.readEnum(DataSwitchBlock.Kind.class);
        return new DataSwitchMenu(id, playerInventory, null, kind, new ItemStackHandler(kind.slots()) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        });
    }

    public DataSwitchBlock.Kind kind() {
        return kind;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean isInside = index < kind.slots();
        boolean moved = isInside ? moveItemStackTo(stack, kind.slots(), slots.size(), true) : moveItemStackTo(stack, 0, kind.slots(), false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return port == null || Container.stillValidBlockEntity(port, player);
    }
}
