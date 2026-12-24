package gregtech.machine.rotation;

/**
 * Whether a machine was running in the last 64 ticks. The original shows that instead of the present moment, so that
 * machines with an uneven supply do not flicker.
 */
public final class RecentActivity {
    private long history;

    public void remember(boolean active) {
        history = history << 1 | (active ? 1 : 0);
    }

    /** Whether it ran at least once. */
    public boolean isSometimesActive() {
        return history != 0;
    }

    /** Whether it never stopped. */
    public boolean isAlwaysActive() {
        return history == ~0L;
    }
}
