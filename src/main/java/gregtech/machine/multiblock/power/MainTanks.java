package gregtech.machine.multiblock.power;

import gregtech.machine.multiblock.process.ProcessTank;
import gregtech.machine.tank.LargeTank;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The tanks of a large machine as pipes see them. All sides of the main block and all parts have the same, and the role of
 * a part says in which direction something can go through it.
 */
abstract class MainTanks implements IFluidHandler {
    /** One tank for looking at. */
    record View(@Nullable Fluid fluid, long amount, long capacity) {
        static View of(ProcessTank<Fluid> tank) {
            return new View(tank.fluid(), tank.amount(), tank.capacity());
        }

        FluidStack stack() {
            return stackOf(fluid, amount);
        }

        Component describe() {
            return LargeTank.describe(stack(), amount, capacity);
        }
    }

    /** All of them, the one that something goes into first. */
    abstract List<View> views();

    /** Whether something can go into the first tank at the moment. */
    abstract boolean accepts(FluidStack fluid);

    /** @return how much went in */
    abstract long add(Fluid fluid, long amount, boolean simulate);

    /**
     * What a pipe gets.
     *
     * @param wanted null if any fluid will do
     */
    abstract @Nullable View offered(@Nullable Fluid wanted);

    abstract void remove(Fluid fluid, long amount);

    static FluidStack stackOf(@Nullable Fluid fluid, long amount) {
        return fluid == null || amount <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, clamp(amount));
    }

    static int clamp(long amount) {
        return Math.clamp(amount, 0, Integer.MAX_VALUE);
    }

    @Override
    public final int getTanks() {
        return views().size();
    }

    @Override
    public final FluidStack getFluidInTank(int tank) {
        return views().get(tank).stack();
    }

    @Override
    public final int getTankCapacity(int tank) {
        return clamp(views().get(tank).capacity);
    }

    @Override
    public final boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && accepts(stack);
    }

    @Override
    public final int fill(FluidStack resource, FluidAction action) {
        return resource.isEmpty() || !accepts(resource) ? 0 : (int) add(resource.getFluid(), resource.getAmount(), action.simulate());
    }

    @Override
    public final FluidStack drain(FluidStack resource, FluidAction action) {
        return resource.isEmpty() ? FluidStack.EMPTY : drain(offered(resource.getFluid()), resource.getAmount(), action);
    }

    @Override
    public final FluidStack drain(int maximum, FluidAction action) {
        return drain(offered(null), maximum, action);
    }

    private FluidStack drain(@Nullable View tank, int maximum, FluidAction action) {
        if (tank == null || tank.fluid == null) return FluidStack.EMPTY;
        FluidStack drained = stackOf(tank.fluid, Math.min(maximum, tank.amount));
        if (!drained.isEmpty() && action.execute()) remove(tank.fluid, drained.getAmount());
        return drained;
    }

    // Saving

    static CompoundTag save(ProcessTank<Fluid> tank) {
        CompoundTag tag = new CompoundTag();
        if (tank.isEmpty()) return tag;
        tag.putString("fluid", BuiltInRegistries.FLUID.getKey(tank.fluid()).toString());
        tag.putLong("amount", tank.amount());
        return tag;
    }

    static void load(ProcessTank<Fluid> tank, CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("fluid"));
        Fluid fluid = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
        if (fluid == Fluids.EMPTY) tank.empty();
        else tank.set(fluid, tag.getLong("amount"));
    }
}
