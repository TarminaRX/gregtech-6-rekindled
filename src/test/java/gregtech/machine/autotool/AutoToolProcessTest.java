package gregtech.machine.autotool;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Both compared with the original's {@code MultiTileEntityAutoToolHammer} and {@code MultiTileEntityAutoToolIgniter}, copied line by line. */
class AutoToolProcessTest {
    private static final class OriginalHammer {
        final long mInput;
        boolean mPullingBack;
        long mEnergy;
        long struck;
        long exploded;

        OriginalHammer(long input) {
            mInput = input;
        }

        long doEnergyInjection(long aSize, long aAmount, boolean aDoInject) {
            return aSize != 0 ? Math.abs(aSize) >= mInput / 8 ? doInject(aSize, aAmount, aDoInject) : aAmount : 0;
        }

        long doInject(long aSize, long aAmount, boolean aDoInject) {
            if (aSize > 0) {
                if (aDoInject) {
                    mPullingBack = false;
                    mEnergy += aSize * aAmount;
                    if (aSize > mInput * 2) exploded = aSize;
                }
            } else if (aDoInject) {
                mPullingBack = true;
            }
            return aAmount;
        }

        void onTick() {
            struck = 0;
            if (mPullingBack && mEnergy > 0) {
                struck = mEnergy;
                mEnergy = 0;
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {8, 32, 512})
    void hammersStrikeLikeTheOriginal(long input) {
        Random random = new Random(input);
        OriginalHammer original = new OriginalHammer(input);
        AutoHammerProcess port = new AutoHammerProcess(input);
        int blows = 0;
        for (int tick = 0; tick < 20_000; tick++) {
            long size = random.nextInt((int) input * 5 / 2 + 1) * (tick / 7 % 2 == 0 ? 1 : -1);
            long packets = 1 + random.nextInt(3);
            boolean simulate = random.nextInt(4) == 0;
            original.exploded = 0;
            long[] exploded = new long[1];
            assertEquals(original.doEnergyInjection(size, packets, !simulate), port.insert(size, packets, simulate, stroke -> exploded[0] = stroke));
            assertEquals(original.exploded, exploded[0]);
            long[] struck = new long[1];
            original.onTick();
            port.tick(energy -> struck[0] = energy);
            assertEquals(original.struck, struck[0]);
            assertEquals(original.mEnergy, port.energy());
            assertEquals(original.mPullingBack, port.isPullingBack());
            if (struck[0] > 0) blows++;
        }
        assertTrue(blows > 500);
    }

    private static final class OriginalIgniter {
        final long mInput;
        boolean mStopped;
        byte mCoolDown;
        long mEnergy;
        int sparks;
        int overcharges;

        OriginalIgniter(long input) {
            mInput = input;
        }

        long doEnergyInjection(long aSize, long aAmount, boolean aDoInject) {
            return aSize != 0 && !mStopped ? Math.abs(aSize) >= mInput / 2 ? doInject(aSize, aAmount, aDoInject) : aAmount : 0;
        }

        long doInject(long aSize, long aAmount, boolean aDoInject) {
            aAmount = Math.min(aAmount, 1);
            if (aDoInject && mEnergy < mInput * 10) {
                if (aSize > mInput * 2) overcharges++;
                else if (mCoolDown <= 0) mEnergy += aSize * aAmount;
            }
            return aAmount;
        }

        void onTick(long time) {
            if (time % 10 == 0) {
                if (mCoolDown > 0) mCoolDown--;
                if (mEnergy > 0) {
                    sparks++;
                    mEnergy = 0;
                    mCoolDown = 10;
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {8, 32, 8192})
    void ignitersSparkLikeTheOriginal(long input) {
        Random random = new Random(input);
        OriginalIgniter original = new OriginalIgniter(input);
        AutoIgniterProcess port = new AutoIgniterProcess(input);
        int[] sparks = new int[1];
        int[] overcharges = new int[1];
        for (int tick = 0; tick < 50_000; tick++) {
            if (random.nextInt(500) == 0) {
                original.mStopped = !original.mStopped;
                port.setStopped(original.mStopped);
            }
            if (random.nextInt(3) == 0) {
                long size = random.nextInt((int) input * 5 / 2 + 1);
                long packets = random.nextInt(3);
                boolean simulate = random.nextInt(4) == 0;
                assertEquals(original.doEnergyInjection(size, packets, !simulate), port.insert(size, packets, simulate, () -> overcharges[0]++));
            }
            original.onTick(tick);
            port.tick(() -> sparks[0]++);
            assertEquals(original.mEnergy, port.energy());
            assertEquals(original.sparks, sparks[0]);
            assertEquals(original.overcharges, overcharges[0]);
        }
        assertTrue(sparks[0] > 100 && overcharges[0] > 100);
    }
}
