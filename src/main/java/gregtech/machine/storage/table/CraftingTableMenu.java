package gregtech.machine.storage.table;

import gregtech.machine.storage.SlotsMenu;
import gregtech.registry.GTPaper;
import gregtech.registry.GTStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** The top of a crafting table. The last slots are hidden and only tell clients what a blueprint asks for. */
public final class CraftingTableMenu extends AbstractContainerMenu {
    public static final int PLAN = 0;
    private static final int FIRST_OF_GRID = 22;
    public static final int OUTBOX = 31;
    public static final int PARKED = 32;
    public static final int RESULT = 33;
    /** Lets pipes empty the grid. */
    public static final int FLUSH = 34;
    /** Puts what is in the grid away. */
    public static final int TIDY_UP = 35;

    /** Where a player's things go when they are shift-clicked: the plan, the table and the tools. */
    private static final int SHIFT_CLICK_SLOTS = 22;
    private static final int OWN_SLOTS = 36;
    private static final int PLAYER_SLOTS = 36;
    private static final int FIRST_GHOST = OWN_SLOTS + PLAYER_SLOTS;
    private static final int SIZE = 18;
    private static final int PLAYER_INVENTORY_Y = 84;
    private static final int LEFT = 0;
    private static final int RIGHT = 1;

    /** Holds a blueprint or a selector tag, one at a time. */
    private static final class PlanSlot extends SlotItemHandler {
        PlanSlot(IItemHandler items, int x, int y) {
            super(items, TableSlots.PLAN, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return CraftingTableBlockEntity.isPlan(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }
    }

    /** Shows something that cannot be taken. */
    private static class ShownSlot extends Slot {
        ShownSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    /** Never appears on the screen. */
    private static final class HiddenSlot extends ShownSlot {
        HiddenSlot(Container container, int index) {
            super(container, index, 0, 0);
        }

        @Override
        public boolean isActive() {
            return false;
        }
    }

    private final @Nullable CraftingTableBlockEntity table;
    private final boolean isCharging;
    private final SimpleContainer result = new SimpleContainer(1);
    private final SimpleContainer nothing = new SimpleContainer(2);
    private final SimpleContainer ghosts = new SimpleContainer(TableSlots.GRID_SIZE);

    CraftingTableMenu(int id, Inventory playerInventory, CraftingTableBlockEntity table) {
        this(id, playerInventory, table, table.inventory(), table.isCharging());
        showGrid();
    }

    public static CraftingTableMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        return new CraftingTableMenu(id, playerInventory, null, new ItemStackHandler(TableSlots.COUNT), buffer.readBoolean());
    }

    private CraftingTableMenu(int id, Inventory playerInventory, @Nullable CraftingTableBlockEntity table, IItemHandler items, boolean isCharging) {
        super(GTStorage.CRAFTING_TABLE_MENU.get(), id);
        this.table = table;
        this.isCharging = isCharging;
        addSlot(new PlanSlot(items, 135, 28));
        addSquare(items, 0, 4, 16, 7, 8);
        addSquare(items, TableSlots.FIRST_TOOL, 5, 5, 80, 8);
        addSquare(items, TableSlots.FIRST_OF_GRID, 3, TableSlots.GRID_SIZE, 80, 28);
        addSlot(new SlotItemHandler(items, TableSlots.OUTBOX, 153, 28));
        addSlot(new SlotItemHandler(items, TableSlots.PARKED, 153, 64));
        addSlot(new ShownSlot(result, 0, 135, 64));
        addSlot(new ShownSlot(nothing, 0, 153, 46));
        addSlot(new ShownSlot(nothing, 1, 135, 46));
        SlotsMenu.addPlayerInventory(playerInventory, PLAYER_INVENTORY_Y, this::addSlot);
        for (int place = 0; place < TableSlots.GRID_SIZE; place++) addSlot(new HiddenSlot(ghosts, place));
    }

    private void addSquare(IItemHandler items, int first, int columns, int count, int x, int y) {
        for (int slot = 0; slot < count; slot++) {
            addSlot(new SlotItemHandler(items, first + slot, x + slot % columns * SIZE, y + slot / columns * SIZE));
        }
    }

    public boolean isCharging() {
        return isCharging;
    }

    /** The slot that shows a place of the grid. */
    public Slot gridSlot(int place) {
        return slots.get(FIRST_OF_GRID + place);
    }

    /** What should be in a place of the grid that is empty. */
    public ItemStack ghost(int place) {
        return ghosts.getItem(place);
    }

    private void showGrid() {
        result.setItem(0, table.result().copy());
        for (int place = 0; place < TableSlots.GRID_SIZE; place++) ghosts.setItem(place, table.ghost(place).copy());
    }

    @Override
    public void broadcastChanges() {
        if (table != null && !table.isRemoved()) {
            table.refresh(false);
            showGrid();
        }
        super.broadcastChanges();
    }

    /** Only the server knows what these clicks do. It sends all changes back by itself. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot == RESULT || slot == FLUSH || slot == TIDY_UP) {
            boolean isClick = (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) && (button == LEFT || button == RIGHT);
            if (table != null && isClick) press(slot, button == RIGHT, type == ClickType.QUICK_MOVE, player);
            return;
        }
        if (slot == PLAN && type == ClickType.QUICK_MOVE && button == LEFT) {
            // A client cannot tell whether there is something to draw, so it waits.
            if (table == null ? slots.get(PLAN).getItem().is(GTPaper.EMPTY_BLUEPRINT.asItem()) : table.drawBlueprint()) return;
        }
        if (table != null && slot >= FIRST_OF_GRID && slot < FIRST_OF_GRID + TableSlots.GRID_SIZE) table.clearGhost(slot - FIRST_OF_GRID);
        super.clicked(slot, button, type, player);
    }

    private void press(int slot, boolean isRight, boolean isShift, Player player) {
        if (slot == FLUSH) {
            table.flush();
        } else if (slot == TIDY_UP) {
            table.tidyUp();
        } else if (isShift) {
            table.crafting().craftIntoBag(player, isRight);
        } else {
            setCarried(isRight ? table.crafting().craftStack(player, getCarried()) : table.crafting().craftOnce(player, getCarried()));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || index >= RESULT && index < OWN_SLOTS || index >= FIRST_GHOST) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < OWN_SLOTS
                ? moveItemStackTo(stack, OWN_SLOTS, FIRST_GHOST, true)
                : moveItemStackTo(stack, 0, SHIFT_CLICK_SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof ShownSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof ShownSlot);
    }

    @Override
    public boolean stillValid(Player player) {
        return table == null || table.isUsableBy(player);
    }
}
