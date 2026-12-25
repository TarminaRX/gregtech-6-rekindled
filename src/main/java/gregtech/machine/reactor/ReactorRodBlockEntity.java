package gregtech.machine.reactor;

import gregtech.registry.GTReactors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Remembers how used a rod is while it stands somewhere. */
public final class ReactorRodBlockEntity extends BlockEntity {
    private static final String TAG = "rod";

    private @Nullable RodState state;

    public ReactorRodBlockEntity(BlockPos pos, BlockState blockState) {
        super(GTReactors.ROD_ENTITY.get(), pos, blockState);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (state != null) tag.put(TAG, RodState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state = tag.contains(TAG) ? RodState.CODEC.parse(NbtOps.INSTANCE, tag.get(TAG)).result().orElse(null) : null;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (state != null) components.set(GTReactors.ROD_STATE, state);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        state = components.get(GTReactors.ROD_STATE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(TAG);
    }
}
