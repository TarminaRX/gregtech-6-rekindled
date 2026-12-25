package gregtech.machine.flux;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

/**
 * One side of a machine that runs on flux or makes it, as other mods see it. A machine that makes flux pushes it out by
 * itself, so nothing can be pulled out, as in the original. The cables of other mods should attach to it all the same.
 *
 * @param input    where flux goes, or null if this side only gives it
 * @param stored   how much is in there
 * @param capacity how much fits in
 */
public record FluxAccess(@Nullable EnergyReceiver input, LongSupplier stored, long capacity) implements IEnergyStorage {
    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        return input == null || amount <= 0 ? 0 : (int) input.insert(EnergyType.FLUX, 1, amount, simulate);
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return (int) Math.min(Integer.MAX_VALUE, stored.getAsLong());
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) Math.min(Integer.MAX_VALUE, capacity);
    }

    @Override
    public boolean canExtract() {
        return input == null;
    }

    @Override
    public boolean canReceive() {
        return input != null;
    }
}
