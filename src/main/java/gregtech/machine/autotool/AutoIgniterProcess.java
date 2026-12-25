package gregtech.machine.autotool;

/**
 * Makes a spark from electricity, and then rests for five seconds. Free of Minecraft classes, so that unit tests can
 * check the numbers.
 */
final class AutoIgniterProcess {
    private static final int TICKS_PER_STEP = 10;
    private static final int RESTING_STEPS = 10;
    private static final int BUFFERED_PACKETS = 10;

    private final long input;
    private long energy;
    private int resting;
    private boolean stopped;
    private long ticks;

    /** @param input recommended voltage */
    AutoIgniterProcess(long input) {
        this.input = input;
    }

    void load(long energy, boolean stopped) {
        this.energy = energy;
        this.stopped = stopped;
    }

    long energy() {
        return energy;
    }

    boolean isStopped() {
        return stopped;
    }

    void setStopped(boolean stopped) {
        this.stopped = stopped;
    }

    /** It always takes a packet per tick. While it rests or is full, that is lost. */
    long insert(long size, long packets, boolean simulate, Runnable overcharge) {
        if (size == 0 || stopped) return 0;
        // What is too weak is gone all the same.
        if (Math.abs(size) < input / 2) return packets;
        long used = Math.min(packets, 1);
        if (simulate || energy >= input * BUFFERED_PACKETS) return used;
        if (size > input * 2) overcharge.run();
        else if (resting <= 0) energy += size * used;
        return used;
    }

    void tick(Runnable ignite) {
        if (ticks++ % TICKS_PER_STEP != 0) return;
        if (resting > 0) resting--;
        if (energy <= 0) return;
        energy = 0;
        resting = RESTING_STEPS;
        ignite.run();
    }
}
