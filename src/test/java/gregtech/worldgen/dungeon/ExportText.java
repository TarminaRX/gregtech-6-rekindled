package gregtech.worldgen.dungeon;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Writes what the port places the way the exporter wrote what the original placed. */
final class ExportText {
    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z0-9._+-]+");
    /** Coins carry their picture and what they are made of, which the port's coins know by themselves. */
    private static final Pattern COIN_EXTRAS = Pattern.compile("gt\\.coin\\.shape\\.[^,}]*,|gt\\.coin\\.unique:1b,|,gt\\.recycling\\.mats:\\{0:\\{[^}]*\\},size:\\d+\\}");

    private ExportText() {}

    static String of(OldPlacement placement) {
        return switch (placement) {
            case OldPlacement.Block block -> block.name() + ":" + block.meta();
            case OldPlacement.Pot pot -> "minecraft:flower_pot:0 " + pot.plant();
            case OldPlacement.MaterialBlock block -> block.name() + " " + block.material();
            case OldPlacement.Machine machine -> "machine " + machine.id() + " " + machine.side() + " " + write(machine.data());
        };
    }

    /** What the port leaves out of the export's own text. */
    static String normalize(String exported) {
        return exported.startsWith("machine 32700 ") ? COIN_EXTRAS.matcher(exported).replaceAll("") : exported;
    }

    static String write(OldTag tag) {
        StringBuilder text = new StringBuilder();
        write(tag, text);
        return text.toString();
    }

    private static void write(Object value, StringBuilder text) {
        switch (value) {
            case OldTag tag -> {
                Map<String, Object> sorted = new TreeMap<>(tag.values());
                String separator = "{";
                for (Map.Entry<String, Object> entry : sorted.entrySet()) {
                    text.append(separator);
                    if (PLAIN_NAME.matcher(entry.getKey()).matches()) text.append(entry.getKey()); else quoted(entry.getKey(), text);
                    text.append(':');
                    write(entry.getValue(), text);
                    separator = ",";
                }
                text.append(separator.equals("{") ? "{}" : "}");
            }
            case List<?> list -> {
                String separator = "[";
                for (Object element : list) {
                    text.append(separator);
                    write(element, text);
                    separator = ",";
                }
                text.append(separator.equals("[") ? "[]" : "]");
            }
            case OldStack stack -> quoted(stack.describe(), text);
            case OldTag.KeyNumber key -> quoted("key" + key.index(), text);
            case String string -> quoted(string, text);
            case Byte number -> text.append(number).append('b');
            case Short number -> text.append(number).append('s');
            case Long number -> text.append(number).append('L');
            case Integer number -> text.append(number);
            default -> throw new IllegalArgumentException("Cannot write " + value);
        }
    }

    private static void quoted(String string, StringBuilder text) {
        text.append('"').append(string.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
    }
}
