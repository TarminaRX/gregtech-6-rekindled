package gregtech.machine.multiblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What a large machine is built of, as plain data. Free of Minecraft classes.
 *
 * <p>Places are seen by somebody who looks at the front of the main block, which is at 0, 0, 0: {@code right} is to their
 * right, and {@code back} leads away from them, into the machine. For machines that face up or down, or are the same from
 * all sides, {@code right} is east and {@code back} is south.
 *
 * @param cells what has to be where. The main block itself is not among them
 */
public record Structure(List<Cell> cells) {
    /** What has to be in a place. */
    public sealed interface Content {}

    /**
     * @param numbers any of these parts, by their numbers in the original, such as 18102
     * @param design  how it looks while it belongs to the machine. 0 is how it always looks
     */
    public record Part(Set<Integer> numbers, int design, PartRole role) implements Content {}

    /** Nothing may be there, as in a hollow machine. */
    public record Air() implements Content {}

    public record Cell(int right, int up, int back, Content content) {}

    public Structure {
        cells = List.copyOf(cells);
    }

    public static final class Builder {
        private final List<Cell> cells = new ArrayList<>();

        public Builder part(int right, int up, int back, int number, int design, PartRole role) {
            cells.add(new Cell(right, up, back, new Part(Set.of(number), design, role)));
            return this;
        }

        public Builder anyOf(int right, int up, int back, Set<Integer> numbers, int design, PartRole role) {
            cells.add(new Cell(right, up, back, new Part(numbers, design, role)));
            return this;
        }

        public Builder air(int right, int up, int back) {
            cells.add(new Cell(right, up, back, new Air()));
            return this;
        }

        /** Later cells win, so that a hole can be cut into a wall. The place of the main block is left out. */
        public Structure build() {
            List<Cell> last = new ArrayList<>();
            for (Cell cell : cells) {
                last.removeIf(other -> other.right == cell.right && other.up == cell.up && other.back == cell.back);
                if (cell.right != 0 || cell.up != 0 || cell.back != 0) last.add(cell);
            }
            return new Structure(last);
        }
    }
}
