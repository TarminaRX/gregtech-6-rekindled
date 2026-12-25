package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Consumer;

/**
 * A conveyor for one slot. A screwdriver sets which one: from 0 on it is the slot to put into, and below that the one to
 * take from. Pipes and hoppers only reach some slots from a side, but this one is reached whatever the side.
 */
public final class RobotArmCover extends ConveyorCover {
    private static final long SETTING_EFFORT = 200;
    private static final int FIRST_SLOT_TO_TAKE_FROM = -1;

    public RobotArmCover(int tier) {
        super(tier, "robotarm");
    }

    @Override
    ToolProperties turningTool() {
        return ToolTypes.MONKEY_WRENCH;
    }

    /** The slots of an item pipe are all the same, so it is always about one of the block in front. */
    @Override
    protected void onPlaced(CoverSide side) {
        super.onPlaced(side);
        if (onlyPullsIn(side)) side.setValue(FIRST_SLOT_TO_TAKE_FROM);
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SCREWDRIVER) {
            int highest = onlyPullsIn(side) ? FIRST_SLOT_TO_TAKE_FROM : Short.MAX_VALUE;
            side.setValue(Math.clamp(side.value() + (context.isSecondaryUseActive() ? -1L : 1L), Short.MIN_VALUE, highest));
            tellSlot(side, context);
            return SETTING_EFFORT;
        }
        if (tool == ToolTypes.MAGNIFYING_GLASS) {
            tellSlot(side, context);
            return ToolTarget.LOOKING;
        }
        return super.useTool(side, tool, context);
    }

    private static void tellSlot(CoverSide side, UseOnContext context) {
        if (takesFromSlot(side)) ToolTarget.tell(context, "cover.takes_from_slot", slot(side));
        else ToolTarget.tell(context, "cover.puts_into_slot", slot(side));
    }

    private static boolean takesFromSlot(CoverSide side) {
        return side.value() < 0;
    }

    private static int slot(CoverSide side) {
        return takesFromSlot(side) ? -1 - side.value() : side.value();
    }

    @Override
    void move(CoverSide side) {
        // The slot belongs to where the stack comes from or goes to, which may be either of the two blocks.
        boolean isSlotHere = takesFromSlot(side) != pullsIn(side);
        IItemHandler here = isSlotHere ? side.onHost(Capabilities.ItemHandler.BLOCK, null) : side.items();
        IItemHandler there = isSlotHere ? side.itemsInFront() : side.inFront(Capabilities.ItemHandler.BLOCK, null);
        // Not everything has slots without a side.
        if (here == null) here = side.items();
        if (there == null) there = side.itemsInFront();
        move(side, here, isSlotHere ? slot(side) : StackMover.ANY_SLOT, there, isSlotHere ? StackMover.ANY_SLOT : slot(side));
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("robot_arm"));
        lines.accept(line("monkey_wrench"));
    }
}
