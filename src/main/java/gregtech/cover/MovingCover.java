package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Pushes something out of the block or pulls it in, and lets nothing pass in the other direction. */
abstract class MovingCover extends FittingCover {
    private static final int OUT = 0;
    private static final int IN = 1;

    private final List<CoverPicture> out;
    private final List<CoverPicture> in;

    /** @param folder below {@code textures/block/cover} */
    MovingCover(String folder) {
        out = List.of(CoverPicture.of(folder + "/out"));
        in = List.of(CoverPicture.of(folder + "/in"));
    }

    static boolean pullsIn(CoverSide side) {
        return side.design() != OUT;
    }

    static void pullIn(CoverSide side, boolean in) {
        side.setDesign(in ? IN : OUT);
    }

    /** What turns it around. */
    ToolProperties turningTool() {
        return ToolTypes.SCREWDRIVER;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool != turningTool()) return 0;
        pullIn(side, !pullsIn(side) || onlyPullsIn(side));
        return SMALL_EFFORT;
    }

    /** Whether the block pushes everything out by itself anyway. */
    boolean onlyPullsIn(CoverSide side) {
        return false;
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected boolean guards() {
        return true;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return design == OUT ? out : in;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return switch (face) {
            case FRONT -> onBase(surface(design));
            // Seen from behind it moves the other way.
            case BACK -> onBase(surface(design == OUT ? IN : OUT));
            case EDGE -> holder(design);
        };
    }
}
