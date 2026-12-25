package gregtech.machine.multiblock.structure;

import gregtech.machine.multiblock.PartRole;
import gregtech.machine.multiblock.Structure;
import gregtech.machine.multiblock.Structure.Air;
import gregtech.machine.multiblock.Structure.Content;
import gregtech.machine.multiblock.Structure.Part;

import java.util.Set;

/** Puts a {@link Structure} together from boxes. What comes later replaces what was there. */
final class Layout {
    static final Air AIR = new Air();

    /** What is in a place, depending on where it is. {@code null} if it does not matter. */
    interface Pattern {
        Content at(int right, int up, int back);
    }

    private final Structure.Builder builder = new Structure.Builder();

    static Part part(int number, int design, PartRole role) {
        return new Part(Set.of(number), design, role);
    }

    static Part part(int number, PartRole role) {
        return part(number, 0, role);
    }

    static Part anyOf(PartRole role, Integer... numbers) {
        return new Part(Set.of(numbers), 0, role);
    }

    Layout fill(Box box, Pattern pattern) {
        box.forEach((right, up, back) -> set(right, up, back, pattern.at(right, up, back)));
        return this;
    }

    Layout fill(Box box, Content content) {
        return fill(box, (right, up, back) -> content);
    }

    /** As wide as deep, in the layers from {@code bottom} to {@code top}. */
    Layout block(int radius, int middle, int bottom, int top, Content content) {
        return fill(Box.upright(radius, middle, bottom, top), content);
    }

    Layout layer(int radius, int middle, int up, Content content) {
        return block(radius, middle, up, up, content);
    }

    /** The same in several layers of one column. */
    Layout column(int right, int back, int bottom, int top, Content content) {
        return fill(new Box(right, bottom, back, right, top, back), content);
    }

    Layout set(int right, int up, int back, Content content) {
        switch (content) {
            case null -> {}
            case Part part -> builder.anyOf(right, up, back, part.numbers(), part.design(), part.role());
            case Air air -> builder.air(right, up, back);
        }
        return this;
    }

    Structure build() {
        return builder.build();
    }
}
