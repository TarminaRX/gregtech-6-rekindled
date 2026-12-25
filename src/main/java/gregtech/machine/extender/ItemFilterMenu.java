package gregtech.machine.extender;

import gregtech.fluid.FluidContainers;
import gregtech.fluid.MaterialFluids;
import gregtech.item.FluidDisplayItem;
import gregtech.material.Material;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.GTExtenders;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** The 54 samples of a filter. A left click sets or clears one, and a right click on one makes it less strict. */
public final class ItemFilterMenu extends GhostMenu {
    private static final int COLUMNS = 9;
    private static final int PLAYER_INVENTORY_Y = 139;
    private static final int ROOM_TEMPERATURE = 293;

    private final ItemFilterBlockEntity filter;
    private final SimpleContainer samples;

    public ItemFilterMenu(int id, Inventory inventory, ItemFilterBlockEntity filter) {
        super(GTExtenders.ITEM_FILTER_MENU.get(), id, filter);
        this.filter = filter;
        this.samples = new SimpleContainer(filter.settings().slots().toArray(ItemStack[]::new));
        for (int slot = 0; slot < ItemFilterSettings.SLOTS; slot++) {
            addSlot(new GhostSlot(samples, slot, 8 + slot % COLUMNS * SLOT_SIZE, 18 + slot / COLUMNS * SLOT_SIZE));
        }
        addPlayerSlots(inventory, PLAYER_INVENTORY_Y);
    }

    /** Called on the client, which only knows where the filter is. */
    public static ItemFilterMenu onClient(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        if (inventory.player.level().getBlockEntity(data.readBlockPos()) instanceof ItemFilterBlockEntity filter) return new ItemFilterMenu(id, inventory, filter);
        throw new IllegalStateException("The filter is gone");
    }

    private void set(int slot, ItemStack sample) {
        samples.setItem(slot, sample);
        filter.setSlots(samples.getItems());
    }

    @Override
    void clickGhost(int slot, boolean isLeft, ItemStack carried) {
        if (!carried.isEmpty()) {
            ItemStack sample = filter.modes().relaysItems() ? carried.copyWithCount(1) : display(fluidOf(carried, true));
            if (!sample.isEmpty()) set(slot, sample);
        } else if (isLeft) {
            set(slot, ItemStack.EMPTY);
        } else {
            relax(slot, samples.getItem(slot));
        }
    }

    /** A container becomes its fluid, and anything else loses its data. */
    private void relax(int slot, ItemStack sample) {
        if (sample.isEmpty() || !FluidDisplayItem.fluidIn(sample).isEmpty()) return;
        FluidStack fluid = filter.modes().relaysFluids() ? fluidOf(sample, false) : FluidStack.EMPTY;
        set(slot, fluid.isEmpty() ? new ItemStack(sample.getItem()) : display(fluid));
    }

    @Override
    void clickQuickly(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack sample;
        if (filter.modes().relaysItems()) {
            if (filter.allows(stack) != filter.isInverted()) return;
            sample = stack.copyWithCount(1);
        } else {
            FluidStack fluid = fluidOf(stack, false);
            if (fluid.isEmpty() || filter.allows(fluid) != filter.isInverted()) return;
            sample = display(fluid);
        }
        for (int slot = 0; slot < ItemFilterSettings.SLOTS; slot++) {
            if (!samples.getItem(slot).isEmpty()) continue;
            set(slot, sample);
            return;
        }
    }

    private static ItemStack display(FluidStack fluid) {
        return fluid.isEmpty() ? ItemStack.EMPTY : FluidDisplayItem.of(new FluidStack(fluid.getFluid(), FluidType.BUCKET_VOLUME));
    }

    /** @param looksAtMaterial whether an item of something that is a fluid at room temperature stands for it, such as mercury */
    private static FluidStack fluidOf(ItemStack stack, boolean looksAtMaterial) {
        FluidStack content = FluidContainers.contentsOf(stack);
        if (!content.isEmpty() || !looksAtMaterial) return content;
        return MaterialItemLookup.contentOf(stack).map(item -> atRoomTemperature(item.material())).orElse(FluidStack.EMPTY);
    }

    private static FluidStack atRoomTemperature(Material material) {
        MatterState state = ROOM_TEMPERATURE >= material.boilingPoint() ? MatterState.GAS : ROOM_TEMPERATURE >= material.meltingPoint() ? MatterState.LIQUID : MatterState.SOLID;
        return MaterialFluids.stack(material, state, MaterialUnits.UNIT, Rounding.UP);
    }
}
