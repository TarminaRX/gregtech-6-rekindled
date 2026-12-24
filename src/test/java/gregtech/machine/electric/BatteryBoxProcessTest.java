package gregtech.machine.electric;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BatteryBoxProcessTest {
    /** The original's {@code TileEntityBase08Battery}, as far as energy goes. */
    private static final class OriginalBattery {
        final long mSizeMin, mSizeRec, mSizeMax, mCapacity;
        long mEnergy;

        OriginalBattery(long size, long capacity) {
            mSizeRec = size;
            mSizeMin = size / 2 <= 8 ? 1 : size / 2;
            mSizeMax = size * 2;
            mCapacity = capacity;
        }

        boolean canEnergyInjection(long aSize) {
            return aSize <= mSizeMax && aSize >= mSizeMin;
        }

        long doEnergyInjection(long aSize, long aAmount) {
            if (aAmount < 1 || !canEnergyInjection(aSize) || mEnergy >= mCapacity) return 0;
            long rAmount = Math.min(mSizeRec, aAmount);
            while (rAmount > 1 && mEnergy + rAmount * aSize > mCapacity) rAmount--;
            // It is written to the item like this, and cut off as soon as it is read again.
            mEnergy = Math.min(mCapacity, mEnergy + rAmount * aSize);
            return rAmount;
        }

        long doEnergyExtraction(long aSize, long aAmount) {
            if (aAmount < 1 || !canEnergyInjection(aSize) || mEnergy < aSize) return 0;
            long rAmount = Math.min(mSizeRec, aAmount);
            while (rAmount > 1 && mEnergy - rAmount * aSize < 0) rAmount--;
            mEnergy -= rAmount * aSize;
            return rAmount;
        }
    }

    /** The original's {@code TileEntityBase10EnergyBatBox}, copied line by line. */
    private static final class Original {
        final long mInput;
        final int invsize;
        final List<OriginalBattery> inventory;
        long mEnergy, mReceivablePower, wanted, emitted;
        boolean overcharged;

        Original(long voltage, int slots, List<OriginalBattery> batteries) {
            mInput = voltage;
            invsize = slots;
            inventory = batteries;
        }

        void onTick2(long serverTime) {
            emitted = 0;
            if (serverTime % 20 == 1) {
                switch ((int) Math.max(0, Math.min(7, mEnergy / (mInput * 40 * invsize)))) {
                    case 0 -> inventory.forEach(battery -> mEnergy += mInput * battery.doEnergyExtraction(mInput, 40));
                    case 1 -> inventory.forEach(battery -> mEnergy += mInput * battery.doEnergyExtraction(mInput, 20));
                    case 6 -> inventory.forEach(battery -> mEnergy -= mInput * battery.doEnergyInjection(mInput, 20));
                    case 7 -> inventory.forEach(battery -> mEnergy -= mInput * battery.doEnergyInjection(mInput, 40));
                    default -> {}
                }
            }
            boolean mActive = mEnergy >= mInput;
            long mBatteryCount = inventory.stream().filter(battery -> battery.canEnergyInjection(mInput)).count();
            if (mActive && mBatteryCount > 0) {
                emitted = mBatteryCount;
                mEnergy -= mInput * Math.min(wanted, mBatteryCount);
            }
            mReceivablePower = mBatteryCount * mInput * 2;
        }

        long doEnergyInjection(long aSize, long aAmount) {
            if (aSize == 0) return 0;
            if (Math.abs(aSize) < mInput / 2) return aAmount;
            if (mReceivablePower <= 0) return 0;
            aSize = Math.abs(aSize);
            if (aSize > mInput * 2) {
                overcharged = true;
                return aAmount;
            }
            if (mEnergy >= mInput * 320 * invsize) return 0;
            long tInput = Math.min(mInput * 320 * invsize - mEnergy, aSize * aAmount);
            long tConsumed = Math.min(aAmount, (tInput / aSize) + (tInput % aSize != 0 ? 1 : 0));
            while (tConsumed > 1 && (tConsumed - 1) * aSize > mReceivablePower) tConsumed--;
            mReceivablePower -= tConsumed * aSize;
            mEnergy += tConsumed * aSize;
            return tConsumed;
        }

        Activity activity() {
            return mEnergy < mInput ? Activity.NONE : mEnergy >= mInput * 300 * invsize ? Activity.ALWAYS : Activity.SOMETIMES;
        }
    }

    private static final class Battery implements BatteryBoxProcess.Battery {
        final BatteryCell cell;
        final long voltage;
        long stored;

        Battery(BatteryCell cell, long voltage) {
            this.cell = cell;
            this.voltage = voltage;
        }

        @Override
        public boolean fits() {
            return cell.fits(voltage);
        }

        @Override
        public long insert(long packets) {
            long used = cell.accepted(stored, voltage, packets);
            stored = Math.min(cell.capacity(), stored + used * voltage);
            return used;
        }

        @Override
        public long extract(long packets) {
            long used = cell.given(stored, voltage, packets);
            stored -= used * voltage;
            return used;
        }
    }

    private static final class Recorder implements BatteryBoxProcess.Surroundings {
        long wanted;
        long emitted;
        boolean overcharged;

        @Override
        public long emit(long voltage, long packets) {
            emitted = packets;
            return Math.min(wanted, packets);
        }

        @Override
        public void overcharge() {
            overcharged = true;
        }
    }

    /** With batteries of the right voltage, of the next one and of one that is far too high, through several cycles. */
    @ParameterizedTest
    @CsvSource({"8, 4", "32, 4", "32, 16", "512, 16", "2097152, 4"})
    void everyTickMatchesTheOriginal(long voltage, int slots) {
        Random random = new Random(voltage + slots);
        List<OriginalBattery> originals = new ArrayList<>();
        List<Battery> batteries = new ArrayList<>();
        for (int i = 0; i < slots - 1; i++) {
            long size = voltage << 2 * random.nextInt(2);
            long capacity = size * random.nextInt(200, 2_000) + random.nextInt(8);
            originals.add(new OriginalBattery(size, capacity));
            batteries.add(new Battery(BatteryCell.of(capacity, size), voltage));
        }
        // One always fits, or there would be nothing to see.
        originals.add(new OriginalBattery(voltage, voltage * 2_000));
        batteries.add(new Battery(BatteryCell.of(voltage * 2_000, voltage), voltage));

        Original original = new Original(voltage, slots, originals);
        BatteryBoxProcess box = new BatteryBoxProcess(voltage, slots);
        List<BatteryBoxProcess.Battery> cells = List.copyOf(batteries);
        box.count(cells);
        long highest = 0;
        for (int tick = 0; tick < 60_000; tick++) {
            boolean isCharging = tick / 10_000 % 2 == 0;
            Recorder recorder = new Recorder();
            recorder.wanted = isCharging ? random.nextInt(2) : random.nextInt(20);
            original.wanted = recorder.wanted;
            original.overcharged = false;
            for (int i = random.nextInt(isCharging ? 4 : 2); i > 0; i--) {
                long size = isCharging ? random.nextLong(voltage / 2, voltage * 2) : random.nextLong(-voltage * 9 / 4, voltage * 9 / 4);
                long amount = random.nextLong(1, 30);
                assertEquals(original.doEnergyInjection(size, amount), box.insert(size, amount, false, recorder));
            }
            original.onTick2(tick);
            if (tick % 20 == 1) box.balance(cells);
            box.tick(recorder);
            assertEquals(original.mEnergy, box.energy());
            assertEquals(original.emitted, recorder.emitted);
            assertEquals(original.overcharged, recorder.overcharged);
            assertEquals(original.activity(), box.activity());
            for (int i = 0; i < slots; i++) assertEquals(originals.get(i).mEnergy, batteries.get(i).stored);
            highest = Math.max(highest, batteries.getLast().stored);
        }
        assertTrue(highest > voltage * 1_000, "The batteries were charged");
    }

    @Test
    void withoutBatteriesItTakesNothing() {
        BatteryBoxProcess box = new BatteryBoxProcess(32, 4);
        Recorder recorder = new Recorder();
        box.count(List.of());
        box.tick(recorder);
        assertEquals(0, box.insert(32, 5, false, recorder));
        assertEquals(5, box.insert(8, 5, false, recorder), "Weak packets are gone all the same");
        assertEquals(0, box.energy());
        assertEquals(0, recorder.emitted);
    }
}
