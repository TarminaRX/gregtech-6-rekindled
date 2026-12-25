package gregtech.cover;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/**
 * Where a cover was clicked, as whoever looks at it sees it.
 *
 * @param right from the left edge, from 0 to 1
 * @param down  from the upper edge, from 0 to 1
 */
record Buttons(double right, double down) {
    private static final double PIXEL = 1 / 16.0;
    private static final int STRENGTHS = 16;

    static Buttons clicked(UseOnContext context) {
        Direction face = context.getClickedFace();
        Vec3 hit = context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos()));
        Direction.Axis across = face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        double right = face == Direction.NORTH || face == Direction.EAST ? 1 - hit.get(across) : hit.get(across);
        double down = face == Direction.UP ? hit.z : face == Direction.DOWN ? 1 - hit.z : 1 - hit.y;
        return new Buttons(right, down);
    }

    /** What a click makes of a number: one less or more below, and each of its four bits above. Next to the buttons it is -1. */
    int pressed(int number) {
        double x = right / PIXEL;
        double y = down / PIXEL;
        if (y >= 1 && y <= 4) {
            if (x >= 1 && x <= 4) return Math.floorMod(number - 1, STRENGTHS);
            return x >= 12 && x <= 15 ? (number + 1) % STRENGTHS : -1;
        }
        if (y < 9 || y > 12 || x < 2 || x > 14) return -1;
        return number ^ (x <= 5 ? 8 : x <= 8 ? 4 : x <= 11 ? 2 : 1);
    }

    /** The place in a grid of 4 by 4, counted by rows. */
    int inGrid() {
        return Math.clamp((int) (right * 4), 0, 3) + 4 * Math.clamp((int) (down * 4), 0, 3);
    }
}
