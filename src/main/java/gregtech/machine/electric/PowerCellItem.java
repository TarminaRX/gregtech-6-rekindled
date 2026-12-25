package gregtech.machine.electric;

import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyType;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTPowerItems;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;

/** A power cell or a ZPM in somebody's hands. Energy only ever comes out of it. A new power cell is full, and a new ZPM empty. */
public final class PowerCellItem extends BlockItem implements EnergyItem {
    private final PowerCellType type;

    public PowerCellItem(PowerCellBlock block) {
        super(block, propertiesOf(block.type()));
        type = block.type();
    }

    private static Properties propertiesOf(PowerCellType type) {
        Properties properties = new Properties().stacksTo(type.definition().stackSize());
        return type.isFuel() ? properties.component(GTDataComponents.STORED_ENERGY, type.cell().capacity()) : properties;
    }

    public PowerCellType type() {
        return type;
    }

    /** Which step of its glow it shows. */
    public int charge(ItemStack stack) {
        return type.charge(stored(stack));
    }

    public ItemStack withEnergy(long energy) {
        ItemStack stack = new ItemStack(this);
        store(stack, energy);
        return stack;
    }

    private void store(ItemStack stack, long energy) {
        long rest = Math.min(type.rest(energy), capacity());
        if (rest <= 0 && !type.isFuel()) stack.remove(GTDataComponents.STORED_ENERGY);
        else stack.set(GTDataComponents.STORED_ENERGY, rest);
    }

    /** Full and used ones are single, except for ZPMs. */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        return type.isFuel() && stored(stack) > 0 ? 1 : super.getMaxStackSize(stack);
    }

    /** Like in the original, only those who sneak put it down. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getPlayer() != null && !context.getPlayer().isSecondaryUseActive()) return InteractionResult.PASS;
        return super.place(context);
    }

    @Override
    public boolean holds(EnergyType energyType) {
        return energyType == type.energyType();
    }

    @Override
    public boolean fits(ItemStack stack, EnergyType energyType, long size) {
        return capacity() > 0 && holds(energyType) && stack.getCount() == 1 && type.cell().fits(Math.abs(size));
    }

    @Override
    public boolean canCharge(ItemStack stack, EnergyType energyType, long size) {
        return false;
    }

    @Override
    public long stored(ItemStack stack) {
        return Math.min(capacity(), stack.getOrDefault(GTDataComponents.STORED_ENERGY, 0L));
    }

    @Override
    public long capacity() {
        return type.cell().capacity();
    }

    @Override
    public long insert(ItemStack stack, EnergyType energyType, long size, long packets, boolean simulate) {
        return 0;
    }

    @Override
    public long extract(ItemStack stack, EnergyType energyType, long size, long packets, boolean simulate) {
        if (!fits(stack, energyType, size)) return 0;
        long used = type.cell().given(stored(stack), Math.abs(size), packets);
        if (!simulate && used > 0) store(stack, stored(stack) - used * Math.abs(size));
        return used;
    }

    @Override
    public ItemStack whatIsLeft(ItemStack stack) {
        return type.isFuel() && stored(stack) <= 0 ? new ItemStack(GTPowerItems.empty(type.shape()), stack.getCount()) : stack;
    }

    /** An item cannot turn into another one by itself, so whoever carries it does that. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity carrier, int slot, boolean isSelected) {
        if (level.isClientSide || !(carrier instanceof Player player) || whatIsLeft(stack) == stack) return;
        Inventory inventory = player.getInventory();
        for (int place = 0; place < inventory.getContainerSize(); place++) {
            if (inventory.getItem(place) == stack) inventory.setItem(place, whatIsLeft(stack));
        }
    }
}
