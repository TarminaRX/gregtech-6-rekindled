package gregtech.tool;

/** The original's "random" pitch for the sounds of hammers: one note after the other of a well-known tune. */
final class Melody {
    private static final float[] NOTES = {1.0F, 0.8F, 1.0F, 0.9F, 0.9F, 0.8F, 1.0F, 0.9F, 0.8F, 0.8F, 0.8F, 0.9F, 0.7F, 0.8F, 0.9F, 1.0F,
            0.8F, 1.0F, 0.9F, 0.9F, 0.8F, 1.0F, 0.9F, 0.8F, 0.8F, 0.8F, 0.9F, 0.7F, 0.9F, 0.7F};
    private static int next;

    private Melody() {}

    static synchronized float nextPitch() {
        next = (next + 1) % NOTES.length;
        return NOTES[next];
    }
}
