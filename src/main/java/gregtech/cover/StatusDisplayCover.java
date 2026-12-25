package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Has a lamp for everything a machine can tell, and a switch for it. A chisel moves them to the other end.
 *
 * <p>In the design, the lowest bits are the lamps that are lit, those above the ones that are there, and the highest one
 * where they are.
 */
public final class StatusDisplayCover extends FittingCover {
    private static final int LAMPS = 4;
    private static final int SWITCH = 3;
    private static final int UPPER = 1 << 2 * LAMPS;
    private static final long CHISEL_EFFORT = 100;
    private static final double SWITCH_LEFT = 10 / 16.0;
    private static final double SWITCH_HEIGHT = 4 / 16.0;

    @Override
    protected boolean fits(CoverSide side) {
        return Machines.statusOf(side.host()) != null || Machines.switchOf(side.host()) != null;
    }

    @Override
    protected void onRemoved(CoverSide side) {
        Switchable machine = Machines.switchOf(side.host());
        if (machine != null) machine.switchOn(true);
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void afterBlock(CoverSide side, long time) {
        int design = side.design() & UPPER;
        MachineStatus status = Machines.statusOf(side.host());
        if (status != null) {
            boolean[] lit = {status.couldWork(), status.hasPower(), status.isWorking()};
            for (int lamp = 0; lamp < Math.min(lit.length, status.answers()); lamp++) design |= lamp(lamp, lit[lamp]);
        }
        Switchable machine = Machines.switchOf(side.host());
        if (machine != null) design |= lamp(SWITCH, machine.isSwitchedOn());
        side.setDesign(design);
    }

    private static int lamp(int number, boolean isLit) {
        return 1 << LAMPS + number | (isLit ? 1 << number : 0);
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        Switchable machine = Machines.switchOf(side.host());
        if (machine == null || context.getClickedFace() != side.side()) return false;
        Buttons where = Buttons.clicked(context);
        boolean isOnSwitch = where.right() >= SWITCH_LEFT
                && ((side.design() & UPPER) == 0 ? where.down() >= 1 - SWITCH_HEIGHT : where.down() <= SWITCH_HEIGHT);
        if (isOnSwitch && !player.level().isClientSide) machine.switchOn(!machine.isSwitchedOn());
        return isOnSwitch;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.CHISEL) return LEAVE_TO_BLOCK;
        side.setDesign(side.design() ^ UPPER);
        return CHISEL_EFFORT;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        String folder = "statusdisplay/" + ((design & UPPER) == 0 ? "bottom" : "top");
        List<CoverPicture> pictures = new ArrayList<>(List.of(CoverPicture.of(folder + "/base")));
        for (int lamp = 0; lamp < LAMPS; lamp++) {
            if ((design & 1 << LAMPS + lamp) == 0) continue;
            String name = folder + "/" + (lamp + 1) + ((design & 1 << lamp) == 0 ? "_off" : "_on");
            pictures.add(lamp == SWITCH ? CoverPicture.of(name) : CoverPicture.glowing(name));
        }
        return pictures;
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("chisel"));
    }
}
