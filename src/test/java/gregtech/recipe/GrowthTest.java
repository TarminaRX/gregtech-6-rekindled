package gregtech.recipe;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GrowthTest {
    private static final Map<String, Integer> KNOWN = Map.of("wood", 5, "food", 3);

    @Test
    void moreRecipesAreWelcomeButNoneMayGetLost() {
        assertDoesNotThrow(() -> Growth.check(KNOWN, KNOWN, 10, 10));
        assertDoesNotThrow(() -> Growth.check(KNOWN, Map.of("food", 3), 10, 15));
        assertDoesNotThrow(() -> Growth.check(KNOWN, Map.of("food", 6), 10, 12), "What waited for wood can wait for food next");
        assertThrows(AssertionError.class, () -> Growth.check(KNOWN, Map.of("wood", 6, "food", 3), 10, 9), "One stopped working");
        assertThrows(AssertionError.class, () -> Growth.check(KNOWN, Map.of("wood", 5), 10, 10), "Three are gone");
        assertThrows(AssertionError.class, () -> Growth.checkMissing(KNOWN, Map.of("wood", 9)));
        assertThrows(AssertionError.class, () -> Growth.atLeast(10, 9, "things"));
    }
}
