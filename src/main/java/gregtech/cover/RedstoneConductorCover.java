package gregtech.cover;

import net.minecraft.core.Direction;

import java.util.List;

/** Leads redstone through a block, from the covers that accept it to those that emit it. */
public final class RedstoneConductorCover extends FittingCover {
    private static final int STRENGTH = 15;
    /** Set while the blocks around still have to hear of a new signal. */
    private static final int HAS_NEWS = 16;

    private final boolean accepts;
    private final List<CoverPicture> picture;

    public RedstoneConductorCover(boolean accepts) {
        this.accepts = accepts;
        this.picture = List.of(CoverPicture.of("redstoneconductor/" + (accepts ? "in" : "out")));
    }

    @Override
    protected void onPlaced(CoverSide side) {
        onNeighbourChanged(side);
    }

    @Override
    protected void onNeighbourChanged(CoverSide side) {
        if (accepts) return;
        int strongest = 0;
        for (Direction direction : Direction.values()) {
            CoverSide other = side.covers().at(direction);
            if (other != null && other.cover() instanceof RedstoneConductorCover cover && cover.accepts) {
                strongest = Math.max(strongest, other.signalInFront());
            }
        }
        if ((side.value() & STRENGTH) != strongest) side.setValue(strongest | HAS_NEWS);
    }

    @Override
    protected boolean ticks() {
        return !accepts;
    }

    /** Not at once, because two blocks that lead redstone to each other would never come to an end. */
    @Override
    protected void afterBlock(CoverSide side, long time) {
        if ((side.value() & HAS_NEWS) == 0) return;
        side.setValue(side.value() & STRENGTH);
        side.updateNeighbours();
    }

    @Override
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        return accepts || isStrong ? withoutCover : side.value() & STRENGTH;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return picture;
    }
}
