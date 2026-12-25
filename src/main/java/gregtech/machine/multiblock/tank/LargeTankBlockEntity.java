package gregtech.machine.multiblock.tank;

import gregtech.machine.FireSpreader;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.process.LargeTankProcess;
import gregtech.machine.multiblock.process.LargeTankProcess.Contents;
import gregtech.machine.multiblock.process.LargeTankProcess.Facing;
import gregtech.machine.multiblock.structure.Box;
import gregtech.machine.tank.FunnelBlock;
import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTFluids;
import gregtech.registry.LargeTanks;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The contents of a large tank, and what they do to it. {@link LargeTankProcess} has the rules. */
public final class LargeTankBlockEntity extends MultiblockMainBlockEntity {
    private static final String TANK_TAG = "tank";
    private static final long EMPTY_TEMPERATURE = 293;
    /** The radius of a tank of 3x3x3 blocks. Larger ones leave no lava behind. */
    private static final int SMALL = 1;

    private final FluidTank tank;
    private final LargeTankProcess process;

    public LargeTankBlockEntity(BlockPos pos, BlockState state) {
        super(LargeTanks.TANK_ENTITY.get(), pos, state);
        LargeTankBlock block = (LargeTankBlock) state.getBlock();
        tank = new FluidTank(block.capacity()) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
        process = new LargeTankProcess(block.limits());
    }

    public FluidStack contents() {
        return tank.getFluid();
    }

    private Direction front() {
        return getBlockState().getValue(((LargeTankBlock) getBlockState().getBlock()).facingProperty());
    }

    // Getting in and out

    /** Any part takes and gives everything, on all of its sides. */
    @Override
    public IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return tank;
    }

    /** The main block only gives, except that a funnel can fill it. Both also work while the tank is incomplete. */
    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return side != null && level.getBlockState(worldPosition.relative(side)).getBlock() instanceof FunnelBlock ? tank : new Outlet(tank);
    }

    private record Outlet(FluidTank tank) implements IFluidHandler {
        @Override
        public int getTanks() {
            return tank.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int index) {
            return tank.getFluidInTank(index);
        }

        @Override
        public int getTankCapacity(int index) {
            return tank.getTankCapacity(index);
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return tank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maximum, FluidAction action) {
            return tank.drain(maximum, action);
        }
    }

    // Every tick

    @Override
    protected void work(long ticksSinceLoading) {
        if (tank.isEmpty() || !formation().isFormed()) return;
        Facing facing = switch (front()) {
            case UP -> Facing.UP;
            case DOWN -> Facing.DOWN;
            default -> Facing.SIDEWAYS;
        };
        process.tick(describe(tank.getFluid()), facing, new Dangers(tank.getFluid().copy()));
    }

    private static Contents describe(FluidStack stack) {
        Fluid fluid = stack.getFluid();
        return new Contents(temperatureOf(stack), GTFluids.is(fluid, "MAGIC"), GTFluids.is(fluid, "ACID"), GTFluids.is(fluid, "PLASMA"),
                GTFluids.is(fluid, "POWER_CONDUCTING"), GTFluids.is(fluid, "SIMPLE"), GTFluids.isGas(stack), stack.getFluidType().getDensity(stack) < 0);
    }

    private static long temperatureOf(FluidStack stack) {
        return stack.getFluidType().getTemperature(stack);
    }

    private final class Dangers implements LargeTankProcess.Surroundings {
        private final FluidStack lost;

        /** @param lost what was in the tank before anything happened to it */
        Dangers(FluidStack lost) {
            this.lost = lost;
        }

        @Override
        public void empty() {
            tank.setFluid(FluidStack.EMPTY);
            setChanged();
        }

        @Override
        public void fizz() {
            level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
        }

        @Override
        public void meltDown() {
            forEachPlace(LargeTankProcess.FIRE_CHANCE, place -> FireSpreader.lightAllSides(level, place), LargeTankBlockEntity.this::setOnFire);
            if (radius() == SMALL && lost.is(Fluids.LAVA) && lost.getAmount() >= LargeTankProcess.LAVA_LITRES) {
                level.setBlockAndUpdate(center(), Blocks.LAVA.defaultBlockState());
            }
            setOnFire(worldPosition);
        }

        @Override
        public void dissolve() {
            forEachPlace(LargeTankProcess.LEAK_CHANCE, place -> {}, LargeTankBlockEntity.this::remove);
            remove(worldPosition);
        }

        /** Without Thaumcraft there is no flux, so nothing is left. */
        @Override
        public void corrupt() {
            dissolve();
        }

        @Override
        public void pushOut() {
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(front()), front().getOpposite());
            if (target != null) FluidUtil.tryFluidTransfer(target, tank, Integer.MAX_VALUE, true);
        }
    }

    private void setOnFire(BlockPos place) {
        level.setBlockAndUpdate(place, BaseFireBlock.getState(level, place));
    }

    private void remove(BlockPos place) {
        level.removeBlock(place, false);
    }

    private int radius() {
        return Box.of(number(), formation().front()).maxRight();
    }

    private BlockPos center() {
        return worldPosition.relative(front().getOpposite(), radius());
    }

    /**
     * Goes through the whole cube, with the hollow inside.
     *
     * @param chance how many places there are for each that something happens to
     */
    private void forEachPlace(int chance, Consumer<BlockPos> always, Consumer<BlockPos> sometimes) {
        BlockPos center = center();
        int radius = radius();
        List<BlockPos> places = new ArrayList<>();
        BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius)).forEach(place -> places.add(place.immutable()));
        for (BlockPos place : places) {
            always.accept(place);
            if (level.random.nextInt(chance) == 0) sometimes.accept(place);
        }
    }

    // Tools

    /** @return 0 if the tool does nothing that is special about tanks */
    long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.THERMOMETER) {
            return ToolTarget.tellTemperature(context, tank.isEmpty() ? EMPTY_TEMPERATURE : temperatureOf(tank.getFluid()));
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS || !formation().isFormed()) return 0;
        ToolTarget.tell(context, LargeTank.describe(tank.getFluid(), tank.getFluidAmount(), tank.getCapacity()));
        return ToolTarget.LOOKING;
    }

    // Saving. Whoever breaks the main block loses the contents.

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(TANK_TAG, tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound(TANK_TAG));
    }
}
