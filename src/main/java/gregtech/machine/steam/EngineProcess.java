package gregtech.machine.steam;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/**
 * Turns steam into piston strokes. Free of Minecraft classes, so that unit tests can check the numbers.
 *
 * <p>The energy inside works like the temperature of an engine: it has to warm up before it moves, and the hotter it is,
 * the harder and faster it strikes. If it overheats, it lets off all its steam and stops for good.
 */
public final class EngineProcess {
    /** What an engine does to the world around it. */
    interface Surroundings {
        /** Used steam comes out as distilled water. */
        void exhaust(long distilledWater);

        /** @param strength positive for a push and negative for a pull */
        void strike(long strength);

        /** Everything was too much. */
        void vent();
    }

    /** Steam that turns into one unit of distilled water. */
    public static final int STEAM_PER_WATER = 200;
    /** The highest {@link #temperature}. */
    public static final int HOTTEST = 31;

    private static final int FULL_EFFICIENCY = 10_000;
    private static final int TICKS_BETWEEN_READINGS = 20;
    private static final int STROKE_PHASES = 4;
    private static final int COOLING_TICKS = 64;

    private final long output;
    private final long capacity;
    private final int efficiency;
    private long steam;
    private long energy;
    private int temperature;
    private int stroke;
    private boolean active;
    private boolean stopped;
    private long ticks;

    /**
     * @param output     strength of its strokes at medium temperature
     * @param capacity   energy that it can hold
     * @param efficiency how much of the steam's energy it uses, in 1/10000
     */
    public EngineProcess(long output, long capacity, int efficiency) {
        this.output = output;
        this.capacity = capacity;
        this.efficiency = efficiency;
    }

    void load(long steam, long energy, int temperature, int stroke, boolean active, boolean stopped) {
        this.steam = steam;
        this.energy = energy;
        this.temperature = temperature;
        this.stroke = stroke;
        this.active = active;
        this.stopped = stopped;
    }

    public long steam() {
        return steam;
    }

    public long steamCapacity() {
        return 2 * STEAM_PER_WATER * output;
    }

    public long energy() {
        return energy;
    }

    public long capacity() {
        return capacity;
    }

    public long output() {
        return output;
    }

    public int efficiency() {
        return efficiency;
    }

    /** From 0 to {@link #HOTTEST}. Only read once per second. */
    public int temperature() {
        return temperature;
    }

    /** Which quarter of its movement it is in. It pushes in the first two and pulls in the others. */
    int stroke() {
        return stroke;
    }

    /** Whether it moves. */
    public boolean isActive() {
        return active;
    }

    /** Whether it has overheated. It takes no more steam then. */
    public boolean isStopped() {
        return stopped;
    }

    /** @return how much of the steam fits in */
    long steamAccepted(long offered) {
        return stopped ? 0 : Math.min(offered, steamCapacity() - steam);
    }

    void addSteam(long amount) {
        steam += amount;
    }

    void toggle() {
        stopped = !stopped;
    }

    void tick(Surroundings surroundings) {
        if (active && ticks % (HOTTEST + 1 - temperature) == 0) stroke = (stroke + 1) % STROKE_PHASES;
        if (!stopped) useSteam(surroundings);
        if (ticks % TICKS_BETWEEN_READINGS == 0) temperature = readTemperature();
        strike(surroundings);
        if (energy >= capacity) overheat(surroundings);
        if (stopped) energy = Math.max(0, energy - Math.max(1, capacity / COOLING_TICKS));
        ticks++;
    }

    private void useSteam(Surroundings surroundings) {
        long water = steam / STEAM_PER_WATER;
        if (water == 0) return;
        long used = water * STEAM_PER_WATER;
        energy += MaterialUnits.convert(used / BoilerProcess.STEAM_PER_HEAT, FULL_EFFICIENCY, efficiency, Rounding.DOWN);
        steam -= used;
        surroundings.exhaust(water);
    }

    private int readTemperature() {
        if (energy <= 0) return 0;
        return (int) (energy >= capacity ? HOTTEST : 1 + energy * HOTTEST / capacity);
    }

    /** Uses energy for every stroke, no matter whether anything is in front of it. */
    private void strike(Surroundings surroundings) {
        long strength = output * (temperature + 1) / 16;
        active = !stopped && energy > strength && strength * 2 > output;
        if (!active) return;
        surroundings.strike(stroke < STROKE_PHASES / 2 ? strength : -strength);
        energy -= strength;
    }

    /** The first time only makes it as hot as it gets, because the last reading may be a second old. */
    private void overheat(Surroundings surroundings) {
        energy = capacity - 1;
        if (temperature < HOTTEST) {
            temperature = HOTTEST;
            return;
        }
        stopped = true;
        steam = 0;
        surroundings.vent();
    }
}
