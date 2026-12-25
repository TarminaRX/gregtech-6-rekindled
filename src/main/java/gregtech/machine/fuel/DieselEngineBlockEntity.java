package gregtech.machine.fuel;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyType;
import gregtech.machine.SwitchableSource;
import gregtech.machine.rotation.ConverterBlock;
import gregtech.registry.GTBurners;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/** Turns whatever is in front of it. Its exhaust comes out behind, and has to go somewhere, or into the open. */
public final class DieselEngineBlockEntity extends FuelConverterBlockEntity<DieselEngineProcess<Fluid>> implements Switchable, SwitchableSource {
    public DieselEngineBlockEntity(BlockPos pos, BlockState state) {
        super(GTBurners.DIESEL_ENGINE_ENTITY.get(), pos, state, ((DieselEngineBlock) state.getBlock()).createProcess());
    }

    private Direction facing() {
        return getBlockState().getValue(ConverterBlock.FACING);
    }

    @Override
    protected Direction outlet() {
        return facing().getOpposite();
    }

    @Override
    public void emit(long amount) {
        neighbours().insert(facing(), EnergyType.ROTATION, amount, 1);
    }

    @Override
    public boolean blowsAway(Fluid fluid) {
        BlockPos behind = worldPosition.relative(outlet());
        return GTFluids.isGas(TankAccess.stackOf(fluid, 1)) && level.getBlockState(behind).getCollisionShape(level, behind).isEmpty();
    }

    @Override
    public boolean couldWork() {
        return process().isActive() || !process().input().isEmpty() && process().output().amount() < process().output().capacity();
    }

    @Override
    public boolean isSwitchedOn() {
        return !process().isStopped();
    }

    @Override
    public void switchOn(boolean on) {
        if (on == isSwitchedOn()) return;
        process().setStopped(!on);
        setChanged();
    }

    @Override
    public boolean gives(EnergyType type, Direction side) {
        return type == EnergyType.ROTATION && side == facing();
    }

    @Override
    public void followMachine(boolean on) {
        switchOn(on);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("stopped", process().isStopped());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process().setStopped(tag.getBoolean("stopped"));
    }
}
