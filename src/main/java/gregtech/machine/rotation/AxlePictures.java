package gregtech.machine.rotation;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;

/** Which picture shows how an axle turns. */
public final class AxlePictures {
    private AxlePictures() {}

    /**
     * The name of a texture. This is the table of the original, down to its irregularities.
     *
     * @param side the side of the axle that is looked at
     * @param axis the direction the axle lies in
     */
    public static String on(Direction side, Axis axis, AxleRotation rotation) {
        boolean isEnd = side.getAxis() == axis;
        boolean movesAcross = axis == Axis.Y || axis == Axis.Z && side.getAxis() == Axis.Y;
        if (rotation == AxleRotation.NONE) return isEnd ? "end" : movesAcross ? "horizontal" : "vertical";

        // Some sides show the same movement from the other side.
        boolean isReversed = isEnd && side.getAxisDirection() == AxisDirection.POSITIVE
                || axis == Axis.Z && (side == Direction.UP || side == Direction.EAST)
                || axis == Axis.X && side == Direction.NORTH;
        boolean clockwise = rotation == AxleRotation.CLOCKWISE != isReversed;
        if (isEnd) return clockwise ? "end_clockwise" : "end_counterclockwise";
        if (movesAcross) return clockwise ? "right" : "left";
        return clockwise ? "down" : "up";
    }
}
