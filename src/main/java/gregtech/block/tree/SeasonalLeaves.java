package gregtech.block.tree;

import java.time.LocalDate;
import java.time.Month;
import java.util.Optional;

/**
 * Leaves that look different at times of the year, by the date when the game starts, as the original's client did:
 * maples turn yellow in September, orange in October, red in November and brown in December and January. Blue spruces
 * are decorated from the 5th of December, and in the last week of July.
 */
public final class SeasonalLeaves {
    private static final int CHRISTMAS_FROM = 5;
    private static final int CHRISTMAS_IN_JULY_FROM = 23;

    private SeasonalLeaves() {}

    /** @return what to add to the name of the usual texture, such as {@code _red}, or empty for the usual one */
    public static Optional<String> suffix(TreeType tree, LocalDate date) {
        if (tree == TreeTypes.MAPLE) return switch (date.getMonth()) {
            case SEPTEMBER -> Optional.of("_yellow");
            case OCTOBER -> Optional.of("_orange");
            case NOVEMBER -> Optional.of("_red");
            case DECEMBER, JANUARY -> Optional.of("_brown");
            default -> Optional.empty();
        };
        if (tree == TreeTypes.BLUE_SPRUCE && isChristmas(date)) return Optional.of("_christmas");
        return Optional.empty();
    }

    private static boolean isChristmas(LocalDate date) {
        return date.getMonth() == Month.DECEMBER && date.getDayOfMonth() >= CHRISTMAS_FROM
                || date.getMonth() == Month.JULY && date.getDayOfMonth() >= CHRISTMAS_IN_JULY_FROM;
    }
}
