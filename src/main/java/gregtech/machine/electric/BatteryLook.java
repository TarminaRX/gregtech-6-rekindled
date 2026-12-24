package gregtech.machine.electric;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The shape of a battery that stands somewhere, and where its pictures are. The original has a class for each.
 *
 * @param margin what is free on its four sides, in sixteenths of a block
 * @param height in sixteenths of a block
 * @param steps  how many steps its bar has, or the glow of a crystal
 */
public record BatteryLook(Series series, int size, int margin, int height, int steps) {
    /** Those of a series share the style of their pictures. */
    public enum Series {
        STANDARD("eu/standard"), ADVANCED("eu/advanced"), CRYSTAL("lu");

        private final String folder;

        Series(String folder) {
            this.folder = folder;
        }
    }

    private static final Pattern ORIGINAL_CLASS = Pattern.compile(".*\\.MultiTileEntityBattery(AdvEU|EU|LU)(\\d+)");
    /** As bright as the original makes them, if one step of light is 16 of its own. */
    private static final int CRYSTAL_STEPS = 8;
    private static final int DARKEST_CRYSTAL = 7;

    public static boolean isKnown(String originalClass) {
        return ORIGINAL_CLASS.matcher(originalClass).matches();
    }

    static BatteryLook of(String originalClass) {
        Matcher name = ORIGINAL_CLASS.matcher(originalClass);
        if (!name.matches()) throw new IllegalStateException("No battery is called " + originalClass);
        int size = Integer.parseInt(name.group(2));
        if (name.group(1).equals("LU")) return crystal(size);
        Series series = name.group(1).equals("EU") ? Series.STANDARD : Series.ADVANCED;
        return switch (size) {
            case 8 -> new BatteryLook(series, size, 5, 8, 4);
            case 32 -> new BatteryLook(series, size, 5, 11, 7);
            case 128 -> new BatteryLook(series, size, 4, 11, 7);
            case 512 -> new BatteryLook(series, size, 3, 11, 7);
            case 2048 -> new BatteryLook(series, size, 2, 13, 9);
            default -> throw new IllegalStateException("No battery is for " + size + " EU");
        };
    }

    /** They grow by two sixteenths with every tier, in width and in height. */
    private static BatteryLook crystal(int size) {
        int tier = (Integer.numberOfTrailingZeros(size) - 3) / 2;
        return new BatteryLook(Series.CRYSTAL, size, 6 - tier, 4 + 2 * tier, CRYSTAL_STEPS);
    }

    public boolean isCrystal() {
        return series == Series.CRYSTAL;
    }

    /** Where its pictures are, such as {@code eu/standard/32}. */
    public String folder() {
        return series.folder + "/" + size;
    }

    /** How bright a crystal is, on the scale of Minecraft. */
    public int light(int charge) {
        return DARKEST_CRYSTAL + charge;
    }

    /** Which step it shows, from 0 to {@link #steps}. */
    public int charge(long stored, long capacity) {
        if (stored <= 0) return 0;
        // Both ends are special: it only looks empty if it is, and only full if it is.
        return stored >= capacity ? steps : (int) (1 + stored * (steps - 1) / capacity);
    }
}
