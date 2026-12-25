package gregtech.block.tree;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Maples change colour in autumn and blue spruces are decorated at Christmas, by the original's dates. */
class SeasonalLeavesTest {
    @Test
    void maplesFollowTheMonths() {
        assertEquals(Optional.empty(), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2026, 8, 31)));
        assertEquals(Optional.of("_yellow"), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2026, 9, 1)));
        assertEquals(Optional.of("_orange"), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2026, 10, 15)));
        assertEquals(Optional.of("_red"), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2026, 11, 30)));
        assertEquals(Optional.of("_brown"), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2026, 12, 25)));
        assertEquals(Optional.of("_brown"), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2027, 1, 31)));
        assertEquals(Optional.empty(), SeasonalLeaves.suffix(TreeTypes.MAPLE, LocalDate.of(2027, 2, 1)));
    }

    @Test
    void blueSprucesAreDecoratedAtChristmasAndInLateJuly() {
        assertEquals(Optional.empty(), SeasonalLeaves.suffix(TreeTypes.BLUE_SPRUCE, LocalDate.of(2026, 12, 4)));
        assertEquals(Optional.of("_christmas"), SeasonalLeaves.suffix(TreeTypes.BLUE_SPRUCE, LocalDate.of(2026, 12, 5)));
        assertEquals(Optional.empty(), SeasonalLeaves.suffix(TreeTypes.BLUE_SPRUCE, LocalDate.of(2026, 7, 22)));
        assertEquals(Optional.of("_christmas"), SeasonalLeaves.suffix(TreeTypes.BLUE_SPRUCE, LocalDate.of(2026, 7, 23)));
        assertEquals(Optional.empty(), SeasonalLeaves.suffix(TreeTypes.WILLOW, LocalDate.of(2026, 12, 24)));
    }

    @Test
    void everySeasonHasItsPicture() {
        for (String name : new String[] {"maple_yellow", "maple_orange", "maple_red", "maple_brown", "blue_spruce_christmas"}) {
            assertNotNull(SeasonalLeaves.class.getResource("/assets/gregtech/textures/block/leaves/" + name + ".png"), name);
        }
    }
}
