package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.fluid.world.WorldFluidBlock;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.crucible.ItemContents;
import gregtech.machine.multiblock.MultiblockMain;
import gregtech.machine.multiblock.tank.LargeCrucibleBlockEntity;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import gregtech.machine.tank.BarrelBlock;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;

/** What is in a block: items, fluids, and how much all of it weighs. */
final class ContentReadings {
    /** The highest number on a display. */
    private static final int HIGHEST = 0xFFFF;
    private static final int FULL_STACK = 64;

    private ContentReadings() {}

    // Items

    static Gauge items(SensorTarget target) {
        long amount = ReachedSlots.anyOf(target).stacks().mapToLong(ItemStack::getCount).sum();
        return new Gauge(amount, target.block() instanceof MassStorageBlockEntity storage ? roomIn(storage) : ReachedSlots.on(target).room());
    }

    /** As in the original, which has two slots there and never offers more than a stack in either. */
    private static long roomIn(MassStorageBlockEntity storage) {
        return 2L * Math.min(FULL_STACK, storage.block().capacity() - storage.amount());
    }

    static Gauge stacks(SensorTarget target) {
        long amount = ReachedSlots.anyOf(target).stacks().filter(stack -> !stack.isEmpty()).count();
        return new Gauge(amount, ReachedSlots.on(target).count());
    }

    // Weight

    /** @param unit turns kilograms into what is shown */
    static Gauge weight(SensorTarget target, DoubleUnaryOperator unit) {
        boolean holdsMetal = target.block() instanceof CrucibleBlockEntity || target.block() instanceof LargeCrucibleBlockEntity;
        double kilograms = holdsMetal ? weightOfMetal(target) : ReachedSlots.on(target).stacks().mapToDouble(ContentReadings::weightOf).sum();
        return new Gauge((long) Math.min(HIGHEST, unit.applyAsDouble(kilograms)), HIGHEST);
    }

    /** What is in a crucible, in kilograms. */
    static double weightOfMetal(SensorTarget target) {
        return switch (target.block()) {
            case CrucibleBlockEntity crucible -> crucible.process().contents().weight();
            case LargeCrucibleBlockEntity crucible -> crucible.interior().process().contents().weight();
            case null, default -> 0;
        };
    }

    /** In kilograms. Things of unknown material weigh nothing. */
    static double weightOf(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Optional<Content> form = ItemContents.formOf(stack);
        // Ore weighs more than what can be made of it.
        double weight = form.map(content -> content.material().weightOf(content.form().weight()) + weightOf(content.form().byproducts()))
                .orElseGet(() -> weightOf(ItemContents.of(stack).orElse(List.of())));
        return weight * stack.getCount();
    }

    private static double weightOf(List<MaterialAmount> contents) {
        return contents.stream().mapToDouble(part -> MaterialCatalog.get().material(part.material()).weightOf(part.amount())).sum();
    }

    // Fluids

    static Gauge fluids(SensorTarget target, long litersPerUnit) {
        Gauge liters = fluids(target);
        return new Gauge(liters.value() / litersPerUnit, liters.maximum() / litersPerUnit);
    }

    private static Gauge fluids(SensorTarget target) {
        // Pipes cannot get into a sealed barrel, but sensors can.
        if (target.block() instanceof BarrelBlockEntity barrel) {
            return new Gauge(barrel.contents().amount(), ((BarrelBlock) barrel.getBlockState().getBlock()).capacity());
        }
        IFluidHandler tanks = tanksOf(target);
        if (tanks == null) return new Gauge(fluidInWorld(target), 0);
        long amount = 0;
        long capacity = 0;
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            amount += tanks.getFluidInTank(tank).getAmount();
            capacity += tanks.getTankCapacity(tank);
        }
        return new Gauge(amount, capacity);
    }

    private static @Nullable IFluidHandler tanksOf(SensorTarget target) {
        IFluidHandler tanks = target.level().getCapability(Capabilities.FluidHandler.BLOCK, target.pos(), target.side());
        return tanks == null && target.block() instanceof MultiblockMain main ? main.partFluids(target.touched(), target.side()) : tanks;
    }

    /** Only what a pump could take. Flowing water is nothing. */
    private static long fluidInWorld(SensorTarget target) {
        BlockState state = target.level().getBlockState(target.pos());
        if (state.getBlock() instanceof WorldFluidBlock fluid) return fluid.contents(state).getAmount();
        return state.getBlock() instanceof LiquidBlock && state.getFluidState().isSource() ? FluidType.BUCKET_VOLUME : 0;
    }
}
