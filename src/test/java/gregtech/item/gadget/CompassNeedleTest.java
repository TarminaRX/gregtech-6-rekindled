package gregtech.item.gadget;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The pictures of the original go around counterclockwise: 0 is up, 4 left, 8 down and 12 right. */
class CompassNeedleTest {
    private static final float SOUTH = 0;
    private static final float WEST = 90;
    private static final float NORTH = 180;

    @Test
    void pointsToTheNorthAndToWhereOneLooks() {
        assertEquals(0, CompassNeedle.north(NORTH));
        assertEquals(8, CompassNeedle.north(SOUTH));
        assertEquals(12, CompassNeedle.north(WEST));
        assertEquals(0, CompassNeedle.facing(NORTH));
        assertEquals(4, CompassNeedle.facing(WEST));
        assertEquals(CompassNeedle.north(-1000), CompassNeedle.north(-1000 + 360));
    }

    @Test
    void pointsToPlaces() {
        // The south is where z grows, and the east where x does.
        assertEquals(0, CompassNeedle.to(0, 100, SOUTH));
        assertEquals(8, CompassNeedle.to(0, -100, SOUTH));
        assertEquals(4, CompassNeedle.to(100, 0, SOUTH));
        assertEquals(0, CompassNeedle.to(-100, 0, WEST));
        assertEquals(12, CompassNeedle.to(0, -100, WEST));
    }

    @Test
    void trembleWhenItIsNear() {
        assertEquals(5, CompassNeedle.nervous(0, 0, 0, SOUTH, 21, step -> 1));
        assertEquals(1, CompassNeedle.nervous(0, 300, 90_000, SOUTH, 0, step -> 2) + 1);
        assertEquals(1, CompassNeedle.nervous(0, 10, 100, SOUTH, 3, step -> 2));
        assertEquals(15, CompassNeedle.nervous(0, 10, 100, SOUTH, 3, step -> 0));
        assertEquals(0, CompassNeedle.nervous(0, 10, 100, SOUTH, 4, step -> 2));
    }
}
