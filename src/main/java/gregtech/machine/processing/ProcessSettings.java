package gregtech.machine.processing;

import gregtech.energy.EnergyType;

/**
 * How a kind of machine turns energy into progress.
 *
 * @param energyType               the energy it runs on
 * @param limits                   packet sizes it can handle; the maximum is also what it can use per tick
 * @param efficiency               in 1/10000; at 5000 every recipe costs twice the energy
 * @param cheapOverclocking        whether surplus energy speeds it up without making recipes more expensive
 * @param keepsProgressWhenIdle    whether progress survives a lack of energy
 * @param parallelRuns             how often it can do a recipe at the same time
 * @param parallelRunsTakeLonger   whether parallel runs multiply the duration instead of the power
 */
public record ProcessSettings(
        EnergyType energyType, PacketLimits limits, int efficiency, boolean cheapOverclocking,
        boolean keepsProgressWhenIdle, int parallelRuns, boolean parallelRunsTakeLonger) {}
