package gregtech.machine.rotation;

/**
 * What one piece of an axle has to carry. Free of Minecraft classes.
 *
 * <p>An axle can turn too fast, and too many packets can go through it at once. It loses nothing on the way.
 */
final class AxleLoad {
    /** An axle that was just loaded goes on turning for a moment, until whatever drives it is there as well. */
    private static final int TICKS_AFTER_LOADING = 5;

    private final long maximumSpeed;
    private final long maximumPower;
    private boolean turning;
    private boolean counterclockwise;
    private boolean wasTurning;
    private long speed;
    private long power;
    private long energy;
    private long energyLastTick;
    private long powerLastTick;
    private long ticks;

    AxleLoad(long maximumSpeed, long maximumPower) {
        this.maximumSpeed = maximumSpeed;
        this.maximumPower = maximumPower;
    }

    void load(boolean turning, boolean counterclockwise) {
        this.turning = turning;
        this.counterclockwise = counterclockwise;
    }

    boolean isTurning() {
        return turning;
    }

    /** Seen by someone who looks at its lower, northern or western end. */
    boolean isCounterclockwise() {
        return counterclockwise;
    }

    /** The energy that went through in the last tick, in RU. */
    long energyLastTick() {
        return energyLastTick;
    }

    /** How many packets went through in the last tick. */
    long powerLastTick() {
        return powerLastTick;
    }

    /** Whether it has been there for at least one tick. */
    boolean isReady() {
        return ticks > 0;
    }

    /**
     * Something turns one end of it.
     *
     * @param upperEnd whether that is the end with the higher coordinate
     * @return whether it was turning before. Otherwise it uses up everything to get going
     */
    boolean turn(boolean upperEnd, long speed) {
        turning = true;
        counterclockwise = speed < 0 == upperEnd;
        return wasTurning;
    }

    /**
     * Counts what goes through. As in the original, the speed also counts if nothing at the other end takes anything.
     *
     * @return whether the axle can stand it
     */
    boolean carry(long speed, long packets) {
        this.speed += speed;
        power += packets;
        energy += Math.abs(speed * packets);
        return Math.abs(speed) <= maximumSpeed && power <= maximumPower;
    }

    void tick() {
        ticks++;
        if (speed == 0 && ticks > TICKS_AFTER_LOADING) turning = false;
        energyLastTick = energy;
        powerLastTick = power;
        energy = 0;
        speed = 0;
        power = 0;
        wasTurning = turning;
    }
}
