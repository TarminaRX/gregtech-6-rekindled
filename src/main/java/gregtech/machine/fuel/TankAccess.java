package gregtech.machine.fuel;

import gregtech.registry.GTFluids;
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
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The tanks of a generator as pipes, taps or funnels see them.
 *
 * @param tanks    all of them. Fluids go into the first one
 * @param accepts  what may go in
 * @param outlet   the tank that fluids come out of at the moment, or null if there is none
 * @param onChange called after something went in or out
 */
public record TankAccess(List<FuelTank<Fluid>> tanks, Predicate<FluidStack> accepts,
                         Supplier<@Nullable FuelTank<Fluid>> outlet, Runnable onChange) implements IFluidHandler {
    @Override
    public int getTanks() {
        return tanks.size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return stackOf(tanks.get(tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return clamp(tanks.get(tank).capacity());
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && accepts.test(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !accepts.test(resource)) return 0;
        FuelTank<Fluid> tank = tanks.getFirst();
        if (action.simulate()) return (int) tank.room(resource.getFluid(), resource.getAmount());
        int filled = (int) tank.fill(resource.getFluid(), resource.getAmount());
        if (filled > 0) onChange.run();
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        FuelTank<Fluid> tank = outlet.get();
        return tank == null || resource.isEmpty() || tank.fluid() != resource.getFluid() ? FluidStack.EMPTY : drain(resource.getAmount(), action);
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        FuelTank<Fluid> tank = outlet.get();
        if (tank == null || tank.isEmpty() || maximum <= 0) return FluidStack.EMPTY;
        FluidStack drained = stackOf(tank.fluid(), Math.min(maximum, tank.amount()));
        if (action.execute()) {
            tank.drain(drained.getAmount());
            onChange.run();
        }
        return drained;
    }

    public static FluidStack stackOf(FuelTank<Fluid> tank) {
        return stackOf(tank.fluid(), tank.amount());
    }

    public static FluidStack stackOf(@Nullable Fluid fluid, long amount) {
        return fluid == null || amount <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, clamp(amount));
    }

    private static int clamp(long amount) {
        return Math.clamp(amount, 0, Integer.MAX_VALUE);
    }

    /** What a magnifying glass sees in a tank. */
    public static Component describe(FuelTank<Fluid> tank) {
        if (tank.isEmpty()) return Component.translatable("message.gregtech.fuel.empty");
        FluidStack content = stackOf(tank);
        return Component.translatable("message.gregtech.fuel.contents", String.format("%,d", tank.amount()), content.getHoverName(),
                Component.translatable(GTFluids.isGas(content) ? "tooltip.gregtech.tank.gaseous" : "tooltip.gregtech.tank.liquid"));
    }

    // Saving

    public static CompoundTag save(FuelTank<Fluid> tank) {
        CompoundTag tag = new CompoundTag();
        if (tank.isEmpty()) return tag;
        tag.putString("fluid", BuiltInRegistries.FLUID.getKey(tank.fluid()).toString());
        tag.putLong("amount", tank.amount());
        return tag;
    }

    public static void load(FuelTank<Fluid> tank, CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("fluid"));
        Fluid fluid = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
        tank.set(fluid, fluid == Fluids.EMPTY ? 0 : tag.getLong("amount"));
    }
}
