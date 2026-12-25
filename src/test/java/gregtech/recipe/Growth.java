package gregtech.recipe;

import gregtech.GregTech;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Counts that may only grow. New items make more recipes work, and nobody should have to change a test for that. But what
 * worked once has to go on working, and no recipe may get lost.
 *
 * <p>The log has the current numbers. Raise the ones in a test from time to time, so that it notices more.
 */
public final class Growth {
    private Growth() {}

    /**
     * @param knownMissing how many recipes waited for items when the test was written, by group
     * @param missing      how many do now
     * @param knownSame    how many were like those of the original
     * @param same         how many are now
     */
    public static void check(Map<String, Integer> knownMissing, Map<String, Integer> missing, int knownSame, int same) {
        int known = sum(knownMissing);
        int now = sum(missing);
        if (same != knownSame || !missing.equals(knownMissing)) report(knownSame + " -> " + same + ", waiting: " + knownMissing + " -> " + missing);
        assertEquals(knownSame + known, same + now, "Recipes got lost or appeared. " + same + " are the same, and these wait: " + missing);
        assertTrue(same >= knownSame, () -> "Only " + same + " of " + knownSame + " still work. These wait: " + missing);
    }

    /** Fewer may wait than before, but not more. */
    public static void checkMissing(Map<String, Integer> known, Map<String, Integer> missing) {
        if (!missing.equals(known)) report("waiting: " + known + " -> " + missing);
        assertTrue(sum(missing) <= sum(known), () -> "More wait than before: " + missing + " instead of " + known);
    }

    public static void atLeast(int known, int now, String what) {
        if (now > known) report(what + ": " + known + " -> " + now);
        assertTrue(now >= known, () -> "Only " + now + " of " + known + " are left: " + what);
    }

    private static int sum(Map<String, Integer> counts) {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static void report(String change) {
        String test = StackWalker.getInstance().walk(frames -> frames.filter(frame -> !frame.getClassName().equals(Growth.class.getName()))
                .findFirst().map(frame -> frame.getClassName() + "." + frame.getMethodName()).orElse(""));
        GregTech.LOGGER.info("GROWTH {}: {}", test, change);
    }
}
