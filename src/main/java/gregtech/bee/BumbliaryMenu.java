package gregtech.bee;

import gregtech.machine.storage.SlotsMenu;
import gregtech.registry.GTBees;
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

/** The inside of a bumbliary. A princess and drones can move in, but it takes a scoop to get them out again. */
public final class BumbliaryMenu extends AbstractContainerMenu {
    private static final int SLOT_SIZE = 18;
    private static final int CENTER_X = 89;
    private static final int TOP = 8;
    private static final int PLAYER_INVENTORY_Y = 84;

    private final class BeeSlot extends SlotItemHandler {
        private BeeSlot(IItemHandler items, int slot, int x, int y) {
            super(items, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (index == layout.royal()) return BeeStacks.is(stack, BeeStage.PRINCESS);
            return index == layout.drone() && BeeStacks.is(stack, BeeStage.DRONE);
        }

        /** Nobody gets a queen out. */
        @Override
        public boolean mayPickup(Player player) {
            if (index == layout.royal() && BeeStacks.is(getItem(), BeeStage.QUEEN)) return false;
            return canTakeBees || !layout.needsScoop(index);
        }

        @Override
        public int getMaxStackSize() {
            return index == layout.royal() ? 1 : super.getMaxStackSize();
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(getMaxStackSize(), stack.getMaxStackSize());
        }
    }

    private final HiveLayout layout;
    private final boolean canTakeBees;
    private final @Nullable BumbliaryBlockEntity bumbliary;

    BumbliaryMenu(int id, Inventory playerInventory, BumbliaryBlockEntity bumbliary, boolean canTakeBees) {
        this(id, playerInventory, bumbliary, bumbliary.inventory(), bumbliary.layout(), canTakeBees);
    }

    private BumbliaryMenu(int id, Inventory playerInventory, @Nullable BumbliaryBlockEntity bumbliary, IItemHandler items, HiveLayout layout, boolean canTakeBees) {
        super(GTBees.BUMBLIARY_MENU.get(), id);
        this.bumbliary = bumbliary;
        this.layout = layout;
        this.canTakeBees = canTakeBees;
        int left = CENTER_X - layout.columns() * SLOT_SIZE / 2;
        for (int slot = 0; slot < layout.slots(); slot++) {
            addSlot(new BeeSlot(items, slot, left + slot % layout.columns() * SLOT_SIZE, TOP + slot / layout.columns() * SLOT_SIZE));
        }
        SlotsMenu.addPlayerInventory(playerInventory, PLAYER_INVENTORY_Y, this::addSlot);
    }

    /** Clients only show what the server sends. */
    public static BumbliaryMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        HiveLayout layout = buffer.readBoolean() ? HiveLayout.ADVANCED : HiveLayout.SIMPLE;
        return new BumbliaryMenu(id, playerInventory, null, new ItemStackHandler(layout.slots()), layout, buffer.readBoolean());
    }

    public HiveLayout layout() {
        return layout;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < layout.slots()
                ? moveItemStackTo(stack, layout.slots(), slots.size(), true)
                : moveItemStackTo(stack, 0, layout.slots(), false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return bumbliary == null || Container.stillValidBlockEntity(bumbliary, player);
    }
}
