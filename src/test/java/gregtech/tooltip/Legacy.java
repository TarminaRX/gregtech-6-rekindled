package gregtech.tooltip;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Optional;

/** Writes a line of a tooltip the way 1.7.10 wrote them, with a colour code wherever the colour changes. */
final class Legacy {
    private Legacy() {}

    static String of(Component line) {
        StringBuilder text = new StringBuilder();
        TextColor[] current = {null};
        line.visit((Style style, String piece) -> {
            if (piece.isEmpty()) return Optional.empty();
            TextColor colour = style.getColor();
            if (colour != null && !colour.equals(current[0])) {
                ChatFormatting format = ChatFormatting.getByName(colour.serialize());
                text.append('§').append(format == null ? '?' : format.getChar());
                current[0] = colour;
            }
            text.append(piece);
            return Optional.empty();
        }, Style.EMPTY);
        return text.toString();
    }
}
