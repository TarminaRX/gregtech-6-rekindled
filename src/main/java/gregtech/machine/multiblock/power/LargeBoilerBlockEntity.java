package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.HeatDamage;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.process.LargeBoilerProcess;
import gregtech.machine.steam.BoilerProcess;
import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTFluids;
import gregtech.registry.LargePowerMachines;
import gregtech.tool.ToolTarget;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Connects a {@link LargeBoilerProcess} to the world. */
public final class LargeBoilerBlockEntity extends MultiblockMainBlockEntity implements EnergyReceiver, Plungeable {
    private final LargeBoilerProcess process;
    private final LargeBoilerProcess.Surroundings surroundings = new World();
    private final IFluidHandler tanks = new Tanks();
    private final Reach<IFluidHandler> outlets = new Reach<>(this, Capabilities.FluidHandler.BLOCK);
    private final FluidTank water = new FluidTank(LargeBoilerProcess.WATER_CAPACITY, stack -> GTFluids.is(stack.getFluid(), "WATER")) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    public LargeBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(LargePowerMachines.BOILER_ENTITY.get(), pos, state);
        process = ((LargeBoilerBlock) state.getBlock()).createProcess();
    }

    public LargeBoilerProcess process() {
        return process;
    }

    public FluidStack water() {
        return water.getFluid();
    }

    private static Fluid steam() {
        return GTFluids.get("steam");
    }

    @Override
    protected void work(long ticksSinceLoading) {
        if (process.process().heat() > 0 || process.process().steam() > 0) setChanged();
        process.tick(surroundings);
        if (isRemoved()) return;
        BlockState state = getBlockState().setValue(LargeBoilerBlock.PRESSURE, process.process().gauge());
        // Only its looks change, so the neighbours do not need to know.
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private final class World implements LargeBoilerProcess.Surroundings {
        @Override
        public long water() {
            return water.getFluidAmount();
        }

        @Override
        public void useWater(long amount) {
            water.drain((int) amount, FluidAction.EXECUTE);
        }

        @Override
        public boolean leavesLimescale() {
            return !water.isEmpty() && water.getFluid().getFluid() != GTFluids.get("ic2distilledwater");
        }

        @Override
        public int random(int bound) {
            return level.random.nextInt(bound);
        }

        @Override
        public long fill(int outlet, long steam, boolean simulate) {
            BlockPos center = formation().at(0, 1, 1);
            IFluidHandler target = switch (outlet) {
                case 0 -> outlets.at(center.above(2), Direction.DOWN);
                case 1 -> outlets.at(center.west(2), Direction.EAST);
                case 2 -> outlets.at(center.east(2), Direction.WEST);
                case 3 -> outlets.at(center.north(2), Direction.SOUTH);
                default -> outlets.at(center.south(2), Direction.NORTH);
            };
            FluidStack offered = MainTanks.stackOf(steam(), steam);
            return target == null || offered.isEmpty() ? 0 : target.fill(offered, simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
        }

        @Override
        public boolean isComplete() {
            return formation().isFormed();
        }

        @Override
        public void explode() {
            LargeBoilerBlockEntity.this.explode();
        }
    }

    void explode() {
        Level world = level;
        world.removeBlock(worldPosition, false);
        explode(world);
    }

    /** The block itself has to be gone already, or it would dampen the explosion. */
    void explode(Level world) {
        world.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                process.explosionStrength(), Level.ExplosionInteraction.BLOCK);
    }

    // Tools

    /** @return how much limescale came out, or 0 if there was none or the boiler did not survive it */
    long scrapeOut(Player player) {
        if (process.process().efficiency() >= BoilerProcess.FULL_EFFICIENCY) return 0;
        if (process.isDangerousToOpen()) {
            explode();
            return 0;
        }
        float burn = process.burn();
        if (burn > 0) HeatDamage.apply(player, burn);
        setChanged();
        return process.removeLimescale();
    }

    /** Lets the water out, or if there is none, the steam. */
    @Override
    public long plunge() {
        long amount = water.isEmpty() ? process.process().steam() : water.getFluidAmount();
        if (water.isEmpty()) process.removeSteam(amount);
        else water.setFluid(FluidStack.EMPTY);
        setChanged();
        return amount;
    }

    long inspect(UseOnContext context) {
        int limescale = BoilerProcess.FULL_EFFICIENCY - process.process().efficiency();
        if (limescale == 0) ToolTarget.tell(context, "boiler.no_limescale");
        else ToolTarget.tell(context, "boiler.limescale", "%d.%02d".formatted(limescale / 100, limescale % 100));
        if (water.isEmpty()) ToolTarget.tell(context, "boiler.no_water");
        else ToolTarget.tell(context, LargeTank.describe(water.getFluid(), water.getFluidAmount(), water.getCapacity()));
        return ToolTarget.LOOKING;
    }

    // What goes in and out

    /** Takes any amount of heat, even more than is good for it. */
    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.HEAT) return 0;
        if (!simulate) process.process().addHeat(Math.abs(packetSize * packets));
        return packets;
    }

    public EnergyReceiver energyReceiver(@Nullable Direction side) {
        return this;
    }

    @Override
    public EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return this;
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return tanks;
    }

    @Override
    public IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return tanks;
    }

    private final class Tanks extends MainTanks {
        private View steamTank() {
            return new View(steam(), process.process().steam(), process.process().capacity());
        }

        @Override
        List<View> views() {
            return List.of(new View(water.getFluid().getFluid(), water.getFluidAmount(), water.getCapacity()), steamTank());
        }

        @Override
        boolean accepts(FluidStack fluid) {
            return water.isFluidValid(fluid);
        }

        @Override
        long add(Fluid fluid, long amount, boolean simulate) {
            return water.fill(stackOf(fluid, amount), simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
        }

        @Override
        @Nullable View offered(@Nullable Fluid wanted) {
            return wanted == null || wanted == steam() ? steamTank() : null;
        }

        @Override
        void remove(Fluid fluid, long amount) {
            process.removeSteam(amount);
            setChanged();
        }
    }

    // The block entity itself

    @Override
    public void setRemoved() {
        super.setRemoved();
        outlets.forget();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.putLong("steam", process.process().steam());
        tag.putLong("heat", process.process().heat());
        tag.putInt("efficiency", process.process().efficiency());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water.readFromNBT(registries, tag.getCompound("water"));
        int efficiency = tag.contains("efficiency") ? tag.getInt("efficiency") : BoilerProcess.FULL_EFFICIENCY;
        process.load(tag.getLong("heat"), tag.getLong("steam"), efficiency);
    }
}
