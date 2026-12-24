package gregtech.machine.melting;

import gregtech.machine.melting.MoldProcess.Casting;
import gregtech.machine.melting.MoldProcess.State;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoldProcessTest {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final long ROOM = 293;
    private static final int INGOT = 0b01110_01110_01110_01110_01110;
    private static final Material BRONZE = MaterialCatalog.get().material("Bronze");

    private final MoldProcess mold = new MoldProcess(MaterialCatalog.get().material("Ceramic"), false);

    @Test
    void shapesMakeWhatTheyDoInTheOriginal() {
        assertTrue(MoldShapes.formOf(MoldShapes.UNCARVED).isEmpty());
        assertEquals("ingot", formOf(INGOT));
        assertEquals("plate", formOf((1 << MoldShapes.SQUARES) - 1));
        assertEquals("stickLong", formOf(0b10000_01000_00100_00010_00001));
        // Everything else makes nuggets.
        assertEquals("nugget", formOf(0b10001_00000_00000_00000_00001));
        assertEquals(3 * (UNIT / 9), MoldShapes.amountFor(0b10001_00000_00000_00000_00001));
        assertEquals(UNIT, MoldShapes.amountFor(INGOT));
    }

    @Test
    void turningAShapeDoesNotChangeWhatItMakes() {
        int turned = MoldShapes.rotate(INGOT);
        assertEquals(0b00000_11111_11111_11111_00000, turned);
        assertEquals("ingot", formOf(turned));
        // The original moves the corner 0 to 4 and the next square 1 to 9.
        assertEquals(1 << 4 | 1 << 9, MoldShapes.rotate(0b11));
        int fullCircle = 0b11;
        for (int i = 0; i < 4; i++) fullCircle = MoldShapes.rotate(fullCircle);
        assertEquals(0b11, fullCircle);
    }

    @Test
    void takesExactlyWhatItNeeds() {
        assertEquals(0, fill(4 * UNIT), "An uncarved mold takes nothing");
        mold.setShape(INGOT);
        assertEquals(0, fill(UNIT - 1));
        assertEquals(UNIT, fill(4 * UNIT));
        assertEquals(0, fill(4 * UNIT), "It is full already");
    }

    @Test
    void refusesWhatHasNoItem() {
        mold.setShape(INGOT);
        assertEquals(0, mold.fill(BRONZE, UNIT, 1400, (form, material) -> false));
    }

    /** From 1400 K it takes 9 ticks of 5 K to get below the 1357 K at which bronze melts. */
    @Test
    void coolsUntilThePieceIsSolid() {
        mold.setShape(INGOT);
        fill(UNIT);
        for (int i = 0; i < 8; i++) assertEquals(State.MOLTEN, mold.cool(ROOM));
        assertEquals(State.SOLID, mold.cool(ROOM));
        assertEquals(1355, mold.temperature());
        Casting casting = mold.takeCasting().orElseThrow();
        assertEquals("ingot", casting.form().name());
        assertEquals(BRONZE, casting.material());
        assertEquals(1, casting.count());
        assertTrue(mold.takeCasting().isEmpty());
        mold.empty(ROOM);
        assertEquals(State.EMPTY, mold.cool(ROOM));
    }

    @Test
    void nuggetsComeOutOneForEachSquare() {
        mold.setShape(0b10001_00000_00000_00000_00001);
        fill(UNIT);
        while (mold.cool(ROOM) != State.SOLID) assertTrue(mold.temperature() > ROOM);
        assertEquals(3, mold.takeCasting().orElseThrow().count());
    }

    @Test
    void metalThatIsTooHotDestroysTheMold() {
        MoldProcess stone = new MoldProcess(MaterialCatalog.get().material("Stone"), false);
        stone.setShape(INGOT);
        stone.fill(BRONZE, UNIT, 1400, (form, material) -> true);
        assertEquals(State.MOLD_MELTED, stone.cool(ROOM));
    }

    private long fill(long available) {
        return mold.fill(BRONZE, available, 1400, (form, material) -> true);
    }

    private static String formOf(int shape) {
        return MoldShapes.formOf(shape).orElseThrow().name();
    }
}
