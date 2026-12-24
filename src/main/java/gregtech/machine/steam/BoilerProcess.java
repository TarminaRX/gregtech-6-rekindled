package gregtech.machine.steam;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/**
 * Heat, steam and limescale in a boiler. Free of Minecraft classes, so that unit tests can check the numbers.
 *
 * <p>Water is the one thing it does not store, because there are several kinds of it.
 */
public final class BoilerProcess {
    /** How much water fits in, in L. */
    public static final int WATER_CAPACITY = 4_000;
    public static final int HEAT_PER_WATER = 80;
    public static final int STEAM_PER_WATER = 160;
    /** Steam that carries as much energy as one unit of heat. */
    public static final int STEAM_PER_HEAT = 2;
    /** The highest reading of the pressure gauge. */
    public static final int GAUGE_STEPS = 31;
    public static final int FULL_EFFICIENCY = 10_000;

    private static final int LOWEST_EFFICIENCY = 5_000;
    private static final int TICKS_OF_OUTPUT = 10_000;
    /** The fraction of its steam capacity that a boiler can make in one tick. */
    private static final int FASTEST_FILLING = 2_560;
    private static final int COOLING_FACTOR = 64;
    private static final int TICKS_BEFORE_COOLING = 128;
    private static final int TICKS_BEFORE_COOLING_WHILE_HEATED = 32;
    /** Above these readings it bursts when somebody takes it away, or opens it with a chisel. */
    private static final int DANGEROUS_TO_REMOVE = 4;
    private static final int DANGEROUS_TO_OPEN = 15;
    private static final long HOT = 2_000;

    private final long output;
    private final long capacity;
    private long heat;
    private long steam;
    private int efficiency = FULL_EFFICIENCY;
    private int ticksBeforeCooling = TICKS_BEFORE_COOLING;

    /** @param output steam per tick that it is made for */
    public BoilerProcess(long output) {
        this.output = output;
        this.capacity = output * TICKS_OF_OUTPUT;
    }

    void load(long heat, long steam, int efficiency) {
        this.heat = heat;
        this.steam = steam;
        this.efficiency = Math.clamp(efficiency, 0, FULL_EFFICIENCY);
    }

    public long heat() {
        return heat;
    }

    public long steam() {
        return steam;
    }

    /** How much of the heat ends up in the steam, in 1/10000. Limescale lowers it. */
    public int efficiency() {
        return efficiency;
    }

    /** The limit for both heat and steam. Beyond it the boiler bursts. */
    public long capacity() {
        return capacity;
    }

    /** Heat per tick that makes as much steam as it is made for. */
    public long recommendedHeat() {
        return output / STEAM_PER_HEAT;
    }

    public void addHeat(long amount) {
        heat += amount;
        ticksBeforeCooling = Math.max(ticksBeforeCooling, TICKS_BEFORE_COOLING_WHILE_HEATED);
    }

    /** How much of the available water boils in this tick. */
    long boilingWater(long water) {
        return Math.min(capacity / FASTEST_FILLING, Math.min(heat / HEAT_PER_WATER, water));
    }

    /** Water that is not distilled leaves something behind. */
    void addLimescale(long boiledWater) {
        if (efficiency > LOWEST_EFFICIENCY) efficiency = (int) Math.max(LOWEST_EFFICIENCY, efficiency - boiledWater);
    }

    /** @param water an amount from {@link #boilingWater} */
    void boil(long water) {
        if (water <= 0) return;
        steam += MaterialUnits.convert(water, FULL_EFFICIENCY, (long) efficiency * STEAM_PER_WATER, Rounding.DOWN);
        heat -= water * HEAT_PER_WATER;
        ticksBeforeCooling = TICKS_BEFORE_COOLING;
    }

    /** Loses everything quickly once it has not boiled for a while. */
    void coolDown() {
        if (ticksBeforeCooling-- > 0) return;
        ticksBeforeCooling = 0;
        heat -= output * COOLING_FACTOR / STEAM_PER_HEAT;
        removeSteam(output * COOLING_FACTOR);
        if (heat <= 0) {
            heat = 0;
            ticksBeforeCooling = TICKS_BEFORE_COOLING;
        }
    }

    /** Steam only leaves a boiler that is at least half full, and twice as fast from three quarters on. */
    long steamToEmit() {
        long surplus = steam - capacity / 2;
        return Math.max(0, Math.min(surplus > capacity / 4 ? output * 2 : output, surplus));
    }

    void removeSteam(long amount) {
        steam = Math.max(0, steam - amount);
    }

    /** What the pressure gauge shows: 0 if there is no steam at all, and {@link #GAUGE_STEPS} if it is full. */
    public int gauge() {
        if (steam <= 0) return 0;
        return (int) (steam >= capacity ? GAUGE_STEPS : 1 + steam * (GAUGE_STEPS - 1) / capacity);
    }

    boolean bursts() {
        return heat > capacity || steam >= capacity;
    }

    boolean isDangerousToRemove() {
        return gauge() > DANGEROUS_TO_REMOVE;
    }

    boolean isDangerousToOpen() {
        return gauge() > DANGEROUS_TO_OPEN;
    }

    float explosionStrength() {
        return (float) Math.max(1, Math.sqrt(steam) / 100);
    }

    /** The damage from touching it, or 0 if it is not hot enough. */
    float burn() {
        long total = heat + steam / STEAM_PER_HEAT;
        return total > HOT ? total / (float) HOT : 0;
    }

    /**
     * Opens it and scrapes it clean, which lets everything out.
     *
     * @return how much limescale there was, in 1/10000 of efficiency
     */
    long removeLimescale() {
        long limescale = FULL_EFFICIENCY - efficiency;
        efficiency = FULL_EFFICIENCY;
        steam = 0;
        heat = 0;
        return limescale;
    }
}
