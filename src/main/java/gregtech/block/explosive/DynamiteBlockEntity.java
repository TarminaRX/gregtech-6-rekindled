package gregtech.block.explosive;

import gregtech.registry.GTExplosives;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** How long the fuse of a stick still is. Clients only need to know whether it burns, which the block tells them. */
public final class DynamiteBlockEntity extends BlockEntity {
    private static final String FUSE_TAG = "fuse";
    /** 0 as long as it does not burn. */
    private int fuse;

    public DynamiteBlockEntity(BlockPos pos, BlockState state) {
        super(GTExplosives.DYNAMITE_ENTITY.get(), pos, state);
    }

    public int fuse() {
        return fuse;
    }

    void setFuse(int ticks) {
        fuse = ticks;
        setChanged();
    }

    /** Whoever changes the block without telling how long it takes has used a lighter. */
    void burn() {
        if (fuse == 0) fuse = DynamiteBlock.LONG_FUSE;
        setFuse(fuse - 1);
        if (fuse == 0) DynamiteBlock.explode(level, worldPosition, getBlockState());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(FUSE_TAG, fuse);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuse = tag.getInt(FUSE_TAG);
    }
}
