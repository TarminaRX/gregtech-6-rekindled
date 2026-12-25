package gregtech.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Runs a large machine without recipes, and checks its structure when the original does. */
public abstract class MultiblockMainBlockEntity extends BlockEntity implements MultiblockMain {
    private static final int CHECK_INTERVAL = 600;
    private static final int CHECK_OFFSET = 5;

    private final Formation formation = new Formation(this);
    private long ticksSinceLoading;

    protected MultiblockMainBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public final Formation formation() {
        return formation;
    }

    @Override
    public final int number() {
        return ((MultiblockMainBlock) getBlockState().getBlock()).definition().id();
    }

    final void tick() {
        formation.tick();
        if (ticksSinceLoading++ == 0) formation.check();
        if (ticksSinceLoading % CHECK_INTERVAL == CHECK_OFFSET && !formation.isFormed()) formation.check();
        work(ticksSinceLoading);
    }

    /** One tick on the server, also while the machine is not complete. Ask {@link Formation#isFormed}. */
    protected abstract void work(long ticksSinceLoading);

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean turned = Formation.isTurned(getBlockState(), state);
        super.setBlockState(state);
        if (turned) formation.onTurned();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        formation.disconnect();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        formation.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formation.load(tag);
    }
}
