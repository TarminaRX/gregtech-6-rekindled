package gregtech.machine.autotool;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.VoltageTier;
import gregtech.registry.GTBurners;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Connects an {@link AutoHammerProcess} to the world. */
public final class AutoHammerBlockEntity extends BlockEntity implements EnergyReceiver {
    private final AutoHammerBlock block;
    private final AutoHammerProcess process;

    public AutoHammerBlockEntity(BlockPos pos, BlockState state) {
        super(GTBurners.AUTOMATIC_HAMMER_ENTITY.get(), pos, state);
        block = (AutoHammerBlock) state.getBlock();
        process = new AutoHammerProcess(block.input());
    }

    AutoHammerProcess process() {
        return process;
    }

    void tick() {
        process.tick(this::strike);
    }

    private void strike(long energy) {
        setChanged();
        Direction facing = getBlockState().getValue(AutoToolBlock.FACING);
        HammerBlow.Result result = new HammerBlow((ServerLevel) level, worldPosition.relative(facing), facing.getOpposite())
                .strike(energy, block.quality());
        switch (result) {
            case HIT -> level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1, 1);
            case BOUNCED -> level.playSound(null, worldPosition, SoundEvents.ANVIL_DESTROY, SoundSource.BLOCKS, 1, 1);
            case MISSED -> {}
        }
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == getBlockState().getValue(AutoToolBlock.FACING).getOpposite() ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.PISTON) return 0;
        long used = process.insert(packetSize, packets, simulate, this::explode);
        if (!simulate) setChanged();
        return used;
    }

    /** Unlike most machines of the original, these do so whatever its settings say. */
    private void explode(long stroke) {
        Level world = level;
        BlockPos pos = worldPosition;
        world.removeBlock(pos, false);
        world.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoltageTier.atLeast(stroke), Level.ExplosionInteraction.BLOCK);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("pulling_back", process.isPullingBack());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("pulling_back"));
    }
}
