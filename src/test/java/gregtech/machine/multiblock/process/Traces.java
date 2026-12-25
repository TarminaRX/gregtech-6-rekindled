package gregtech.machine.multiblock.process;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * What the original's own classes did, tick by tick. A copy of the reference exporter ran them in a world that only has
 * neighbours which take what they are told to.
 */
final class Traces {
    /** One run of one machine. The header is its name and numbers, and each line after it is a tick. */
    record Run(Columns header, List<Columns> ticks) {
        @Override
        public String toString() {
            return header.toString();
        }
    }

    /** The values of a line, which are read one after the other. */
    static final class Columns {
        private final String[] values;
        private int next;

        Columns(String line) {
            values = line.split(",", -1);
        }

        String text() {
            return values[next++];
        }

        long number() {
            return Long.parseLong(text());
        }

        boolean flag() {
            return number() != 0;
        }

        @Override
        public String toString() {
            return String.join(",", values);
        }
    }

    /** All have 800 ticks or more, but for tanks, which have a line for each of 10 tanks in 3 directions. */
    private static final int SHORTEST_RUN = 30;
    private static final List<Run> ALL = read();

    private Traces() {}

    /** All runs of a kind of machine. Each call gives new ones. */
    static List<Run> of(String kind) {
        List<Run> found = new ArrayList<>();
        for (Run run : ALL) {
            Columns header = new Columns(run.toString());
            if (!header.text().equals("#" + kind)) continue;
            if (run.ticks.size() < SHORTEST_RUN) throw new IllegalStateException("There is almost nothing in " + run);
            found.add(new Run(header, run.ticks.stream().map(tick -> new Columns(tick.toString())).toList()));
        }
        if (found.isEmpty()) throw new IllegalStateException("No runs of " + kind);
        return found;
    }

    private static List<Run> read() {
        List<Run> runs = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Traces.class.getResourceAsStream("traces.txt.gz")), StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("#")) runs.add(new Run(new Columns(line), new ArrayList<>()));
                else runs.getLast().ticks.add(new Columns(line));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return runs;
    }
}
