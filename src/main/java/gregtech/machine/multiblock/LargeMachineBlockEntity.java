package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.fluid.FluidDefinition;
import gregtech.machine.RelativeSide;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.basic.Outlet;
import gregtech.machine.multiblock.structure.Outputs;
import gregtech.registry.GTFluids;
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

import java.util.List;
import java.util.Set;

/** Runs a large machine with recipes. Whatever its parts let through goes to the same side of the main block. */
public final class LargeMachineBlockEntity extends BasicMachineBlockEntity implements MultiblockMain {
    /** Electrolyzer, sluice, crusher, shredder and fusion reactor look different while they work. */
    private static final Set<Integer> CHANGING = Set.of(17103, 17107, 17108, 17109, 17198);
    /** The wheels of crushers and shredders turn as soon as there is energy. */
    private static final Set<Integer> TURNING = Set.of(17108, 17109);

    private final int number;
    private final Formation formation = new Formation(this);

    public LargeMachineBlockEntity(BlockPos pos, BlockState state) {
        super(GTMultiblocks.LARGE_MACHINE_ENTITY.get(), pos, state);
        number = ((LargeMachineBlock) state.getBlock()).definition().id();
    }

    @Override
    public Formation formation() {
        return formation;
    }

    @Override
    public int number() {
        return number;
    }

    @Override
    public boolean looksWorking() {
        return TURNING.contains(number) ? activity() != MachineActivity.INACTIVE : activity() == MachineActivity.ACTIVE;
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
        if (CHANGING.contains(number)) formation.check();
    }

    // The original never lets large machines fetch anything.
    @Override
    protected @Nullable Outlet inlet(RelativeSide side) {
        return null;
    }

    @Override
    protected @Nullable Outlet itemOutlet(RelativeSide side) {
        List<Outputs.Place> places = Outputs.items(number);
        return places.isEmpty() ? null : outlet(places.getFirst());
    }

    /** The first place with a tank for this fluid. If there is only one place, nobody has to ask. */
    @Override
    protected @Nullable Outlet fluidOutlet(RelativeSide side, FluidStack fluid) {
        String name = GTFluids.definitionOf(fluid.getFluid()).map(FluidDefinition::name).orElse("");
        List<Outputs.Place> places = Outputs.fluids(number, formation.front(), name);
        if (places.size() == 1) return outlet(places.getFirst());
        for (Outputs.Place place : places) if (takes(tankAt(outlet(place)), fluid)) return outlet(place);
        return null;
    }

    private Outlet outlet(Outputs.Place place) {
        return Outlet.into(formation.at(place.right(), place.up(), place.back()), switch (place.side()) {
            case FRONT -> facing();
            case BACK -> facing().getOpposite();
            case TOP -> Direction.UP;
        });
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
