package gregtech.machine.sensor;

import gregtech.machine.MachineBlock;
import gregtech.machine.RelativeSide;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.multiblock.MultiblockMain;
import gregtech.machine.storage.ContainerBlockEntity;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The slots of a block that a sensor reads.
 *
 * <p>Half of a double chest counts by itself, as in the original.
 */
record ReachedSlots(IItemHandler items, int[] numbers) {
    private static final int FULL_STACK = 64;

    private static ReachedSlots allOf(@Nullable IItemHandler items) {
        IItemHandler found = items == null ? EmptyItemHandler.INSTANCE : items;
        return new ReachedSlots(found, IntStream.range(0, found.getSlots()).toArray());
    }

    /** Those on the measured side. */
    static ReachedSlots on(SensorTarget target) {
        return switch (target.block()) {
            case BasicMachineBlockEntity machine -> on(machine, target);
            case WorldlyContainer container -> new ReachedSlots(new InvWrapper(container), container.getSlotsForFace(target.side()));
            case Container container -> allOf(new InvWrapper(container));
            case null, default -> {
                IItemHandler items = target.level().getCapability(Capabilities.ItemHandler.BLOCK, target.pos(), target.side());
                yield allOf(items == null && target.block() instanceof MultiblockMain main ? main.partItems(target.touched(), target.side()) : items);
            }
        };
    }

    /** All slots if there are none on the measured side. */
    static ReachedSlots anyOf(SensorTarget target) {
        ReachedSlots onSide = on(target);
        if (onSide.count() > 0) return onSide;
        return switch (target.block()) {
            case BasicMachineBlockEntity machine -> of(machine, true, true);
            case Container container -> allOf(new InvWrapper(container));
            case ContainerBlockEntity container -> allOf(container.inventory());
            case null, default -> allOf(target.level().getCapability(Capabilities.ItemHandler.BLOCK, target.pos(), null));
        };
    }

    /** Pipes see all slots of a machine on every side, but only get into some of them. */
    private static ReachedSlots on(BasicMachineBlockEntity machine, SensorTarget target) {
        BasicMachineBlock block = (BasicMachineBlock) machine.getBlockState().getBlock();
        RelativeSide side = RelativeSide.of(machine.getBlockState().getValue(MachineBlock.FACING), target.side());
        Set<RelativeSide> inputs = block.sides().inputs();
        Set<RelativeSide> outputs = block.sides().outputs();
        return of(machine, inputs.contains(side), outputs.contains(side));
    }

    private static ReachedSlots of(BasicMachineBlockEntity machine, boolean inputs, boolean outputs) {
        IntStream numbers = IntStream.range(0, machine.inventory().getSlots())
                .filter(slot -> inputs && machine.inventory().isInput(slot) || outputs && machine.inventory().isOutput(slot));
        return new ReachedSlots(machine.inventory(), numbers.toArray());
    }

    int count() {
        return numbers.length;
    }

    Stream<ItemStack> stacks() {
        return IntStream.of(numbers).mapToObj(items::getStackInSlot);
    }

    /** How many items fit in, if 64 of a kind are a stack. */
    long room() {
        return IntStream.of(numbers).mapToLong(slot -> {
            int limit = items.getSlotLimit(slot);
            return limit == Item.ABSOLUTE_MAX_STACK_SIZE ? FULL_STACK : limit;
        }).sum();
    }
}
