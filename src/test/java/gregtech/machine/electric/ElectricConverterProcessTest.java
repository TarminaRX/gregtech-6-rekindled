package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.rotation.ConverterProcess;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What electricity adds to the {@link ConverterProcess}: it is limited, can be saved, and heat has no packets. */
class ElectricConverterProcessTest {
    /**
     * The original's {@code TileEntityBase10EnergyConverter} with its {@code TE_Behavior_Energy_Stats} and
     * {@code TE_Behavior_Energy_Converter}, put together line by line for machines that take electricity.
     */
    private static final class Original {
        final long inMin, inRec, inMax, outMin, outRec, outMax, mMultiplier, mCapacity;
        final boolean mWasteEnergy, mSizeIrrelevant;
        long mEnergy;
        long mTimer;
        int mExplosionPrevention;
        boolean mActive, mCanEmitEnergy, mEmitsEnergy, overcharged;
        long wanted;
        long emittedSize;
        long emittedPackets;

        Original(long tInput, long tOutput, long tMultiplier, boolean aReversed, boolean aWaste, boolean aSizeIrrelevant) {
            mCapacity = tInput * 2;
            mWasteEnergy = aWaste;
            mSizeIrrelevant = aSizeIrrelevant;
            long aOutMin = tOutput / 2, aOutMax = tOutput * 2;
            inMin = aReversed ? aOutMin <= 8 ? 1 : aOutMin : tInput <= 16 ? 1 : tInput / 2;
            inRec = tInput;
            inMax = aReversed ? Math.max(tInput, aOutMax * tMultiplier) : tInput * 2;
            outMin = aReversed ? tInput * 3 / 4 : aOutMin;
            outRec = aReversed ? tInput : tOutput;
            outMax = aReversed ? tInput * 2 : aOutMax;
            mMultiplier = aReversed ? 1 : tMultiplier;
        }

        long doEnergyInjection(long aSize, long aAmount) {
            boolean isEnergyAcceptingFrom = mWasteEnergy || mEmitsEnergy == mCanEmitEnergy;
            if (aSize == 0 || !isEnergyAcceptingFrom) return 0;
            if (Math.abs(aSize) < inMin) return aAmount;
            aSize = Math.abs(aSize);
            if (aSize > inMax) {
                if (mExplosionPrevention < 100) {
                    mExplosionPrevention++;
                    mEnergy = 0;
                } else {
                    overcharged = true;
                }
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
            mActive = doConversion();
            if (mTimer % 600 == 5) if (!mActive && mExplosionPrevention > 0) mExplosionPrevention--;
        }

        private boolean doConversion() {
            emittedSize = 0;
            emittedPackets = 0;
            long tOutput = mEnergy * outRec / inRec;
            mCanEmitEnergy = tOutput >= outMin;
            mEmitsEnergy = false;
            if (mCanEmitEnergy) {
                // ALL_COMSUMPTION_LIMITED contains EU.
                if (tOutput > outMax) tOutput = outMax;
                emittedSize = mSizeIrrelevant ? 1 : tOutput;
                emittedPackets = mSizeIrrelevant ? tOutput * mMultiplier : mMultiplier;
                long tEmittedPackets = Math.min(wanted, emittedPackets);
                if (tEmittedPackets > 0) {
                    if (!mWasteEnergy) mEnergy -= Math.ceilDiv((mSizeIrrelevant ? tEmittedPackets : tEmittedPackets * tOutput) * inRec, outRec * mMultiplier);
                    mEmitsEnergy = true;
                }
            }
            if (mWasteEnergy) mEnergy = Math.max(0, mEnergy - inMax);
            return mCanEmitEnergy;
        }
    }

    private static final class Recorder implements ConverterProcess.Surroundings {
        long wanted;
        long size;
        long packets;
        boolean overcharged;

        @Override
        public long emit(long size, long packets) {
            this.size = size;
            this.packets = packets;
            return Math.min(wanted, packets);
        }

        @Override
        public void overcharge() {
            overcharged = true;
        }
    }

    /** Transformers, motors and heaters. */
    @ParameterizedTest
    @CsvSource({"32, 8, 4, ELECTRICITY, false", "128, 32, 4, ELECTRICITY, false", "2097152, 524288, 4, ELECTRICITY, false",
            "32, 16, 1, ROTATION, true", "8192, 4096, 1, ROTATION, true", "32, 16, 1, HEAT, true", "32, 8, 1, COLD, true"})
    void everyTickMatchesTheOriginal(long input, long output, long packets, EnergyType type, boolean wastes) {
        for (boolean reversed : wastes ? new boolean[] {false} : new boolean[] {false, true}) {
            Random random = new Random(input + output);
            Original original = new Original(input, output, packets, reversed, wastes, type.addsUpFromSmallPackets());
            ConverterProcess converter = new ConverterProcess(input, output, packets,
                    ConverterProcess.Rules.of(EnergyType.ELECTRICITY, type, wastes));
            converter.load(0, reversed);
            int stuck = 0;
            for (int tick = 0; tick < 20_000; tick++) {
                Recorder recorder = new Recorder();
                recorder.wanted = random.nextInt(4) == 0 ? 0 : random.nextInt(8);
                original.wanted = recorder.wanted;
                original.overcharged = false;
                for (int i = random.nextInt(3); i > 0; i--) {
                    long size = random.nextLong(-input * 9 / 4, input * 9 / 4);
                    long amount = random.nextLong(1, 6);
                    assertEquals(original.doEnergyInjection(size, amount), converter.insert(size, amount, false, recorder));
                }
                original.tick();
                converter.tick(recorder);
                assertEquals(original.mEnergy, converter.energy());
                assertEquals(original.emittedSize, recorder.size);
                assertEquals(original.emittedPackets, recorder.packets);
                assertEquals(original.mActive, converter.isActive());
                assertEquals(original.overcharged, recorder.overcharged);
                if (converter.isStuck()) stuck++;
            }
            assertEquals(!wastes, stuck > 0, "Only those that save their energy ever have to wait");
            assertTrue(converter.input().maximum() >= input);
        }
    }
}
