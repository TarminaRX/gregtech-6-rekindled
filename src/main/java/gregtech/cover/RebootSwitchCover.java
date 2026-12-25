package gregtech.cover;

import java.util.List;

/** Keeps a machine that does nothing switched off, but gives it a chance to start every few minutes. */
public final class RebootSwitchCover extends FittingCover {
    private static final int TICKS_PER_MINUTE = 1200;
    private static final int CHANCE = 10;

    private final int interval;
    private final List<CoverPicture> picture;

    public RebootSwitchCover(int minutes) {
        interval = minutes * TICKS_PER_MINUTE;
        picture = List.of(CoverPicture.of("autotimerswitch/" + interval + "/circuit"));
    }

    @Override
    protected boolean fits(CoverSide side) {
        return Machines.switchOf(side.host()) != null;
    }

    @Override
    protected void onPlaced(CoverSide side) {
        switchOn(side, true);
    }

    @Override
    protected void onRemoved(CoverSide side) {
        switchOn(side, true);
    }

    /** As in the original, any change next to it is a chance as well. */
    @Override
    protected void onNeighbourChanged(CoverSide side) {
        switchOn(side, true);
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void beforeBlock(CoverSide side, long time) {
        MachineStatus status = Machines.statusOf(side.host());
        switchOn(side, status != null && status.isWorking() || time % interval >= interval - CHANCE);
    }

    private static void switchOn(CoverSide side, boolean on) {
        Switchable machine = Machines.switchOf(side.host());
        if (machine != null && machine.isSwitchedOn() != on) machine.switchOn(on);
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return picture;
    }
}
