package gregtech.machine.multiblock.process;

import gregtech.machine.processing.PacketLimits;
import gregtech.machine.rotation.ConverterProcess;

import java.util.List;
import java.util.stream.Stream;

/**
 * Burns gas and turns its heat into rotation.
 *
 * <p>It always burns as much as gives the most it can use in a tick, which is twice the recommended amount. If there is
 * less, it burns all of that, and what is too little for the fuel's smallest amount is lost. What it burned beyond a
 * tick's worth is kept for the next one, but whatever nobody takes is lost. It stops as soon as one of its three exhaust
 * tanks is half full.
 *
 * <p><b>Fuel</b> goes in through the front 3x3, the main block included. <b>Exhaust</b> comes out of the lowest layer,
 * the front part of it included, and of the main block. It is not pushed out. <b>Rotation</b> leaves through the part in
 * the middle of the opposite wall, three blocks behind the main block, on its outer side.
 *
 * <p>Call {@link #tick} only while the structure is complete.
 */
public final class LargeGasTurbineProcess<F> {
    private static final int EXHAUST_TANKS = 3;
    private static final int FUEL_TANK_SIZE = 4;
    private static final int EXHAUST_TANK_SIZE = 16;
    /** Unused heat stays, and too much of it only means full speed. */
    private static final ConverterProcess.Rules RULES = new ConverterProcess.Rules(false, true, false);

    private final ConverterProcess converter;
    private final FluidFuel.Lookup<F> fuels;
    private final ProcessTank<F> fuelTank;
    private final List<ProcessTank<F>> exhaustTanks;
    private boolean stopped;

    /**
     * @param input  recommended heat per tick, "gt.input"
     * @param output recommended speed, "gt.output"
     */
    public LargeGasTurbineProcess(long input, long output, FluidFuel.Lookup<F> fuels) {
        converter = new ConverterProcess(input, output, 1, RULES);
        this.fuels = fuels;
        long maximum = input().maximum();
        fuelTank = new ProcessTank<>(maximum * FUEL_TANK_SIZE);
        exhaustTanks = Stream.generate(() -> new ProcessTank<F>(maximum * EXHAUST_TANK_SIZE)).limit(EXHAUST_TANKS).toList();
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

    public ProcessTank<F> fuelTank() {
        return fuelTank;
    }

    public List<ProcessTank<F>> exhaustTanks() {
        return exhaustTanks;
    }

    /** Whether the tank for fuel is open for a fluid. */
    public boolean accepts(F fluid) {
        return !stopped && fuels.find(fluid) != null;
    }

    /**
     * The tank that a pipe gets if it does not ask for a certain fluid. They take turns, a second each.
     *
     * @param gameTime ticks of the server
     * @return null if there is no exhaust
     */
    public ProcessTank<F> tankToDrain(long gameTime) {
        for (int i = 0; i < EXHAUST_TANKS; i++) {
            ProcessTank<F> tank = exhaustTanks.get((int) ((gameTime / 20 + i) % EXHAUST_TANKS));
            if (!tank.isEmpty()) return tank;
        }
        return null;
    }

    /** What a plunger does: it empties the first tank that has anything, exhaust first. @return how much that was */
    public long plunge() {
        for (ProcessTank<F> tank : exhaustTanks) if (!tank.isEmpty()) return tank.drain(tank.amount());
        return fuelTank.drain(fuelTank.amount());
    }

    public void tick(ConverterProcess.Surroundings surroundings) {
        long maximum = input().maximum();
        long energy = converter.energy();
        if (energy >= maximum) {
            converter.load(maximum, false);
            converter.tick(surroundings);
            converter.load(energy - maximum, false);
            return;
        }
        // Heat that is not enough for a whole tick only helps if there is fuel to add to it.
        if (!burn()) converter.clear();
        converter.tick(surroundings);
    }

    private boolean burn() {
        if (stopped || fuelTank.isEmpty() || !exhaustTanks.stream().allMatch(ProcessTank::isUnderHalf)) return false;
        FluidFuel<F> fuel = fuels.find(fuelTank.fluid());
        if (fuel == null) return false;
        long wanted = Math.ceilDiv(input().maximum() - converter.energy(), fuel.energy());
        long uses = Math.min(wanted, fuelTank.amount() / fuel.litres());
        if (uses < wanted) fuelTank.empty();
        else fuelTank.drain(uses * fuel.litres());
        if (uses <= 0) return false;
        converter.load(converter.energy() + uses * fuel.energy(), false);
        // Without room for its exhaust, the fuel burns for nothing.
        if (!release(fuel, uses)) converter.clear();
        return true;
    }

    private boolean release(FluidFuel<F> fuel, long uses) {
        boolean released = true;
        for (int i = 0; i < Math.min(EXHAUST_TANKS, fuel.exhaust().size()); i++) {
            FluidAmount<F> exhaust = new FluidAmount<>(fuel.exhaust().get(i).fluid(), fuel.exhaust().get(i).amount() * uses);
            ProcessTank<F> tank = exhaustTanks.get(i);
            if (tank.fits(exhaust)) tank.fill(exhaust.fluid(), exhaust.amount());
            else released = false;
        }
        return released;
    }
}
