package gregtech.machine.storage.garbage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.fluids.FluidStack;

/** Tells other tests what is in the garbage, which all tests share. */
public final class EnderGarbageProbe {
    private EnderGarbageProbe() {}

    public static long count(ServerLevel level, Item item) {
        return EnderGarbage.of(level).items().stream().filter(items -> items.stack(1).is(item)).mapToLong(EnderGarbage.Items::count).sum();
    }

    static long amount(ServerLevel level, FluidStack fluid) {
        return EnderGarbage.of(level).fluids().stream().map(found -> found.stack(Integer.MAX_VALUE))
                .filter(found -> FluidStack.isSameFluidSameComponents(found, fluid)).mapToLong(FluidStack::getAmount).sum();
    }

    /** So that a dump starts with what a test throws away. */
    static void clear(ServerLevel level) {
        EnderGarbage garbage = EnderGarbage.of(level);
        garbage.items().forEach(items -> garbage.take(items, items.count()));
        // There can be more than fits into one stack.
        garbage.fluids().forEach(fluid -> {
            while (!fluid.stack(1).isEmpty()) garbage.take(fluid, fluid.stack(Integer.MAX_VALUE).getAmount());
        });
    }
}
