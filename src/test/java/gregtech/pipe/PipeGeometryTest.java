package gregtech.pipe;

import gregtech.pipe.PipeGeometry.Box;
import gregtech.pipe.PipeGeometry.Surface;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipeGeometryTest {
    @Test
    void lonelyPipesAreHollowOnAllSides() {
        for (PipeSize size : PipeSize.values()) {
            List<Box> boxes = PipeGeometry.boxes(size.diameter(), 0);
            assertEquals(1, boxes.size());
            assertEquals(6, boxes.getFirst().faces().size());
            assertTrue(boxes.getFirst().faces().values().stream().allMatch(Surface.OPEN_END::equals));
        }
    }

    @Test
    void anArmReachesTheSideOfTheBlock() {
        List<Box> boxes = PipeGeometry.boxes(8, PipeArms.arm(Direction.EAST, 8, false));
        Box arm = boxes.getFirst();
        assertEquals(List.of(12F, 4F, 4F, 16F, 12F, 12F), List.of(arm.fromX(), arm.fromY(), arm.fromZ(), arm.toX(), arm.toY(), arm.toZ()));
        assertEquals(Surface.OPEN_END, arm.faces().get(Direction.EAST));
        assertFalse(arm.faces().containsKey(Direction.WEST));
        assertEquals(Direction.EAST, arm.blockSideOf(Direction.EAST));
        assertNull(arm.blockSideOf(Direction.UP));

        Box middle = boxes.getLast();
        assertFalse(middle.faces().containsKey(Direction.EAST));
        assertEquals(Surface.SIDE, middle.faces().get(Direction.WEST));
    }

    /** Behind a thinner arm the middle still shows, and where the next pipe goes on there is no end to see. */
    @Test
    void thinArmsLeaveTheMiddleVisible() {
        List<Box> boxes = PipeGeometry.boxes(12, PipeArms.arm(Direction.DOWN, 4, true));
        assertEquals(List.of(6F, 0F, 6F), List.of(boxes.getFirst().fromX(), boxes.getFirst().fromY(), boxes.getFirst().fromZ()));
        assertFalse(boxes.getFirst().faces().containsKey(Direction.DOWN));
        assertEquals(Surface.SIDE, boxes.getLast().faces().get(Direction.DOWN));
    }

    @Test
    void hugePipesAreBlocksWithOpenEnds() {
        List<Box> boxes = PipeGeometry.boxes(16, PipeArms.arm(Direction.NORTH, 16, true));
        assertEquals(1, boxes.size());
        Map<Direction, Surface> faces = boxes.getFirst().faces();
        assertEquals(Surface.OPEN_END, faces.get(Direction.NORTH));
        assertEquals(Surface.SIDE, faces.get(Direction.SOUTH));
        assertEquals(EnumSet.allOf(Direction.class), faces.keySet());
    }

    @Test
    void allSidesFitIntoOneNumber() {
        int arms = 0;
        for (Direction side : Direction.values()) arms |= PipeArms.arm(side, 4 + 2 * side.ordinal(), side.ordinal() % 2 == 0);
        for (Direction side : Direction.values()) {
            assertEquals(4 + 2 * side.ordinal(), PipeArms.width(arms, side));
            assertEquals(side.ordinal() % 2 == 0, PipeArms.isEndHidden(arms, side));
        }
    }
}
