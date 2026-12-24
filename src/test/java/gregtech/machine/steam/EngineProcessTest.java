package gregtech.machine.steam;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngineProcessTest {
    /** The tick of the original's {@code MultiTileEntityEngineSteam}, copied line by line. */
    private static final class Original {
        final long mOutput;
        final long mCapacity;
        final long mEfficiency;
        boolean mStopped;
        boolean mActive;
        byte mState;
        byte mPiston;
        long mEnergy;
        long tank;
        long water;
        long stroke;
        boolean fizzed;

        Original(long output, long capacity, long efficiency) {
            mOutput = output;
            mCapacity = capacity;
            mEfficiency = efficiency;
        }

        void tick(long aTimer) {
            water = 0;
            stroke = 0;
            fizzed = false;
            if (mActive && aTimer % (32 - mState) == 0) {
                mPiston += 1;
                mPiston &= 3;
            }
            if (!mStopped) {
                long tConversions = tank / 200;
                if (tConversions > 0) {
                    mEnergy += tConversions * 200 / 2 * mEfficiency / 10000;
                    tank -= tConversions * 200;
                    water = tConversions;
                }
            }
            if (aTimer % 20 == 0) {
                long scale = mEnergy <= 0 ? 0 : mEnergy >= mCapacity ? 32 : 1 + mEnergy * 31 / mCapacity;
                mState = (byte) Math.min(31, scale);
            }
            long tOutput = (mOutput * (mState + 1)) / 16;
            mActive = (!mStopped && mEnergy > tOutput && tOutput * 2 > mOutput);
            if (mActive) {
                stroke = mPiston > 1 ? -tOutput : tOutput;
                mEnergy -= tOutput;
            }
            if (mEnergy >= mCapacity) {
                mEnergy = mCapacity - 1;
                if (mState > 30) {
                    mStopped = true;
                    tank = 0;
                    fizzed = true;
                } else {
                    mState = 31;
                }
            }
            if (mStopped && mEnergy > 0) mEnergy = Math.max(0, mEnergy - Math.max(1, mCapacity / 64));
        }
    }

    private static final class Recorder implements EngineProcess.Surroundings {
        long water;
        long stroke;
        boolean fizzed;

        @Override
        public void exhaust(long distilledWater) {
            water += distilledWater;
        }

        @Override
        public void strike(long strength) {
            stroke += strength;
        }

        @Override
        public void vent() {
            fizzed = true;
        }
    }

    @ParameterizedTest
    @CsvSource({"8, 16000, 3000", "10, 20000, 4000", "12, 24000, 5000", "8, 16000, 6400", "16, 32000, 5000",
            "48, 96000, 6300", "64, 128000, 6000", "256, 512000, 5800"})
    void everyTickMatchesTheOriginal(long output, long capacity, int efficiency) {
        Random random = new Random(output);
        boolean anyOverheated = false;
        for (int run = 0; run < 40; run++) {
            Original original = new Original(output, capacity, efficiency);
            EngineProcess engine = new EngineProcess(output, capacity, efficiency);
            long steam = random.nextLong(output * 25);
            for (int tick = 0; tick < 10_000; tick++) {
                if (random.nextInt(1_000) == 0) steam = random.nextLong(output * 25);
                long accepted = engine.steamAccepted(steam);
                assertEquals(original.mStopped ? 0 : Math.min(steam, 400 * output - original.tank), accepted);
                original.tank += accepted;
                engine.addSteam(accepted);

                Recorder recorder = new Recorder();
                engine.tick(recorder);
                original.tick(tick);

                assertEquals(original.mEnergy, engine.energy());
                assertEquals(original.tank, engine.steam());
                assertEquals(original.mState, engine.temperature());
                assertEquals(original.mPiston, engine.stroke());
                assertEquals(original.mActive, engine.isActive());
                assertEquals(original.mStopped, engine.isStopped());
                assertEquals(original.water, recorder.water);
                assertEquals(original.stroke, recorder.stroke);
                assertEquals(original.fizzed, recorder.fizzed);
                anyOverheated |= engine.isStopped();
            }
        }
        assertTrue(anyOverheated, "The test should cover that as well");
    }

    /** What the boiler of the same material gives keeps an engine at its normal strength. */
    @Test
    void theBronzeBoilerRunsTheBronzeEngineForever() {
        EngineProcess engine = new EngineProcess(12, 24_000, 5_000);
        long pushes = 0;
        long pulls = 0;
        for (int tick = 0; tick < 20_000; tick++) {
            engine.addSteam(engine.steamAccepted(48));
            Recorder recorder = new Recorder();
            engine.tick(recorder);
            if (tick < 10_000) continue;
            if (recorder.stroke > 0) pushes += recorder.stroke;
            else pulls -= recorder.stroke;
        }
        assertFalse(engine.isStopped());
        assertEquals(60_000, pushes, 1_000);
        assertEquals(60_000, pulls, 1_000);
    }
}
