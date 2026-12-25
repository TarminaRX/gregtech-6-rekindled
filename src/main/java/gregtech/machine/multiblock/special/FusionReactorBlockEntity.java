package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.multiblock.Formation;
import gregtech.machine.multiblock.MultiblockMain;
import gregtech.machine.multiblock.process.FusionReactorProcess;
import gregtech.machine.multiblock.structure.Front;
import gregtech.machine.processing.MachineProcess;
import gregtech.recipe.FusionRecipes;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.SpecialMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs a fusion reactor. The recipes, tanks and slots are those of every machine, and {@link FusionReactorProcess} says
 * when a job has to wait for light and what electricity it gives.
 */
public final class FusionReactorBlockEntity extends BasicMachineBlockEntity implements MultiblockMain {
    /** The order in which the four interfaces offer electricity. */
    private static final List<Direction> OUTPUTS = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
    private static final int CENTER_BACK = 2;
    /** From the centre to whatever is next to an interface. */
    private static final int TO_NEIGHBOUR = 10;

    private final Formation formation = new Formation(this);
    private final FusionReactorProcess fusion;
    private boolean started;
    private boolean lookedWorking;

    public FusionReactorBlockEntity(BlockPos pos, BlockState state) {
        super(SpecialMultiblocks.FUSION_REACTOR_ENTITY.get(), pos, state);
        fusion = new FusionReactorProcess(block().processSettings().limits());
    }

    private BasicMachineBlock block() {
        return (BasicMachineBlock) getBlockState().getBlock();
    }

    @Override
    public Formation formation() {
        return formation;
    }

    @Override
    public int number() {
        return block().definition().id();
    }

    public FusionReactorProcess fusion() {
        return fusion;
    }

    // Work

    @Override
    protected void tick() {
        formation.tick();
        if (!started) formation.check();
        started = true;
        if (!process().hasJob()) lookForJob();
        else if (fusion.isCharged() || !formation.isFormed()) goOn();
        else show(MachineActivity.RUNNING);
        fusion.setActive(looksWorking());
        if (looksWorking() != lookedWorking) {
            lookedWorking = looksWorking();
            formation.check();
        }
        setChanged();
    }

    private void goOn() {
        if (formation.isFormed()) giveElectricity();
        super.tick();
        boolean waitsForRoom = process().state().energyPerTick() == 0;
        if (!process().hasJob() || waitsForRoom) fusion.endJob();
    }

    /** Machines work on a new job right away. This takes that tick back if the job has to wait for light. */
    private void lookForJob() {
        MachineInputs before = inputs();
        Map<Fluid, Integer> fluidsBefore = amounts(before.fluids());
        List<FluidStack> contents = before.fluids().stream().map(FluidStack::copy).toList();
        super.tick();
        if (!process().hasJob()) return;

        amounts(inputs().fluids()).forEach((fluid, left) -> fluidsBefore.merge(fluid, -left, Integer::sum));
        fluidsBefore.values().removeIf(used -> used == 0);
        MachineRecipe recipe = recipes().findAll(level, new MachineInputs(before.items(), contents)).stream()
                .filter(candidate -> amounts(candidate.fluidInputs()).equals(fluidsBefore)).findFirst()
                .orElseThrow(() -> new IllegalStateException("No fusion uses " + fluidsBefore));
        fusion.start(fluidsBefore, recipe.energyPerTick(), FusionRecipes.startEnergy(recipe));
        if (fusion.isCharged()) {
            giveElectricity();
            return;
        }
        MachineProcess.State state = process().state();
        process().restore(new MachineProcess.State(state.storedEnergy(), state.energyPerTick(), state.progress() - 1,
                state.requiredEnergy(), state.pushed(), state.pushedBefore()));
        show(MachineActivity.RUNNING);
    }

    private static Map<Fluid, Integer> amounts(List<FluidStack> fluids) {
        Map<Fluid, Integer> amounts = new HashMap<>();
        for (FluidStack fluid : fluids) if (!fluid.isEmpty()) amounts.merge(fluid.getFluid(), fluid.getAmount(), Integer::sum);
        return amounts;
    }

    /** Whoever takes it first gets it. If nobody does, it is lost. */
    private void giveElectricity() {
        if (fusion.electricity() == 0) return;
        BlockPos center = formation.at(0, 0, CENTER_BACK);
        for (Direction side : OUTPUTS) {
            BlockPos target = center.relative(side, TO_NEIGHBOUR);
            EnergyReceiver receiver = level.isLoaded(target)
                    ? level.getCapability(GTCapabilities.ENERGY_RECEIVER, target, side.getOpposite()) : null;
            if (receiver != null && receiver.insert(EnergyType.ELECTRICITY, fusion.electricity(), 1, false) > 0) return;
        }
    }

    private void show(MachineActivity activity) {
        if (activity() != activity) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BasicMachineBlock.ACTIVITY, activity));
    }

    @Override
    public boolean looksWorking() {
        return activity() == MachineActivity.ACTIVE;
    }

    @Override
    protected boolean isReady() {
        return formation.isFormed();
    }

    @Override
    protected boolean checkReady() {
        return formation.check();
    }

    // Light

    /** Time passes by itself, so light is the only thing that goes in. */
    @Override
    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == null ? null : new EnergyInput(EnergyType.LIGHT, this::insertLight);
    }

    private long insertLight(long size, long packets, boolean simulate) {
        if (size == 0) return 0;
        if (!simulate && fusion.isTooStrong(size)) level.playSound(null, worldPosition, OverchargeSounds.of(EnergyType.LIGHT), SoundSource.BLOCKS);
        return fusion.insertLight(size, packets, simulate);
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

    @Override
    public boolean givesEnergy(EnergyType type, BlockPos part, Direction side) {
        return type == EnergyType.ELECTRICITY;
    }

    // The block entity itself

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        Front before = formation.front();
        super.setBlockState(state);
        if (formation.front() != before) formation.onTurned();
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
        tag.putLong("missing_light", fusion.missingLight());
        tag.putLong("electricity", fusion.electricity());
        tag.putBoolean("active", fusion.isActive());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formation.load(tag);
        fusion.load(tag.getLong("missing_light"), tag.getLong("electricity"), tag.getBoolean("active"));
    }
}
