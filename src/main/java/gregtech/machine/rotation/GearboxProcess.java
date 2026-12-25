package gregtech.machine.rotation;

/**
 * The inside of a gearbox: a gear on any of its six sides, and one axle that can go all the way through. Free of
 * Minecraft classes.
 *
 * <p>Sides are numbers in the order of Minecraft: down, up, north, south, west, east. That makes the opposite side the
 * one that differs in the last bit, and a set of sides fits into the lowest six bits of a number.
 *
 * <p>Gears next to each other turn in opposite directions, and so do an input and the output across from it, unless they
 * share the axle. A gearbox passes on the speed it gets. With several inputs that is the lowest one, but the power of all
 * of them.
 */
public final class GearboxProcess {
    /** What a gearbox does to the world around it. */
    interface Surroundings {
        /**
         * Turns whatever is next to a side.
         *
         * @return how many of the packets were used
         */
        long turn(int side, long speed, long packets);

        /** Its inputs do not fit together. */
        void jam();

        /**
         * It turned too fast, and its gears are gone.
         *
         * @param gears how many it had
         */
        void shatter(int gears);
    }

    static final int SIDES = 6;
    static final int NO_AXLE = -1;
    private static final int ALL_SIDES = (1 << SIDES) - 1;
    /** Set in {@link #turning} while anything moves at all. */
    private static final int MOVING = 1 << SIDES;
    /** More outputs than this are not possible, because no more gears fit together. */
    private static final int MOST_OUTPUTS = 3;
    /** Nothing breaks right after a chunk was loaded. */
    private static final int TICKS_AFTER_LOADING = 10;

    private final long maximumSpeed;
    private int gears;
    /** The axis the axle lies in: 0 for vertical, 1 for north and south, 2 for west and east. */
    private int axle = NO_AXLE;
    private boolean jammed;
    private boolean fits = true;

    private long speed;
    private long power;
    private long energyLastTick;
    private int inputs;
    private boolean wasTurned;
    private int firstOutput;
    /** The gears that turn clockwise, if one looks at them from outside, and {@link #MOVING}. */
    private int turning;
    /**
     * Not zero as long as power from an earlier tick is left over. The original counts with a byte that starts again
     * from zero after 256 ticks, and takes new power at that moment. It matters if something slows down.
     */
    private byte blocked;
    private long ticks;

    public GearboxProcess(long maximumSpeed) {
        this.maximumSpeed = maximumSpeed;
    }

    void load(int gears, int axle, boolean jammed) {
        this.gears = gears & ALL_SIDES;
        this.axle = axle;
        this.jammed = jammed;
        checkGears();
    }

    public long maximumSpeed() {
        return maximumSpeed;
    }

    public int gears() {
        return gears;
    }

    int axle() {
        return axle;
    }

    public boolean isJammed() {
        return jammed;
    }

    /** Whether the gears can turn together. */
    public boolean fits() {
        return fits;
    }

    public boolean isMoving() {
        return (turning & MOVING) != 0;
    }

    int turning() {
        return turning;
    }

    /** The energy that went through in the last tick, in RU. */
    public long energyLastTick() {
        return energyLastTick;
    }

    boolean hasGear(int side) {
        return (gears & 1 << side) != 0;
    }

    /** Whether a gear or the axle reaches this side, so that something can be connected there. */
    public boolean reaches(int side) {
        return hasGear(side) || hasAxle(side);
    }

    /** Whether it was turned from this side since its last tick. */
    public boolean wasTurnedFrom(int side) {
        return (inputs & 1 << side) != 0;
    }

    /** Whether the axle sticks out on this side. */
    boolean hasAxle(int side) {
        return axle == side >> 1;
    }

    /** Puts in a gear or takes it out. */
    void changeGear(int side) {
        gears ^= 1 << side;
        jammed = false;
        checkGears();
    }

    /** Puts the axle in this direction, or takes it out if it already is. */
    void changeAxle(int side) {
        axle = hasAxle(side) ? NO_AXLE : side >> 1;
        jammed = false;
        checkGears();
    }

    /** Jams it on purpose, or gets it going again. */
    void toggle() {
        jammed = !jammed;
        checkGears();
    }

    private void checkGears() {
        blocked = 0;
        speed = 0;
        power = 0;
        fits = fits(gears, axle);
    }

    static boolean fits(int gears, int axle) {
        int pairs = 0;
        int axesInUse = 0;
        for (int axis = 0; axis < SIDES / 2; axis++) {
            int both = gears >> axis * 2 & 0b11;
            if (both != 0) axesInUse++;
            if (both == 0b11) pairs |= 1 << axis;
        }
        boolean axleHoldsPair = axle != NO_AXLE && (pairs & 1 << axle) != 0;
        return switch (Integer.bitCount(gears)) {
            case 0, 1 -> true;
            // Two gears around a corner grip each other. Across from each other they only turn on the same axle.
            case 2 -> pairs == 0 || axleHoldsPair;
            // Two gears on one axle turn the same way, but a gear between them would turn them in opposite ways.
            // Three gears that all grip each other cannot move either.
            case 3, 4 -> !axleHoldsPair && axesInUse < 3;
            default -> false;
        };
    }

    /** Works like {@link gregtech.energy.EnergyReceiver#insert}. */
    long insert(int side, long speed, long packets, boolean simulate, Surroundings surroundings) {
        if (jammed || speed == 0 || !hasAxle(side) && !hasGear(side)) return 0;
        if (simulate) return blocked == 0 ? packets : 0;
        inputs |= 1 << side;
        long absoluteSpeed = Math.abs(speed);
        if (absoluteSpeed > maximumSpeed) {
            if (ticks >= TICKS_AFTER_LOADING) shatter(surroundings);
            return packets;
        }
        int opposite = side ^ 1;
        // An axle without gears only passes through.
        if (hasAxle(side) && !hasGear(side) && !hasGear(opposite)) return surroundings.turn(opposite, speed, packets);
        if (!fits) return packets;

        int turned = gearsTurnedFrom(side, speed < 0);
        if (wasTurned) {
            if (turned != turning) {
                turning = 0;
                jammed = true;
                surroundings.jam();
                return packets;
            }
            if (blocked != 0) return 0;
            this.speed = Math.min(absoluteSpeed, this.speed);
            power += packets;
            return packets;
        }
        turning = turned;
        wasTurned = true;
        if (power > 0) blocked++;
        else blocked = 0;
        if (blocked != 0) return 0;
        this.speed = absoluteSpeed;
        power = packets;
        return packets;
    }

    private void shatter(Surroundings surroundings) {
        int count = Integer.bitCount(gears);
        gears = 0;
        axle = NO_AXLE;
        checkGears();
        surroundings.shatter(count);
    }

    /** Which gears turn clockwise if one side is turned. */
    private int gearsTurnedFrom(int side, boolean counterclockwise) {
        int own = 1 << side;
        int opposite = 1 << (side ^ 1);
        int others = ALL_SIDES & ~own & ~opposite;
        int turned = counterclockwise ? own : 0;
        if (hasAxle(side)) {
            // Both ends of an axle turn the same way, which looks different from the other side.
            if (!counterclockwise) turned |= opposite;
            // The gear that drives the others can be at either end.
            if (hasGear(side) != counterclockwise) turned |= others;
        } else if (counterclockwise) {
            turned |= opposite;
        } else {
            turned |= others;
        }
        return turned & gears | MOVING;
    }

    void tick(Surroundings surroundings) {
        ticks++;
        if (jammed || !fits) power = 0;
        energyLastTick = Math.abs(power * speed);
        if (wasTurned && power > 0) distribute(surroundings);
        energyLastTick -= Math.abs(power * speed);
        if (!wasTurned) turning &= ~MOVING;
        inputs = 0;
        wasTurned = false;
    }

    /** Hands out a third of the power at a time, starting with another side each time, until nothing is taken anymore. */
    private void distribute(Surroundings surroundings) {
        boolean goesOn = true;
        while (goesOn) {
            goesOn = false;
            long share = Math.max(1, power / MOST_OUTPUTS);
            for (int i = 0; i < SIDES; i++) {
                int side = (firstOutput + i) % SIDES;
                if ((inputs & 1 << side) != 0) continue;
                long outputSpeed;
                if (hasGear(side)) outputSpeed = (turning & 1 << side) != 0 ? speed : -speed;
                else if (hasAxle(side) && hasGear(side ^ 1)) outputSpeed = (turning & 1 << (side ^ 1)) == 0 ? speed : -speed;
                else continue;
                long used = surroundings.turn(side, outputSpeed, share);
                if (used <= 0) continue;
                power -= used;
                goesOn = power > 0;
                if (!goesOn) break;
            }
            firstOutput = (firstOutput + 1) % SIDES;
        }
    }
}
