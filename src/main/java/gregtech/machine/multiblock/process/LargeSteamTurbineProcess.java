package gregtech.machine.multiblock.process;

import gregtech.machine.processing.PacketLimits;
import gregtech.machine.rotation.ConverterProcess;
import gregtech.machine.steam.BoilerProcess;

/**
 * Turns steam into rotation. All the steam it has is used at once and lasts for two ticks, as in a small turbine.
 *
 * <p>Differences from the small one: 170 L of steam are a litre of distilled water instead of 200, the water stays in a
 * tank until something pumps it out, and it can be switched off.
 *
 * <p><b>Steam</b> goes in through the front 3x3, the main block included. <b>Distilled water</b> comes out of the
 * lowest layer, the front part of it included, and of the main block. It is not pushed out, and what does not fit is
 * lost. <b>Rotation</b> leaves through the part in the middle of the opposite wall, three blocks behind the main block,
 * on its outer side.
 *
 * <p>Call {@link #tick} only while the structure is complete.
 */
public final class LargeSteamTurbineProcess {
    public static final int STEAM_PER_WATER = 170;
    private static final int TANK_SIZE = 4;

    private final ConverterProcess converter;
    private long steam;
    private long water;
    private long usedSteam;
    private long energyNextTick;
    private boolean stopped;

    /**
     * @param input  recommended steam per tick, "gt.input"
     * @param output recommended speed, "gt.output"
     */
    public LargeSteamTurbineProcess(long input, long output) {
        converter = new ConverterProcess(input, output, 1);
    }

    /** Everything that has to be saved with the world. */
    public record State(long energy, long steam, long water, long usedSteam, long energyNextTick, boolean stopped) {}

    public State state() {
        return new State(converter.energy(), steam, water, usedSteam, energyNextTick, stopped);
    }

    public void restore(State state) {
        converter.load(state.energy, false);
        steam = state.steam;
        water = state.water;
        usedSteam = state.usedSteam;
        energyNextTick = state.energyNextTick;
        stopped = state.stopped;
    }

    /** How much steam it can work with, in litres per tick. */
    public PacketLimits input() {
        return converter.input();
    }

    public PacketLimits output() {
        return converter.output();
    }

    public long steam() {
        return steam;
    }

    /** Distilled water that waits to be pumped out. */
    public long water() {
        return water;
    }

    /** The size of both tanks. */
    public long tankCapacity() {
        return input().maximum() * TANK_SIZE;
    }

    public boolean isActive() {
        return converter.isActive();
    }

    public void setStopped(boolean stopped) {
        this.stopped = stopped;
    }

    /** @return how much of the steam fits in. Nothing does while it is switched off */
    public long steamAccepted(long offered) {
        return stopped ? 0 : Math.clamp(tankCapacity() - steam, 0, offered);
    }

    public void addSteam(long amount) {
        steam += amount;
    }

    public void removeWater(long amount) {
        water = Math.max(0, water - amount);
    }

    /** What a plunger does. @return how much was thrown away */
    public long plunge() {
        long removed = steam > 0 ? steam : water;
        if (steam > 0) steam = 0;
        else water = 0;
        return removed;
    }

    public void tick(ConverterProcess.Surroundings surroundings) {
        if (energyNextTick > 0) {
            addEnergy(energyNextTick);
            energyNextTick = 0;
        } else if (!stopped && steam >= input().minimum() * 2) {
            useSteam();
        }
        converter.tick(surroundings);
    }

    private void useSteam() {
        energyNextTick = steam / BoilerProcess.STEAM_PER_HEAT;
        addEnergy(energyNextTick);
        usedSteam += steam;
        steam = 0;
        water = Math.min(tankCapacity(), water + usedSteam / STEAM_PER_WATER);
        usedSteam %= STEAM_PER_WATER;
    }

    private void addEnergy(long amount) {
        converter.load(converter.energy() + amount, false);
    }
}
