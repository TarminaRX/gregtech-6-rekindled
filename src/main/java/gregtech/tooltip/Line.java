package gregtech.tooltip;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/** One line of a tooltip, put together from pieces of different colours like the original's strings. */
final class Line {
    private final MutableComponent line = Component.empty();

    private Line() {}

    /** @param colour null for the tooltip's own grey */
    static Line of(@Nullable ChatFormatting colour, Component piece) {
        return new Line().then(colour, piece);
    }

    static Line of(@Nullable ChatFormatting colour, String piece) {
        return of(colour, Component.literal(piece));
    }

    Line then(@Nullable ChatFormatting colour, Component piece) {
        MutableComponent copy = piece.copy();
        line.append(colour == null ? copy : copy.withStyle(colour));
        return this;
    }

    Line then(@Nullable ChatFormatting colour, String piece) {
        return then(colour, Component.literal(piece));
    }

    MutableComponent done() {
        return line;
    }
}
