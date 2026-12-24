package gregtech.material;

/** The tint of a material in each state, as {@code [red, green, blue, alpha]} from 0 to 255. */
public record MaterialColors(int[] solid, int[] liquid, int[] gas, int[] plasma) {

    /** The tint as an opaque {@code 0xAARRGGBB} number, which is what Minecraft expects for item tints. */
    public int opaqueArgb(MatterState state) {
        int[] rgba = switch (state) {
            case SOLID -> solid;
            case LIQUID -> liquid;
            case GAS -> gas;
            case PLASMA -> plasma;
        };
        return 0xFF000000 | channel(rgba[0]) << 16 | channel(rgba[1]) << 8 | channel(rgba[2]);
    }

    private static int channel(int value) {
        return Math.clamp(value, 0, 255);
    }
}
