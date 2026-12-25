package gregtech.machine.extender;

import gregtech.registry.GTExtenders;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A single slot that goes through the items of a form. A click with an item sets the filter to its form. */
public final class FormFilterMenu extends GhostMenu {
    private static final int TICKS_PER_PICTURE = 10;
    private static final int PLAYER_INVENTORY_Y = 84;

    private final FormFilterBlockEntity filter;
    private final Player player;
    private final SimpleContainer example = new SimpleContainer(1);
    private int ticks;

    public FormFilterMenu(int id, Inventory inventory, FormFilterBlockEntity filter) {
        super(GTExtenders.FORM_FILTER_MENU.get(), id, filter);
        this.filter = filter;
        this.player = inventory.player;
        addSlot(new GhostSlot(example, 0, 80, 35));
        addPlayerSlots(inventory, PLAYER_INVENTORY_Y);
    }

    /** Called on the client, which only knows where the filter is. */
    public static FormFilterMenu onClient(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        if (inventory.player.level().getBlockEntity(data.readBlockPos()) instanceof FormFilterBlockEntity filter) return new FormFilterMenu(id, inventory, filter);
        throw new IllegalStateException("The filter is gone");
    }

    @Override
    void clickGhost(int slot, boolean isLeft, ItemStack carried) {
        filter.setTo(carried);
        ticks = 0;
    }

    /** Every tick, on the server only. */
    @Override
    public void broadcastChanges() {
        if (ticks++ % TICKS_PER_PICTURE == 0) example.setItem(0, filter.example(player.getRandom()));
        super.broadcastChanges();
    }
}
