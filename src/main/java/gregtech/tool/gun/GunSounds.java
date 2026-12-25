package gregtech.tool.gun;

/** Sounds of the original that ask for a "random" pitch take the next of these, in turn. Its {@code SFX._7_GRAND_DAD_}. */
final class GunSounds {
    private static final float[] PITCHES = {1.0F, 0.8F, 1.0F, 0.9F, 0.9F, 0.8F, 1.0F, 0.9F, 0.8F, 0.8F, 0.8F, 0.9F, 0.7F, 0.8F, 0.9F, 1.0F, 0.8F, 1.0F,
            0.9F, 0.9F, 0.8F, 1.0F, 0.9F, 0.8F, 0.8F, 0.8F, 0.9F, 0.7F, 0.9F, 0.7F};
    private static int next = -1;

    private GunSounds() {}

    static synchronized float nextPitch() {
        next = (next + 1) % PITCHES.length;
        return PITCHES[next];
    }
}
