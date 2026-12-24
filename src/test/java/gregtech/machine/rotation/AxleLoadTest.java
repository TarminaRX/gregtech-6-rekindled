package gregtech.machine.rotation;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AxleLoadTest {
    @Test
    void breaksWhenItIsTooFastOrCarriesTooMuch() {
        AxleLoad load = new AxleLoad(64, 4);
        assertTrue(load.carry(64, 4));
        load.tick();
        assertEquals(256, load.energyLastTick());
        assertTrue(load.carry(-64, 3));
        assertTrue(load.carry(-64, 1));
        assertFalse(load.carry(-64, 1), "Everything within one tick counts together");
        load.tick();
        assertFalse(load.carry(65, 1));
        load.tick();
        assertFalse(load.carry(-65, 0), "Even if nothing uses it");
    }

    /** The original's {@code aSpeed < 0 ? 1+(aSide & 1) : 2-(aSide & 1)}, where 1 is clockwise. */
    @Test
    void turnsLikeTheOriginal() {
        for (int side = 0; side < 6; side++) {
            for (long speed : new long[] {-16, 16}) {
                AxleLoad load = new AxleLoad(64, 4);
                load.turn((side & 1) == 1, speed);
                assertEquals((speed < 0 ? 1 + (side & 1) : 2 - (side & 1)) == 2, load.isCounterclockwise());
            }
        }
    }

    @Test
    void needsATickToGetGoingAndStopsByItself() {
        AxleLoad load = new AxleLoad(64, 4);
        assertFalse(load.isReady());
        for (int tick = 0; tick < 10; tick++) load.tick();
        assertTrue(load.isReady());
        assertFalse(load.turn(true, 16));
        load.carry(16, 1);
        load.tick();
        assertTrue(load.turn(true, 16));
        load.tick();
        assertFalse(load.isTurning(), "Nothing went through, so it stands still");
    }

    @Test
    void goesOnTurningForAMomentAfterLoading() {
        AxleLoad load = new AxleLoad(64, 4);
        load.load(true, false);
        for (int tick = 0; tick < 5; tick++) {
            load.tick();
            assertTrue(load.isTurning());
        }
        load.tick();
        assertFalse(load.isTurning());
    }

    /** The table {@code Textures.BlockIcons.AXLES} of the original, by axis, side and rotation. */
    @Test
    void picturesAreThoseOfTheOriginal() {
        String[] across = {"horizontal right left", "horizontal left right"};
        String[] along = {"vertical down up", "vertical up down"};
        String[] end = {"end end_clockwise end_counterclockwise", "end end_counterclockwise end_clockwise"};
        Map<Axis, String[]> table = Map.of(
                Axis.Z, new String[] {across[0], across[1], end[0], end[1], along[0], along[1]},
                Axis.Y, new String[] {end[0], end[1], across[0], across[0], across[0], across[0]},
                Axis.X, new String[] {along[0], along[0], along[1], along[0], end[0], end[1]});
        table.forEach((axis, sides) -> {
            for (Direction side : Direction.values()) {
                String[] expected = sides[side.ordinal()].split(" ");
                for (AxleRotation rotation : AxleRotation.values()) {
                    assertEquals(expected[rotation.ordinal()], AxlePictures.on(side, axis, rotation), side + " of " + axis + " " + rotation);
                }
            }
        });
    }
}
