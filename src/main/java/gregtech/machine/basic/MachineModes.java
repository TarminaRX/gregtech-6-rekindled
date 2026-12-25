package gregtech.machine.basic;

import gregtech.machine.RelativeSide;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolTarget;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;

/**
 * What a screwdriver and a monkey wrench switch on a machine: whether it waits for empty slots, and which of its
 * automatic inputs and outputs are off.
 */
final class MachineModes {
    private static final int WAITS_FOR_EMPTY_OUTPUT = 1;
    private static final int FILLS_EMPTY_INPUTS_ONLY = 2;
    private static final int MODES = 4;

    private int mode;
    private boolean itemInputOff;
    private boolean itemOutputOff;
    private boolean fluidInputOff;
    private boolean fluidOutputOff;

    /** Only produce when the output is completely empty. */
    boolean waitsForEmptyOutput() {
        return (mode & WAITS_FOR_EMPTY_OUTPUT) != 0;
    }

    /** Only accept items in input slots that are empty. */
    boolean fillsEmptyInputsOnly() {
        return (mode & FILLS_EMPTY_INPUTS_ONLY) != 0;
    }

    boolean pullsItems() {
        return !itemInputOff;
    }

    boolean pushesItems() {
        return !itemOutputOff;
    }

    boolean pullsFluids() {
        return !fluidInputOff;
    }

    boolean pushesFluids() {
        return !fluidOutputOff;
    }

    /** The screwdriver goes through all four modes. */
    long cycle(UseOnContext context) {
        mode = (mode + 1) % MODES;
        ToolTarget.tell(context, "machine.separator");
        tellMode(context);
        return Hammerable.NORMAL_EFFORT;
    }

    /** The monkey wrench switches whatever the machine does by itself on the clicked side. Each costs a use. */
    long toggle(UseOnContext context, SideSettings sides, Direction facing) {
        Direction clicked = context.getClickedFace();
        long effort = 0;
        if (isAt(sides.autoInput(), facing, clicked)) {
            itemInputOff = !itemInputOff;
            ToolTarget.tell(context, key("item_input", itemInputOff));
            effort += Hammerable.NORMAL_EFFORT;
        }
        if (isAt(sides.autoOutput(), facing, clicked)) {
            itemOutputOff = !itemOutputOff;
            ToolTarget.tell(context, key("item_output", itemOutputOff));
            effort += Hammerable.NORMAL_EFFORT;
        }
        if (isAt(sides.fluids().autoInput(), facing, clicked)) {
            fluidInputOff = !fluidInputOff;
            ToolTarget.tell(context, key("fluid_input", fluidInputOff));
            effort += Hammerable.NORMAL_EFFORT;
        }
        if (isAt(sides.fluids().autoOutput(), facing, clicked)) {
            fluidOutputOff = !fluidOutputOff;
            ToolTarget.tell(context, key("fluid_output", fluidOutputOff));
            effort += Hammerable.NORMAL_EFFORT;
        }
        return effort;
    }

    /** What a magnifying glass reads. */
    void tell(UseOnContext context, SideSettings sides) {
        tellMode(context);
        if (sides.autoInput() != null) ToolTarget.tell(context, key("item_input", itemInputOff));
        if (sides.autoOutput() != null) ToolTarget.tell(context, key("item_output", itemOutputOff));
        if (sides.fluids().autoInput() != null) ToolTarget.tell(context, key("fluid_input", fluidInputOff));
        if (sides.fluids().autoOutput() != null) ToolTarget.tell(context, key("fluid_output", fluidOutputOff));
    }

    private void tellMode(UseOnContext context) {
        ToolTarget.tell(context, waitsForEmptyOutput() ? "machine.output_empty" : "machine.output_any");
        ToolTarget.tell(context, fillsEmptyInputsOnly() ? "machine.input_empty" : "machine.input_any");
    }

    private static boolean isAt(@Nullable RelativeSide side, Direction facing, Direction clicked) {
        return side != null && side.toDirection(facing) == clicked;
    }

    private static String key(String what, boolean off) {
        return "machine.auto_" + what + (off ? "_disabled" : "");
    }

    void save(CompoundTag tag) {
        if (mode != 0) tag.putByte("mode", (byte) mode);
        if (itemInputOff) tag.putBoolean("item_input_off", true);
        if (itemOutputOff) tag.putBoolean("item_output_off", true);
        if (fluidInputOff) tag.putBoolean("fluid_input_off", true);
        if (fluidOutputOff) tag.putBoolean("fluid_output_off", true);
    }

    void load(CompoundTag tag) {
        mode = tag.getByte("mode") % MODES;
        itemInputOff = tag.getBoolean("item_input_off");
        itemOutputOff = tag.getBoolean("item_output_off");
        fluidInputOff = tag.getBoolean("fluid_input_off");
        fluidOutputOff = tag.getBoolean("fluid_output_off");
    }
}
