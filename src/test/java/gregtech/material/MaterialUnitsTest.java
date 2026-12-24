package gregtech.material;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static gregtech.material.MaterialUnits.MILLIBUCKETS_PER_MOLTEN_UNIT;
import static gregtech.material.MaterialUnits.Rounding.DOWN;
import static gregtech.material.MaterialUnits.Rounding.UP;
import static gregtech.material.MaterialUnits.UNIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MaterialUnitsTest {

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 18, 20, 24, 25, 32, 36, 72, 144, 1000})
    void aUnitDividesEvenlyByEverythingRecipesNeed(int divisor) {
        assertEquals(0, UNIT % divisor);
    }

    @Test
    void convertsBetweenUnitsAndFluid() {
        assertEquals(144, MaterialUnits.convert(UNIT, UNIT, MILLIBUCKETS_PER_MOLTEN_UNIT, DOWN));
        assertEquals(16, MaterialUnits.convert(UNIT / 9, UNIT, MILLIBUCKETS_PER_MOLTEN_UNIT, DOWN));
        assertEquals(UNIT, MaterialUnits.convert(1000, 1000, UNIT, DOWN));
    }

    @Test
    void roundsInTheRequestedDirection() {
        assertEquals(3, MaterialUnits.convert(10, 3, 1, DOWN));
        assertEquals(4, MaterialUnits.convert(10, 3, 1, UP));
        assertEquals(3, MaterialUnits.convert(9, 3, 1, UP));
    }

    @Test
    void keepsTheEdgeCasesOfTheOriginal() {
        assertEquals(0, MaterialUnits.convert(5, 10, 0, DOWN));
        assertEquals(5, MaterialUnits.convert(5, 0, 10, DOWN));
        assertEquals(0, MaterialUnits.convert(-5, 1, 10, DOWN));
    }

    @Test
    void reportsOverflowInsteadOfReturningNonsense() {
        assertThrows(ArithmeticException.class, () -> MaterialUnits.convert(Long.MAX_VALUE, 1, 2, DOWN));
    }
}
