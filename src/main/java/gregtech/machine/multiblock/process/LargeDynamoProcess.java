package gregtech.machine.multiblock.process;

import gregtech.energy.EnergyType;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.rotation.ConverterProcess;

/**
 * Turns rotation into electricity, like a small dynamo, but can be switched off.
 *
 * <p><b>Rotation</b> goes in at the front of the main block, and nowhere else. <b>Electricity</b> leaves through the
 * part in the middle of the opposite wall, three blocks behind the main block, on its outer side: one packet per tick.
 * No other part does anything.
 *
 * <p>Call {@link #tick} only while the structure is complete. Rotation is taken even while it is not.
 */
public final class LargeDynamoProcess {
    private final ConverterProcess converter;
    private boolean stopped;

    /**
     * @param input  recommended speed, "gt.input"
     * @param output recommended voltage, "gt.output"
     */
    public LargeDynamoProcess(long input, long output) {
        converter = new ConverterProcess(input, output, 1, ConverterProcess.Rules.of(EnergyType.ROTATION, EnergyType.ELECTRICITY, true));
    }

    public void load(long energy, boolean stopped) {
        converter.load(energy, false);
        this.stopped = stopped;
    }

    public PacketLimits input() {
        return converter.input();
    }

    public PacketLimits output() {
        return converter.output();
    }

    public long energy() {
        return converter.energy();
    }

    public boolean isActive() {
        return converter.isActive();
    }

    public boolean isStopped() {
        return stopped;
    }

    public void setStopped(boolean stopped) {
        this.stopped = stopped;
    }

    /** Works like {@link gregtech.energy.EnergyReceiver#insert}. */
    public long insert(long speed, long packets, boolean simulate, ConverterProcess.Surroundings surroundings) {
        return stopped ? 0 : converter.insert(speed, packets, simulate, surroundings);
    }

    public void tick(ConverterProcess.Surroundings surroundings) {
        converter.tick(surroundings);
    }
}
