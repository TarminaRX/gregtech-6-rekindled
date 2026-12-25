package gregtech.machine.extender;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The screen of a filter. Its slots only show pictures, so nothing can be put in or taken out. */
abstract class GhostMenu extends AbstractContainerMenu {
    static final int SLOT_SIZE = 18;
    private static final int COLUMNS = 9;
    private static final int LEFT = 8;
    private static final int HOTBAR_OFFSET = 58;

    static final class GhostSlot extends Slot {
        GhostSlot(Container container, int number, int x, int y) {
            super(container, number, x, y);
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

    private final FilterBlockEntity<?> filter;
    private final ContainerLevelAccess access;

    GhostMenu(MenuType<?> type, int id, FilterBlockEntity<?> filter) {
        super(type, id);
        this.filter = filter;
        this.access = ContainerLevelAccess.create(filter.getLevel(), filter.getBlockPos());
    }

    final void addPlayerSlots(Inventory inventory, int y) {
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            boolean isHotbar = slot < COLUMNS;
            addSlot(new Slot(inventory, slot, LEFT + slot % COLUMNS * SLOT_SIZE, y + (isHotbar ? HOTBAR_OFFSET : (slot / COLUMNS - 1) * SLOT_SIZE)));
        }
    }

    /** Called on the server only. */
    abstract void clickGhost(int slot, boolean isLeft, ItemStack carried);

    /** A click with shift on something in the player's inventory. Called on the server only. */
    void clickQuickly(ItemStack stack) {}

    @Override
    public final void clicked(int slot, int button, ClickType type, Player player) {
        boolean isGhost = slot >= 0 && slot < slots.size() && slots.get(slot) instanceof GhostSlot;
        if (!isGhost) {
            if (type != ClickType.QUICK_MOVE) super.clicked(slot, button, type, player);
            else if (slot >= 0 && slot < slots.size() && !player.level().isClientSide) clickQuickly(slots.get(slot).getItem());
        } else if (!player.level().isClientSide && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE)) {
            clickGhost(slot, button == 0, getCarried());
        }
    }

    @Override
    public final boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof GhostSlot);
    }

    @Override
    public final boolean canDragTo(Slot slot) {
        return !(slot instanceof GhostSlot);
    }

    @Override
    public final ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public final boolean stillValid(Player player) {
        return stillValid(access, player, filter.getBlockState().getBlock());
    }
}
