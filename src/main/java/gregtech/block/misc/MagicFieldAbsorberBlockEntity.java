package gregtech.block.misc;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyType;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Looks at what stands on top, and gives away what that is worth. Nothing is kept. */
public final class MagicFieldAbsorberBlockEntity extends RotatingBlockEntity implements Switchable {
    static final long STRONGEST = 64;
    /** How often it looks up without a reason. */
    private static final int TICKS_BETWEEN_LOOKS = 600;
    private static final String STOPPED = "stopped";

    private record Source(EnergyType type, long output) {}

    private static final Source DRAGON_EGG = new Source(EnergyType.QUANTUM, STRONGEST);
    private static final Source HEAD = new Source(EnergyType.TIME, 1);

    private boolean stopped;
    private boolean hasToLook = true;
    private int ticks;
    private @Nullable Source source;

    public MagicFieldAbsorberBlockEntity(BlockPos pos, BlockState state) {
        super(GTMiscBlocks.MAGIC_FIELD_ABSORBER_ENTITY.get(), pos, state);
    }

    void lookUp() {
        hasToLook = true;
    }

    void tick() {
        if (stopped) return;
        if (hasToLook || ++ticks % TICKS_BETWEEN_LOOKS == 0) {
            hasToLook = false;
            source = sourceOf(level.getBlockState(worldPosition.above()));
            show(getBlockState().setValue(MagicFieldAbsorberBlock.ACTIVE, source != null));
        }
        if (source != null) neighbours().insert(getBlockState().getValue(MagicFieldAbsorberBlock.FACING), source.type, source.output, 1);
    }

    private static @Nullable Source sourceOf(BlockState state) {
        if (state.is(Blocks.DRAGON_EGG)) return DRAGON_EGG;
        return state.getBlock() instanceof AbstractSkullBlock ? HEAD : null;
    }

    @Override
    public boolean isSwitchedOn() {
        return !stopped;
    }

    @Override
    public void switchOn(boolean on) {
        if (stopped != on) return;
        stopped = !on;
        hasToLook = true;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (stopped) tag.putBoolean(STOPPED, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stopped = tag.getBoolean(STOPPED);
    }
}
