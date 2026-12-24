package gregtech.machine.rotation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteamTurbineProcessTest {
    /** The original's {@code MultiTileEntityTurbineSteam.doConversion} and what it calls, line by line. */
    private static final class Original {
        final long rec, out;
        long mEnergy, mEnergyProducedNextTick, mSteamCounter, mTank;
        long mTimer, emitted, water;
        boolean mActive;
        int mExplosionPrevention;

        Original(long input, long output) {
            rec = input;
            out = output;
        }

        void tick() {
            mTimer++;
            emitted = 0;
            water = 0;
            if (mEnergyProducedNextTick > 0) {
                mEnergy += mEnergyProducedNextTick;
                mEnergyProducedNextTick = 0;
            } else if (mTank >= rec / 2 * 2) {
                long tSteam = mTank;
                mSteamCounter += tSteam;
                mEnergy += tSteam / 2;
                mEnergyProducedNextTick += tSteam / 2;
                mTank = 0;
                if (mSteamCounter >= 200) {
                    water = mSteamCounter / 200;
                    mSteamCounter %= 200;
                }
            }
            long tOutput = mEnergy * out / rec;
            mActive = tOutput >= out / 2;
            if (mActive && tOutput > out * 2) {
                mEnergy = 0;
                return;
            }
            if (mActive) emitted = tOutput;
            mEnergy = Math.max(0, mEnergy - rec * 2);
        }
    }

    private static final class Recorder implements SteamTurbineProcess.Surroundings {
        long speed;
        long water;

        @Override
        public long emit(long size, long packets) {
            speed = size;
            assertEquals(1, packets);
            return 0;
        }

        @Override
        public void overcharge() {}

        @Override
        public void exhaust(long distilledWater) {
            water = distilledWater;
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {16, 24, 32, 64, 96, 128, 256, 384, 512, 768, 1024, 2048})
    void everyTickMatchesTheOriginal(long output) {
        long input = output * 3;
        Random random = new Random(output);
        Original original = new Original(input, output);
        SteamTurbineProcess turbine = new SteamTurbineProcess(input, output);
        long steam = input;
        for (int tick = 0; tick < 50_000; tick++) {
            if (random.nextInt(200) == 0) steam = random.nextLong(input * 3);
            long accepted = turbine.steamAccepted(steam);
            assertEquals(Math.min(steam, input * 2 * 4 - original.mTank), accepted);
            original.mTank += accepted;
            turbine.addSteam(accepted);

            Recorder recorder = new Recorder();
            turbine.tick(recorder);
            original.tick();
            assertEquals(original.mEnergy, turbine.energy());
            assertEquals(original.mTank, turbine.steam());
            assertEquals(original.emitted, recorder.speed);
            assertEquals(original.water, recorder.water);
            assertEquals(original.mActive, turbine.isActive());
        }
    }

    /** 48 L of steam are worth 24 HU, and become 16 RU: two thirds. */
    @Test
    void theRecommendedSteamGivesTheRecommendedSpeed() {
        SteamTurbineProcess turbine = new SteamTurbineProcess(48, 16);
        long water = 0;
        for (int tick = 0; tick < 1_000; tick++) {
            turbine.addSteam(turbine.steamAccepted(48));
            Recorder recorder = new Recorder();
            turbine.tick(recorder);
            // From the second tick on, it uses the steam of two ticks at once and spreads it over two ticks.
            if (tick >= 2) assertEquals(16, recorder.speed);
            water += recorder.water;
        }
        assertEquals(48_000 / 200, water, 1);
    }

    /** Twice the recommended amount is the most it can use. More than that makes it race, and nothing comes out. */
    @Test
    void tooMuchSteamStopsIt() {
        assertEquals(32, speedWith(96));
        assertEquals(0, speedWith(100));
        assertEquals(0, speedWith(1_000));
        assertEquals(8, speedWith(24));
        assertTrue(speedWith(10) >= 8, "A little steam is saved up until it is enough for a short turn");
    }

    private static long speedWith(long steam) {
        SteamTurbineProcess turbine = new SteamTurbineProcess(48, 16);
        long fastest = 0;
        for (int tick = 0; tick < 100; tick++) {
            turbine.addSteam(turbine.steamAccepted(steam));
            Recorder recorder = new Recorder();
            turbine.tick(recorder);
            if (tick >= 10) fastest = Math.max(fastest, recorder.speed);
        }
        return fastest;
    }
}
