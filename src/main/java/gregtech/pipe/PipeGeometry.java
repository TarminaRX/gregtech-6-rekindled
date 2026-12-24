package gregtech.pipe;

import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The boxes that a pipe is made of: one in the middle and an arm to every side it is connected to. */
public final class PipeGeometry {
    private static final int BLOCK = 16;

    /** What a face of a box shows. */
    public enum Surface { SIDE, OPEN_END }

    /**
     * A box in sixteenths of a block.
     *
     * @param faces the faces that can be seen
     */
    public record Box(float fromX, float fromY, float fromZ, float toX, float toY, float toZ, Map<Direction, Surface> faces) {
        /** The side of the block that a face lies on, so that a solid neighbour hides it, or null if it is further in. */
        public @Nullable Direction blockSideOf(Direction face) {
            boolean onSide = switch (face) {
                case DOWN -> fromY == 0;
                case UP -> toY == BLOCK;
                case NORTH -> fromZ == 0;
                case SOUTH -> toZ == BLOCK;
                case WEST -> fromX == 0;
                case EAST -> toX == BLOCK;
            };
            return onSide ? face : null;
        }
    }

    private PipeGeometry() {}

    /**
     * @param diameter in sixteenths of a block
     * @param arms     see {@link PipeArms}
     */
    public static List<Box> boxes(int diameter, int arms) {
        List<Box> boxes = new ArrayList<>();
        Map<Direction, Surface> middle = new EnumMap<>(Direction.class);
        for (Direction side : ConnectorBlock.SIDES) {
            int width = PipeArms.width(arms, side);
            // A pipe as wide as a block has no room for arms. One without connections shows that it is hollow.
            if (diameter == BLOCK) {
                middle.put(side, width > 0 || arms == 0 ? Surface.OPEN_END : Surface.SIDE);
            } else if (width < diameter) {
                middle.put(side, arms == 0 ? Surface.OPEN_END : Surface.SIDE);
            }
            if (width > 0 && diameter < BLOCK) boxes.add(arm(diameter, width, side, PipeArms.isEndHidden(arms, side)));
        }
        float start = (BLOCK - diameter) / 2F;
        float end = BLOCK - start;
        boxes.add(new Box(start, start, start, end, end, end, middle));
        return boxes;
    }

    private static Box arm(int diameter, int width, Direction side, boolean hiddenEnd) {
        Map<Direction, Surface> faces = new EnumMap<>(Direction.class);
        for (Direction face : ConnectorBlock.SIDES) {
            if (face.getAxis() != side.getAxis()) faces.put(face, Surface.SIDE);
        }
        if (!hiddenEnd) faces.put(side, Surface.OPEN_END);
        float middle = (BLOCK - diameter) / 2F;
        float start = (BLOCK - width) / 2F;
        float end = BLOCK - start;
        return new Box(
                lower(side, Direction.WEST, Direction.EAST, start, middle), lower(side, Direction.DOWN, Direction.UP, start, middle),
                lower(side, Direction.NORTH, Direction.SOUTH, start, middle), upper(side, Direction.WEST, Direction.EAST, end, middle),
                upper(side, Direction.DOWN, Direction.UP, end, middle), upper(side, Direction.NORTH, Direction.SOUTH, end, middle),
                faces);
    }

    /** Where an arm begins along the axis between two sides. */
    private static float lower(Direction side, Direction low, Direction high, float across, float middle) {
        if (side == low) return 0;
        return side == high ? BLOCK - middle : across;
    }

    private static float upper(Direction side, Direction low, Direction high, float across, float middle) {
        if (side == low) return middle;
        return side == high ? BLOCK : across;
    }
}
