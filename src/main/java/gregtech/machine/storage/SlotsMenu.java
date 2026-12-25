package gregtech.machine.storage;

import gregtech.machine.MachineBlockEntity;
import gregtech.registry.GTStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** Nothing but slots, all of a block or a part of them. */
public final class SlotsMenu extends AbstractContainerMenu {
    /** Where the slots are. The names of the pictures are those of the original. */
    public enum Layout {
        CHEST("54", 54, 9, 8, 18, 139), SAFE("15", 15, 5, 44, 17, 84), DRAWER("36", 36, 9, 8, 8, 84), TRASH("trash", 9, 3, 62, 17, 84);

        private final String picture;
        private final int slots;
        private final int columns;
        private final int x;
        private final int y;
        private final int playerInventoryY;

        Layout(String picture, int slots, int columns, int x, int y, int playerInventoryY) {
            this.picture = picture;
            this.slots = slots;
            this.columns = columns;
            this.x = x;
            this.y = y;
            this.playerInventoryY = playerInventoryY;
        }

        public String picture() {
            return picture;
        }

        public int playerInventoryY() {
            return playerInventoryY;
        }
    }

    /** A block entity that lets players look inside. */
    public interface Host {
        MachineBlockEntity menuOwner();

        /** Whether somebody may go on looking. Asked all the time. */
        boolean isUsableBy(Player player);

        default void onOpened(Player player) {}

        default void onClosed(Player player) {}
    }

    private static final int SLOT_SIZE = 18;
    private static final int PLAYER_INVENTORY_X = 8;
    private static final int HOTBAR_DISTANCE = 58;

    private final Layout layout;
    private final @Nullable Host host;

    /** @param firstSlot where the visible slots start in the inventory */
    public SlotsMenu(int id, Inventory playerInventory, Host host, Layout layout, int firstSlot) {
        this(id, playerInventory, host, host.menuOwner().inventory(), layout, firstSlot);
        host.onOpened(playerInventory.player);
    }

    private SlotsMenu(int id, Inventory playerInventory, @Nullable Host host, IItemHandler items, Layout layout, int firstSlot) {
        super(GTStorage.SLOTS_MENU.get(), id);
        this.host = host;
        this.layout = layout;
        for (int slot = 0; slot < layout.slots; slot++) {
            addSlot(new SlotItemHandler(items, firstSlot + slot,
                    layout.x + slot % layout.columns * SLOT_SIZE, layout.y + slot / layout.columns * SLOT_SIZE));
        }
        addPlayerInventory(playerInventory, layout.playerInventoryY, this::addSlot);
    }

    /** Clients only show what the server sends. They need not know the block. */
    public static SlotsMenu onClient(int id, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        Layout layout = buffer.readEnum(Layout.class);
        return new SlotsMenu(id, playerInventory, null, new ItemStackHandler(layout.slots), layout, 0);
    }

    static void open(Player player, Host host, Layout layout, int firstSlot) {
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return host instanceof ContainerBlockEntity container ? container.getName()
                        : host.menuOwner().getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player user) {
                return new SlotsMenu(id, inventory, host, layout, firstSlot);
            }
        }, buffer -> buffer.writeEnum(layout));
    }

    /** For those outside of this package. */
    public static void openTrash(Player player, Host host) {
        open(player, host, Layout.TRASH, 0);
    }

    /** Opens the 36 slots of a crafting table. */
    public static void openStorage(Player player, Host host, int firstSlot) {
        open(player, host, Layout.DRAWER, firstSlot);
    }

    /** The slots of a player, as every screen has them: the bag, and the hotbar below. */
    public static void addPlayerInventory(Inventory inventory, int y, Consumer<Slot> menu) {
        int columns = Inventory.getSelectionSize();
        for (int slot = columns; slot < Inventory.INVENTORY_SIZE; slot++) {
            menu.accept(new Slot(inventory, slot, PLAYER_INVENTORY_X + slot % columns * SLOT_SIZE, y + (slot / columns - 1) * SLOT_SIZE));
        }
        for (int slot = 0; slot < columns; slot++) {
            menu.accept(new Slot(inventory, slot, PLAYER_INVENTORY_X + slot * SLOT_SIZE, y + HOTBAR_DISTANCE));
        }
    }

    public Layout layout() {
        return layout;
    }

    public boolean isOf(Host other) {
        return host == other;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < layout.slots
                ? moveItemStackTo(stack, layout.slots, slots.size(), true)
                : moveItemStackTo(stack, 0, layout.slots, false);
        if (!moved) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return host == null || host.isUsableBy(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (host != null) host.onClosed(player);
    }
}
