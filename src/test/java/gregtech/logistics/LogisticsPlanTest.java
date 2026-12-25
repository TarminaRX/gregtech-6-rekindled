package gregtech.logistics;

import gregtech.logistics.LogisticsPlan.Matter;
import gregtech.logistics.LogisticsPlan.Use;
import gregtech.logistics.LogisticsStorage.Priority;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The order of moves, without a world. */
class LogisticsPlanTest {
    /** Remembers what it was asked to do, and does what a test allows. */
    private static final class Log implements LogisticsPlan.Mover<String> {
        private final List<String> asked = new ArrayList<>();
        private final Predicate<String> works;

        Log(Predicate<String> works) {
            this.works = works;
        }

        private boolean ask(String move) {
            asked.add(move);
            return works.test(move);
        }

        @Override
        public boolean move(Matter matter, String from, String to) {
            return ask(matter + " " + from + ">" + to);
        }

        @Override
        public boolean dump(String from, String to) {
            return ask("DUMP " + from + ">" + to);
        }
    }

    /** One place of every kind. */
    private static LogisticsPlan<String> full() {
        LogisticsPlan<String> plan = new LogisticsPlan<>();
        for (Matter matter : Matter.values()) for (Use use : Use.values()) for (Priority priority : Priority.values()) {
            plan.add(matter, use, priority, use.name().charAt(0) + "" + priority.ordinal());
        }
        plan.addDump("trash");
        return plan;
    }

    /** The lists of the original: {@code tExports1} with {@code tImports1}, then {@code tExports2} with {@code tImports2}, and so on. */
    private static List<String> originalOrder() {
        List<String> order = new ArrayList<>();
        for (String export : List.of("E3", "E2", "E1", "S3", "S2", "S1")) for (String source : List.of("I1", "I2", "I3")) addBoth(order, source, export);
        for (String export : List.of("E3", "E2", "E1")) for (String source : List.of("S1", "S2", "S3")) addBoth(order, source, export);
        addBoth(order, "S1", "S3");
        addBoth(order, "S1", "S2");
        order.add("DUMP S1>trash");
        return order;
    }

    private static void addBoth(List<String> order, String from, String to) {
        order.add("FLUID " + from + ">" + to);
        order.add("ITEM " + from + ">" + to);
    }

    @Test
    void asksInTheOrderOfTheOriginal() {
        Log log = new Log(move -> false);
        assertEquals(0, full().work(5, log));
        assertEquals(originalOrder(), log.asked);
    }

    @Test
    void beginsAgainAfterEveryMove() {
        for (String only : originalOrder()) {
            Log log = new Log(only::equals);
            assertEquals(3, full().work(3, log));
            List<String> once = originalOrder().subList(0, originalOrder().indexOf(only) + 1);
            List<String> expected = new ArrayList<>();
            for (int i = 0; i < 3; i++) expected.addAll(once);
            assertEquals(expected, log.asked);
        }
    }

    @Test
    void placesOfAKindGoOneAfterAnother() {
        LogisticsPlan<String> plan = new LogisticsPlan<>();
        for (String place : List.of("a", "b")) plan.add(Matter.ITEM, Use.IMPORT, Priority.GENERIC, place);
        for (String place : List.of("x", "y")) plan.add(Matter.ITEM, Use.EXPORT, Priority.GENERIC, place);
        plan.add(Matter.ITEM, Use.EXPORT, Priority.DISABLED, "off");
        Log log = new Log(move -> false);
        plan.work(1, log);
        assertEquals(List.of("ITEM a>x", "ITEM a>y", "ITEM b>x", "ITEM b>y"), log.asked);
        assertEquals(0, plan.work(0, new Log(move -> true)));
    }
}
