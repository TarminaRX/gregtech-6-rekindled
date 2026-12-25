package gregtech.machine.rotation;

import gregtech.machine.processing.PacketLimits;
import gregtech.machine.steam.BoilerProcess;
import gregtech.machine.steam.EngineProcess;

/**
 * Turns steam into rotation. Free of Minecraft classes.
 *
 * <p>All the steam it has is used at once and lasts for two ticks. If that is more than it can turn into rotation, it
 * races and gives nothing at all, so a turbine needs a pipe that does not deliver too much.
 */
public final class SteamTurbineProcess {
    interface Surroundings extends ConverterProcess.Surroundings {
        /** Used steam comes out as distilled water. */
        void exhaust(long distilledWater);
    }

    private static final int TANK_SIZE = 4;

    private final ConverterProcess converter;
    private long steam;
    private long usedSteam;
    private long energyNextTick;
    private boolean counterclockwise;

    /**
     * @param input  recommended amount of steam per tick
     * @param output recommended speed
     */
    public SteamTurbineProcess(long input, long output) {
        converter = new ConverterProcess(input, output, 1);
    }

    void load(long energy, long steam, long usedSteam, long energyNextTick, boolean counterclockwise) {
        converter.load(energy, false);
        this.steam = steam;
        this.usedSteam = usedSteam;
        this.energyNextTick = energyNextTick;
        this.counterclockwise = counterclockwise;
    }

    /** How much steam it can work with, in litres per tick. */
    public PacketLimits input() {
        return converter.input();
    }

    /** How fast it turns. */
    public PacketLimits output() {
        return converter.output();
    }

    public long energy() {
        return converter.energy();
    }

    public long steam() {
        return steam;
    }

    public long steamCapacity() {
        return input().maximum() * TANK_SIZE;
    }

    /** Steam that was used, but is not enough for a drop of water yet. */
    long usedSteam() {
        return usedSteam;
    }

    /** The second half of the energy of the last steam. */
    long energyNextTick() {
        return energyNextTick;
    }

    public boolean isActive() {
        return converter.isActive();
    }

    public boolean isFast() {
        return converter.isFast();
    }

    public boolean isCounterclockwise() {
        return counterclockwise;
    }

    /** What is inside is lost, as in all machines that change their direction. */
    void changeDirection() {
        counterclockwise = !counterclockwise;
        converter.clear();
    }

    /** What a plunger does. @return how much steam that was */
    long letSteamOut() {
        long amount = steam;
        steam = 0;
        return amount;
    }

    /** @return how much of the steam fits in */
    long steamAccepted(long offered) {
        return Math.min(offered, steamCapacity() - steam);
    }

    void addSteam(long amount) {
        steam += amount;
    }

    void tick(Surroundings surroundings) {
        if (energyNextTick > 0) {
            converter.add(energyNextTick);
            energyNextTick = 0;
        } else if (steam >= input().minimum() * 2) {
            useSteam(surroundings);
        }
        converter.tick(surroundings);
    }

    private void useSteam(Surroundings surroundings) {
        energyNextTick = steam / BoilerProcess.STEAM_PER_HEAT;
        converter.add(energyNextTick);
        usedSteam += steam;
        steam = 0;
        if (usedSteam < EngineProcess.STEAM_PER_WATER) return;
        surroundings.exhaust(usedSteam / EngineProcess.STEAM_PER_WATER);
        usedSteam %= EngineProcess.STEAM_PER_WATER;
    }
}
