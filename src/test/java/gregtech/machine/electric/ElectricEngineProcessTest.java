package gregtech.machine.electric;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElectricEngineProcessTest {
    /** The original's {@code MultiTileEntityEngineElectric}, copied line by line. */
    private static final class Original {
        final long mInput, mOutput;
        int mState = 15, mPiston;
        long mEnergy, stroke;
        boolean mActive, overcharged;

        Original(long input, long output) {
            mInput = input;
            mOutput = output;
        }

        void onTick2(long aTimer) {
            stroke = 0;
            if (mActive && aTimer % (32 - mState) == 0) {
                mPiston += 1;
                mPiston &= 3;
            }
            long tOutput = (mOutput * (mState + 1)) / 16;
            long tInput = ((mInput * (mState + 1)) / 16) + ((mInput * (mState + 1)) % 16 == 0 ? 0 : 1);
            mActive = mEnergy >= tInput;
            if (mActive) {
                stroke = mPiston > 1 ? -tOutput : tOutput;
                mEnergy -= tInput;
            }
        }

        long doEnergyInjection(long aSize, long aAmount) {
            if (aSize == 0) return 0;
            if (Math.abs(aSize) < mInput / 2) return aAmount;
            long tInputMax = mInput * 2;
            aSize = Math.abs(aSize);
            if (aSize > tInputMax) {
                overcharged = true;
                return aAmount;
            }
            // It would even accept a negative number if it was too full.
            long tInput = Math.max(0, Math.min(tInputMax - mEnergy, aSize * aAmount));
            long tConsumed = Math.min(aAmount, (tInput / aSize) + (tInput % aSize != 0 ? 1 : 0));
            mEnergy += tConsumed * aSize;
            return tConsumed;
        }
    }

    private static final class Recorder implements ElectricEngineProcess.Surroundings {
        long stroke;
        boolean overcharged;

        @Override
        public void strike(long strength) {
            stroke = strength;
        }

        @Override
        public void overcharge() {
            overcharged = true;
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {32, 128, 512, 2048, 8192})
    void everyTickMatchesTheOriginal(long input) {
        Random random = new Random(input);
        Original original = new Original(input, input / 2);
        ElectricEngineProcess engine = new ElectricEngineProcess(input, input / 2);
        int strokes = 0;
        for (int tick = 1; tick <= 50_000; tick++) {
            if (random.nextInt(500) == 0) {
                original.mState = random.nextInt(32);
                engine.set(original.mState);
            }
            Recorder recorder = new Recorder();
            original.overcharged = false;
            if (random.nextInt(3) > 0) {
                long size = random.nextLong(-input * 9 / 4, input * 9 / 4);
                long amount = random.nextLong(1, 4);
                assertEquals(original.doEnergyInjection(size, amount), engine.insert(size, amount, false, recorder));
            }
            original.onTick2(tick);
            engine.tick(recorder);
            assertEquals(original.mEnergy, engine.energy());
            assertEquals(original.stroke, recorder.stroke);
            assertEquals(original.mPiston, engine.stroke());
            assertEquals(original.mActive, engine.isActive());
            assertEquals(original.overcharged, recorder.overcharged);
            if (recorder.stroke != 0) strokes++;
        }
        assertTrue(strokes > 10_000);
    }
}
