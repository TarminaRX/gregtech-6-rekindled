package gregtech.machine.electric;

import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyType;
import gregtech.registry.GTDataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;

/** A battery in somebody's hands. It keeps its charge, and only empty ones stack. */
public final class BatteryItem extends BlockItem implements EnergyItem {
    private final BatteryType type;

    public BatteryItem(BatteryBlock block) {
        super(block, new Properties().stacksTo(block.type().definition().stackSize()));
        type = block.type();
    }

    public BatteryType type() {
        return type;
    }

    /** Which step of its bar a battery shows. */
    public int charge(ItemStack stack) {
        return type.look().charge(stored(stack), capacity());
    }

    /** A battery of this kind with that much in it. */
    public ItemStack withEnergy(long energy) {
        ItemStack stack = new ItemStack(this);
        store(stack, energy);
        return stack;
    }

    private void store(ItemStack stack, long energy) {
        if (energy <= 0) stack.remove(GTDataComponents.STORED_ENERGY);
        else stack.set(GTDataComponents.STORED_ENERGY, Math.min(energy, capacity()));
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return stored(stack) > 0 ? 1 : super.getMaxStackSize(stack);
    }

    /** Like in the original, only those who sneak put it down. Otherwise it would leave the hand all the time. */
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
        return holds(energyType) && stack.getCount() == 1 && type.cell().fits(Math.abs(size));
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
        if (!fits(stack, energyType, size)) return 0;
        long used = type.cell().accepted(stored(stack), Math.abs(size), packets);
        if (!simulate && used > 0) store(stack, stored(stack) + used * Math.abs(size));
        return used;
    }

    @Override
    public long extract(ItemStack stack, EnergyType energyType, long size, long packets, boolean simulate) {
        if (!fits(stack, energyType, size)) return 0;
        long used = type.cell().given(stored(stack), Math.abs(size), packets);
        if (!simulate && used > 0) store(stack, stored(stack) - used * Math.abs(size));
        return used;
    }
}
