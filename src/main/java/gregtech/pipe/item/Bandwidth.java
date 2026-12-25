package gregtech.pipe.item;

/** Counts the stacks that go through a pipe in a second. All pipes start anew at the same moment, as in the original. */
final class Bandwidth {
    static final int TICKS_PER_SECOND = 20;

    private final long stacksPerSecond;
    private long second;
    private long used;

    Bandwidth(long stacksPerSecond) {
        this.stacksPerSecond = Math.max(1, stacksPerSecond);
    }

    /** @param time in ticks */
    boolean isLeft(long time) {
        return used(time) < stacksPerSecond;
    }

    void use(long time) {
        used = used(time) + 1;
        second = Math.floorDiv(time, TICKS_PER_SECOND);
    }

    long used(long time) {
        return second == Math.floorDiv(time, TICKS_PER_SECOND) ? used : 0;
    }

    long second() {
        return second;
    }

    void load(long second, long used) {
        this.second = second;
        this.used = used;
    }
}
