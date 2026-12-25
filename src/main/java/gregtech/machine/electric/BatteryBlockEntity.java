package gregtech.machine.electric;

import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers how much is in a battery while it stands somewhere. */
public final class BatteryBlockEntity extends BlockEntity {
    private long stored;

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        super(GTElectric.BATTERY_ENTITY.get(), pos, state);
    }

    public long stored() {
        return stored;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = tag.getLong("energy");
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // Empty ones stack with new ones. New power cells are full, so those have to say that they are not.
        if (stored > 0 || getBlockState().getBlock() instanceof PowerCellBlock cell && cell.type().isFuel()) components.set(GTDataComponents.STORED_ENERGY, stored);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        stored = components.getOrDefault(GTDataComponents.STORED_ENERGY, 0L);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
    }
}
