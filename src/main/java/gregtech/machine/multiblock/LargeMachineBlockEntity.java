package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.machine.RelativeSide;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.Outlet;
import gregtech.registry.GTMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Runs a large machine with recipes. Whatever its parts let through goes to the same side of the main block. */
public final class LargeMachineBlockEntity extends BasicMachineBlockEntity implements MultiblockMain {
    private final LargeMachineBlock.Build build;
    private final Formation formation = new Formation(this);

    public LargeMachineBlockEntity(BlockPos pos, BlockState state) {
        super(GTMultiblocks.LARGE_MACHINE_ENTITY.get(), pos, state);
        build = ((LargeMachineBlock) state.getBlock()).build();
    }

    @Override
    public Formation formation() {
        return formation;
    }

    @Override
    public Structure structure() {
        return build.structure().apply(this);
    }

    public Direction front() {
        return facing();
    }

    @Override
    protected void tick() {
        formation.tick();
        super.tick();
    }

    @Override
    protected boolean isReady() {
        return formation.isFormed();
    }

    @Override
    protected boolean checkReady() {
        return formation.check();
    }

    @Override
    protected void onActivityChanged() {
        if (build.changesWithActivity()) formation.check();
    }

    // The original never lets large machines fetch anything.
    @Override
    protected @Nullable Outlet inlet(RelativeSide side) {
        return null;
    }

    @Override
    protected @Nullable Outlet itemOutlet(RelativeSide side) {
        return build.outlets().itemOutlet(this);
    }

    /** The first place with a tank for this fluid. If there is only one place, nobody has to ask. */
    @Override
    protected @Nullable Outlet fluidOutlet(RelativeSide side, FluidStack fluid) {
        var openings = build.outlets().fluids().of(fluid);
        if (openings.size() == 1) return openings.getFirst().of(this);
        for (MachineOutlets.Opening opening : openings) {
            Outlet outlet = opening.of(this);
            if (takes(tankAt(outlet), fluid)) return outlet;
        }
        return null;
    }

    private static boolean takes(@Nullable IFluidHandler tanks, FluidStack fluid) {
        for (int tank = 0; tanks != null && tank < tanks.getTanks(); tank++) if (tanks.isFluidValid(tank, fluid)) return true;
        return false;
    }

    // Parts

    @Override
    public @Nullable IItemHandler partItems(BlockPos part, @Nullable Direction side) {
        return automationAccess(side);
    }

    @Override
    public @Nullable IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return fluidAccess(side);
    }

    @Override
    public @Nullable EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return energyReceiver(side);
    }

    // The block entity itself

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
