package gregtech.wire.flow;

/**
 * What one piece of wire carries, and how close it is to burning. Free of Minecraft classes.
 *
 * <p>In the original every wire starts over in its own tick. Here it notices by itself that a new tick has begun, so that
 * hundreds of wires without any current cost nothing at all.
 */
public final class WireLoad {
    /** A wire that is overloaded this many times burns up. */
    private static final int OVERLOADS_UNTIL_IT_BURNS = 16;
    /** How long it takes to recover from one of them. */
    private static final int TICKS_BETWEEN_RECOVERIES = 512;
    private static final int FIRST_RECOVERY = 1;

    private final long maximumVoltage;
    private final long maximumAmperage;
    private final long loss;
    private long firstTick;
    private long lastTick;
    private long amperes;
    private long amperesBefore;
    private long power;
    private long powerBefore;
    private int overloads;
    private long recoveries;

    /** @param loss what every packet loses in it, in EU */
    public WireLoad(long maximumVoltage, long maximumAmperage, long loss) {
        this.maximumVoltage = maximumVoltage;
        this.maximumAmperage = maximumAmperage;
        this.loss = loss;
    }

    /** Has to be called once, before anything else. */
    public void begin(long now) {
        firstTick = now;
        lastTick = now;
    }

    public long loss() {
        return loss;
    }

    /**
     * Counts what goes through, no matter in which direction.
     *
     * @return whether the wire can stand it. If not, it uses up everything that was offered
     */
    public boolean carry(long voltage, long packets, long now) {
        update(now);
        amperes += packets;
        power += Math.abs(voltage * packets);
        if (Math.abs(voltage) <= maximumVoltage && amperes <= maximumAmperage) return true;
        if (!isBurning()) overloads++;
        return false;
    }

    /** Whether it is about to turn into fire. */
    public boolean isBurning() {
        return overloads >= OVERLOADS_UNTIL_IT_BURNS;
    }

    /** How often it was overloaded lately. */
    public int overloads(long now) {
        update(now);
        return overloads;
    }

    /** The energy that went through in the tick before this one, in EU. */
    public long powerLastTick(long now) {
        update(now);
        return powerBefore;
    }

    /** How many packets went through in the tick before this one. */
    public long amperesLastTick(long now) {
        update(now);
        return amperesBefore;
    }

    private void update(long now) {
        if (now == lastTick) return;
        powerBefore = now == lastTick + 1 ? power : 0;
        amperesBefore = now == lastTick + 1 ? amperes : 0;
        power = 0;
        amperes = 0;
        lastTick = now;
        long recoveriesUntilNow = Math.floorDiv(now - firstTick - FIRST_RECOVERY, TICKS_BETWEEN_RECOVERIES) + 1;
        if (!isBurning()) overloads = (int) Math.max(0, overloads - (recoveriesUntilNow - recoveries));
        recoveries = recoveriesUntilNow;
    }
}
