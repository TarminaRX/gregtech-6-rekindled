package gregtech.cover;

import gregtech.tool.ToolProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.function.Consumer;

/** Turns the machine it hangs on on and off. Without it, the machine runs. */
public final class MachineSwitchCover extends RedstoneCover {
    public enum Kind {
        /** While there is a signal. */
        REDSTONE("redstoneswitch"),
        /** The same, but it always finishes what it began. */
        REDSTONE_AND_FINISH("autoredstoneswitch"),
        /** While there is something to do, whatever the signal is. */
        AUTOMATIC("autoswitch");

        private final String folder;

        Kind(String folder) {
            this.folder = folder;
        }
    }

    private final Kind kind;

    public MachineSwitchCover(Kind kind) {
        super(kind.folder + "/circuit", "machine");
        this.kind = kind;
    }

    @Override
    protected boolean fits(CoverSide side) {
        return Machines.switchOf(side.host()) != null && (kind != Kind.AUTOMATIC || CoverHosts.canWork(side) && Machines.statusOf(side.host()) != null);
    }

    @Override
    protected void onRemoved(CoverSide side) {
        Switchable machine = Machines.switchOf(side.host());
        if (machine != null) machine.switchOn(true);
    }

    @Override
    void update(CoverSide side) {
        Switchable machine = Machines.switchOf(side.host());
        if (machine != null && machine.isSwitchedOn() != shouldRun(side)) machine.switchOn(!machine.isSwitchedOn());
    }

    private boolean shouldRun(CoverSide side) {
        MachineStatus status = Machines.statusOf(side.host());
        return switch (kind) {
            case REDSTONE -> isWanted(side);
            case REDSTONE_AND_FINISH -> status != null && status.isWorking() && !status.hasSucceeded() || isWanted(side);
            case AUTOMATIC -> status != null && (status.couldWork() || status.isWorking());
        };
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        return kind == Kind.AUTOMATIC ? LEAVE_TO_BLOCK : super.useTool(side, tool, context);
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        if (kind == Kind.AUTOMATIC) lines.accept(line("usable"));
        else super.describe(stack, lines);
    }
}
