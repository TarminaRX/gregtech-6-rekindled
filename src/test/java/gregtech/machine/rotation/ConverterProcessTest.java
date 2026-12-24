package gregtech.machine.rotation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConverterProcessTest {
    /**
     * The original's {@code TileEntityBase10EnergyConverter}, {@code TE_Behavior_Energy_Stats} and
     * {@code TE_Behavior_Energy_Converter}, put together line by line for machines that waste energy.
     */
    private static final class Original {
        long inMin, inRec, inMax, outMin, outRec, outMax, mMultiplier;
        long mCapacity;
        long mEnergy;
        long mTimer;
        int mExplosionPrevention;
        boolean mActive, mFast, mNegativeInput;
        long emitted;
        long emittedPackets;
        boolean overcharged;

        Original(long tInput, long tOutput, long tMultiplier, boolean aReversed) {
            mCapacity = tInput * 2;
            long aInMin = tInput <= 16 ? 1 : tInput / 2, aInMax = tInput * 2;
            long aOutMin = tOutput / 2, aOutMax = tOutput * 2;
            if (aReversed) {
                inMin = aOutMin <= 8 ? 1 : aOutMin;
                inRec = tInput;
                inMax = Math.max(tInput, aOutMax * tMultiplier);
                outMin = tInput * 3 / 4;
                outRec = tInput;
                outMax = aInMax;
                mMultiplier = 1;
            } else {
                inMin = aInMin;
                inRec = tInput;
                inMax = aInMax;
                outMin = aOutMin;
                outRec = tOutput;
                outMax = aOutMax;
                mMultiplier = tMultiplier;
            }
        }

        void overload() {
            if (mExplosionPrevention < 100) {
                mExplosionPrevention++;
                mEnergy = 0;
            } else {
                overcharged = true;
            }
        }

        long doEnergyInjection(long aSize, long aAmount) {
            if (aSize == 0) return 0;
            if (Math.abs(aSize) < inMin) return aAmount;
            mNegativeInput = aSize < 0;
            aSize = Math.abs(aSize);
            if (aSize > inMax) {
                overload();
                return aAmount;
            }
            if (mEnergy >= mCapacity) return 0;
            long tInput = Math.min(mCapacity - mEnergy, aSize * aAmount);
            long tConsumed = Math.min(aAmount, (tInput / aSize) + (tInput % aSize != 0 ? 1 : 0));
            mEnergy += tConsumed * aSize;
            return tConsumed;
        }

        void tick() {
            mTimer++;
            emitted = 0;
            emittedPackets = 0;
            mActive = doConversion();
            if (mTimer % 600 == 5) {
                if (!mActive && mExplosionPrevention > 0) mExplosionPrevention--;
            }
        }

        private boolean doConversion() {
            long tOutput = mEnergy * outRec / inRec;
            boolean mCanEmitEnergy = tOutput >= outMin;
            mFast = tOutput > outRec;
            if (mCanEmitEnergy) {
                if (tOutput > outMax) {
                    if (mTimer > 2) overload();
                    mEnergy = 0;
                    return true;
                }
                emitted = tOutput;
                emittedPackets = mMultiplier;
            }
            mEnergy = Math.max(0, mEnergy - inMax);
            return mCanEmitEnergy;
        }
    }

    private static final class Recorder implements ConverterProcess.Surroundings {
        long size;
        long packets;
        boolean overcharged;

        @Override
        public long emit(long size, long packets) {
            this.size = size;
            this.packets = packets;
            return 0;
        }

        @Override
        public void overcharge() {
            overcharged = true;
        }
    }

    /** Transformers and rotation engines of wood, bronze, steel and adamantium. */
    @ParameterizedTest
    @CsvSource({"8, 2, 4", "32, 8, 4", "128, 32, 4", "2097152, 524288, 4", "8, 4, 1", "32, 16, 1", "128, 64, 1", "2097152, 1048576, 1"})
    void everyTickMatchesTheOriginal(long input, long output, long packets) {
        for (boolean reversed : new boolean[] {false, true}) {
            Random random = new Random(input + output);
            Original original = new Original(input, output, packets, reversed);
            ConverterProcess converter = new ConverterProcess(input, output, packets);
            converter.load(0, reversed);
            boolean everOvercharged = false;
            for (int tick = 0; tick < 20_000; tick++) {
                Recorder recorder = new Recorder();
                original.overcharged = false;
                for (int i = random.nextInt(3); i > 0; i--) {
                    // A few of them are too fast.
                    long size = random.nextLong(-input * 9 / 4, input * 9 / 4);
                    long amount = random.nextLong(1, 6);
                    if (Math.abs(size) <= converter.input().maximum()) {
                        assertEquals(converter.insert(size, amount, true, recorder), converter.insert(size, amount, true, recorder));
                    }
                    assertEquals(original.doEnergyInjection(size, amount), converter.insert(size, amount, false, recorder));
                }
                original.tick();
                converter.tick(recorder);
                assertEquals(original.mEnergy, converter.energy());
                assertEquals(original.emitted, recorder.size);
                assertEquals(original.emittedPackets, recorder.packets);
                assertEquals(original.mActive, converter.isActive());
                assertEquals(original.mFast, converter.isFast());
                assertEquals(original.mNegativeInput, converter.isNegative());
                assertEquals(original.overcharged, recorder.overcharged);
                everOvercharged |= recorder.overcharged;
            }
            assertTrue(everOvercharged, "The test should cover that as well");
        }
    }

    @Test
    void aTransformerTradesSpeedForPowerWithoutAnyLoss() {
        ConverterProcess transformer = new ConverterProcess(32, 8, 4);
        Recorder recorder = new Recorder();
        assertEquals(1, transformer.insert(32, 1, false, recorder));
        transformer.tick(recorder);
        assertEquals(8, recorder.size);
        assertEquals(4, recorder.packets);

        transformer.reverse();
        assertEquals(4, transformer.insert(-8, 4, false, recorder));
        transformer.tick(recorder);
        assertEquals(32, recorder.size);
        assertEquals(1, recorder.packets);
        assertTrue(transformer.isNegative());
    }

    @Test
    void askingChangesNothing() {
        ConverterProcess converter = new ConverterProcess(32, 16, 1);
        Recorder recorder = new Recorder();
        assertEquals(2, converter.insert(-32, 5, true, recorder));
        assertEquals(1, converter.insert(Long.MAX_VALUE, 1, true, recorder));
        assertEquals(0, converter.energy());
        assertFalse(converter.isNegative());
    }
}
