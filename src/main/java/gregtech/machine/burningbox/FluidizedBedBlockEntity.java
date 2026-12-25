package gregtech.machine.burningbox;

import gregtech.cover.MachineStatus;
import gregtech.machine.AutomationAccess;
import gregtech.machine.MachineBlockEntity;
import gregtech.machine.fuel.FuelTank;
import gregtech.machine.fuel.TankAccess;
import gregtech.machine.tank.FittingAccess;
import gregtech.recipe.FluidizedBedFuels;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.GTBurners;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Connects a {@link FluidizedBedProcess} to the world, with a slot for fuel, one for ashes, and a tank for calcite. */
public final class FluidizedBedBlockEntity extends MachineBlockEntity implements MachineStatus, FittingAccess, Plungeable {
    public static final int FUEL_SLOT = 0;
    public static final int ASH_SLOT = 1;
    private static final long SMALLEST_TANK = 1_000;

    private final FluidizedBedBlock block;
    private final FluidizedBedProcess process;
    private final FuelTank<Fluid> tank;
    private final IFluidHandler pipes;
    private final IFluidHandler fittings;
    /** What the current fuel leaves behind. No new fuel can burn until it has moved to the ash slot. */
    private ItemStack pendingAshes = ItemStack.EMPTY;

    public FluidizedBedBlockEntity(BlockPos pos, BlockState state) {
        super(GTBurners.FLUIDIZED_BED_ENTITY.get(), pos, state, 1, 1);
        block = (FluidizedBedBlock) state.getBlock();
        process = new FluidizedBedProcess(block.rate(), block.efficiency());
        process.setBurning(state.getValue(BurningBoxBlock.LIT));
        tank = new FuelTank<>(Math.max(SMALLEST_TANK, block.rate()));
        pipes = new TankAccess(List.of(tank), this::accepts, () -> process.isBurning() ? null : tank, this::setChanged);
        fittings = new TankAccess(List.of(tank), this::accepts, () -> tank, this::setChanged);
    }

    private boolean accepts(FluidStack fluid) {
        return FluidizedBedFuels.FUELS.accepts(level, fluid);
    }

    private boolean accepts(ItemStack stack) {
        return FluidizedBedFuels.FUELS.accepts(level, stack);
    }

    /** Heat that is left from the fuel burnt so far. */
    public long storedEnergy() {
        return process.energy();
    }

    FuelTank<Fluid> tank() {
        return tank;
    }

    private BoxFire fire() {
        return new BoxFire(level, worldPosition, block, facing());
    }

    void tick() {
        if (process.isBurning()) setChanged();
        process.tick(new Surroundings(fire()));
        BlockState state = getBlockState().setValue(BurningBoxBlock.LIT, process.isBurning());
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private final class Surroundings implements FluidizedBedProcess.Surroundings {
        private final BoxFire fire;

        Surroundings(BoxFire fire) {
            this.fire = fire;
        }

        @Override
        public void emitHeat() {
            fire.emitHeat();
        }

        @Override
        public void spreadFire() {
            fire.spreadFire();
        }

        @Override
        public void scorchFront() {
            fire.scorchFront();
        }

        @Override
        public boolean hasAir() {
            return fire.hasAir();
        }

        @Override
        public boolean catchesFire() {
            return fire.catchesFire();
        }

        @Override
        public boolean clearAshes() {
            if (inventory().addWhole(ASH_SLOT, pendingAshes)) pendingAshes = ItemStack.EMPTY;
            return pendingAshes.isEmpty();
        }

        @Override
        public long takeFuel() {
            Optional<MachineRecipe> found = FluidizedBedFuels.FUELS.find(level,
                    new MachineInputs(List.of(inventory().getStackInSlot(FUEL_SLOT)), List.of(TankAccess.stackOf(tank))));
            if (found.isEmpty()) return 0;
            MachineRecipe recipe = found.get();
            inventory().extractItem(FUEL_SLOT, recipe.inputs().getFirst().usedCount(), false);
            tank.drain(recipe.fluidInputs().getFirst().getAmount());
            if (!recipe.outputs().isEmpty()) pendingAshes = recipe.outputs().getFirst().item().copy();
            return -recipe.totalEnergy();
        }
    }

    /** Lighters and extinguishers only change the block state. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        process.setBurning(state.getValue(BurningBoxBlock.LIT));
    }

    // By hand, which only works without a fire

    void useEmptyHand(Player player) {
        if (process.isBurning()) return;
        int slot = inventory().getStackInSlot(ASH_SLOT).isEmpty() ? FUEL_SLOT : ASH_SLOT;
        player.setItemInHand(InteractionHand.MAIN_HAND, inventory().extractItem(slot, Integer.MAX_VALUE, false));
    }

    void useItem(Player player, InteractionHand hand) {
        if (process.isBurning()) return;
        ItemStack held = player.getItemInHand(hand);
        ItemStack fuel = inventory().getStackInSlot(FUEL_SLOT);
        if (fuel.isEmpty() ? accepts(held) : ItemStack.isSameItemSameComponents(held, fuel)) {
            player.setItemInHand(hand, inventory().insertItem(FUEL_SLOT, held, false));
        } else if (!fuel.isEmpty() && ItemStack.isSameItemSameComponents(held, inventory().getStackInSlot(ASH_SLOT))) {
            held.grow(inventory().extractItem(ASH_SLOT, held.getMaxStackSize() - held.getCount(), false).getCount());
        }
    }

    @Override
    public @Nullable IItemHandler automationAccess(@Nullable Direction side) {
        if (side == facing()) return null;
        return new AutomationAccess(inventory(), (slot, stack) -> slot == FUEL_SLOT && accepts(stack), slot -> slot == ASH_SLOT);
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return pipes;
    }

    @Override
    public IFluidHandler fittingFluids(Direction side) {
        return fittings;
    }

    @Override
    public long plunge() {
        return tank.empty();
    }

    @Override
    public boolean couldWork() {
        return process.isBurning() || pendingAshes.isEmpty() && !inventory().getStackInSlot(FUEL_SLOT).isEmpty() && !tank.isEmpty() && fire().hasAir();
    }

    @Override
    public boolean isWorking() {
        return process.isBurning();
    }

    @Override
    public boolean hasSucceeded() {
        return false;
    }

    @Override
    public int answers() {
        return 3;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("burning", process.isBurning());
        tag.put("pending_ashes", pendingAshes.saveOptional(registries));
        tag.put("tank", TankAccess.save(tank));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("burning"));
        pendingAshes = ItemStack.parseOptional(registries, tag.getCompound("pending_ashes"));
        TankAccess.load(tank, tag.getCompound("tank"));
    }
}
