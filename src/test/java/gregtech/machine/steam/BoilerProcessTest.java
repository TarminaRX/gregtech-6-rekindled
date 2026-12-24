package gregtech.machine.steam;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoilerProcessTest {
    /** The tick of the original's {@code MultiTileEntityBoilerTank}, copied line by line. */
    private static final class Original {
        final long mOutput;
        final long mCapacity;
        long mEnergy;
        long water;
        long steam;
        short mEfficiency = 10000;
        short mCoolDownResetTimer = 128;
        byte mBarometer;
        long emitted;
        boolean exploded;

        Original(long output) {
            mOutput = output;
            mCapacity = output * 10000;
        }

        void inject(long heat) {
            mEnergy += Math.abs(heat);
            mCoolDownResetTimer = (short) Math.max(mCoolDownResetTimer, 32);
        }

        void tick(boolean oneInTen, boolean distilled, boolean hasPipe) {
            long tConversions = Math.min(mCapacity / 2560, Math.min(mEnergy / 80, water));
            if (tConversions > 0) {
                water -= tConversions;
                if (oneInTen && mEfficiency > 5000 && water > 0 && !distilled) {
                    mEfficiency = (short) (mEfficiency - tConversions);
                    if (mEfficiency < 5000) mEfficiency = 5000;
                }
                steam = steam + tConversions * mEfficiency * 160 / 10000;
                mEnergy -= tConversions * 80;
                mCoolDownResetTimer = 128;
            }
            if (mCoolDownResetTimer-- <= 0) {
                mCoolDownResetTimer = 0;
                mEnergy -= (mOutput * 64) / 2;
                steam -= Math.min(steam, mOutput * 64);
                if (mEnergy <= 0) {
                    mEnergy = 0;
                    mCoolDownResetTimer = 128;
                }
            }
            long tAmount = steam - mCapacity / 2;
            emitted = 0;
            if (tAmount > 0 && hasPipe) {
                emitted = Math.min(tAmount > mCapacity / 4 ? mOutput * 2 : mOutput, tAmount);
                steam -= emitted;
            }
            mBarometer = (byte) (steam <= 0 ? 0 : steam >= mCapacity ? 31 : 1 + steam * 30 / mCapacity);
            exploded = mEnergy > mCapacity || steam >= mCapacity;
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {32, 40, 48, 56, 64, 192, 224, 256, 512, 2048})
    void everyTickMatchesTheOriginal(long output) {
        Random random = new Random(output);
        for (int run = 0; run < 40; run++) {
            Original original = new Original(output);
            BoilerProcess boiler = new BoilerProcess(output);
            long heat = random.nextLong(output * 2);
            boolean distilled = random.nextInt(4) == 0;
            boolean hasPipe = random.nextInt(4) > 0;
            boolean isHeated = true;
            for (int tick = 0; tick < 30_000 && !original.exploded; tick++) {
                if (random.nextInt(4_000) == 0) isHeated = !isHeated;
                if (isHeated) {
                    original.inject(heat);
                    boiler.addHeat(heat);
                }
                if (random.nextInt(100) == 0) original.water = Math.min(4_000, original.water + random.nextInt(1_000));
                boolean oneInTen = random.nextInt(10) == 0;

                long boiling = boiler.boilingWater(original.water);
                if (boiling > 0 && oneInTen && original.water > boiling && !distilled) boiler.addLimescale(boiling);
                boiler.boil(boiling);
                boiler.coolDown();
                long emitted = hasPipe ? boiler.steamToEmit() : 0;
                boiler.removeSteam(emitted);
                original.tick(oneInTen, distilled, hasPipe);

                assertEquals(original.mEnergy, boiler.heat());
                assertEquals(original.steam, boiler.steam());
                assertEquals(original.mEfficiency, boiler.efficiency());
                assertEquals(original.emitted, emitted);
                assertEquals(original.mBarometer, boiler.gauge());
                assertEquals(original.exploded, boiler.bursts());
            }
        }
    }

    @Test
    void explodesHarderWithMoreSteam() {
        BoilerProcess boiler = new BoilerProcess(32);
        assertEquals(1, boiler.explosionStrength());
        boiler.load(0, 160_000, 10_000);
        assertEquals(4, boiler.explosionStrength());
        assertTrue(boiler.isDangerousToOpen());
        assertTrue(boiler.isDangerousToRemove());
        boiler.load(0, 32_000, 10_000);
        assertFalse(boiler.isDangerousToRemove());
    }

    @Test
    void burnsDependOnHeatAndSteam() {
        BoilerProcess boiler = new BoilerProcess(32);
        boiler.load(1_000, 2_000, 10_000);
        assertEquals(0, boiler.burn());
        boiler.load(3_000, 4_000, 10_000);
        assertEquals(2.5F, boiler.burn());
    }

    @Test
    void scrapingLetsEverythingOut() {
        BoilerProcess boiler = new BoilerProcess(32);
        boiler.load(500, 600, 7_500);
        assertEquals(2_500, boiler.removeLimescale());
        assertEquals(10_000, boiler.efficiency());
        assertEquals(0, boiler.heat());
        assertEquals(0, boiler.steam());
    }
}
