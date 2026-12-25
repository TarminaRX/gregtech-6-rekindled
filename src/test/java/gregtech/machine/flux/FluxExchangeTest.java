package gregtech.machine.flux;

import gregtech.energy.EnergyType;
import gregtech.machine.rotation.ConverterProcess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers of flux machines, compared with the original's own code tick by tick. */
class FluxExchangeTest {
    /**
     * The original's {@code TileEntityBase10EnergyConverter} for a machine that takes flux or gives it, put together line by
     * line. Those that take it are limited in what they use. All of them waste what they cannot give away.
     */
    private static final class Original {
        final long inMin, inRec, inMax, outMin, outRec, outMax;
        final boolean takesFlux, sizeIrrelevant;
        long mEnergy, mTimer, mExplosionPrevention, emittedSize, emittedPackets;
        boolean mActive;

        Original(long input, long output, boolean takesFlux, boolean sizeIrrelevant) {
            inMin = input / 2;
            inRec = input;
            inMax = input * 2;
            outMin = output / 2;
            outRec = output;
            outMax = output * 2;
            this.takesFlux = takesFlux;
            this.sizeIrrelevant = sizeIrrelevant;
        }

        long doEnergyInjection(long aSize, long aAmount) {
            // ALL_SIZE_IRRELEVANT contains RF.
            if (!takesFlux && Math.abs(aSize) < inMin) return aAmount;
            aSize = Math.abs(aSize);
            if (aSize > inMax) {
                mExplosionPrevention++;
                mEnergy = 0;
                return aAmount;
            }
            if (mEnergy >= inMax) return 0;
            long tInput = Math.min(inMax - mEnergy, aSize * aAmount);
            long tConsumed = Math.min(aAmount, (tInput / aSize) + (tInput % aSize != 0 ? 1 : 0));
            mEnergy += tConsumed * aSize;
            return tConsumed;
        }

        void tick() {
            mTimer++;
            emittedSize = emittedPackets = 0;
            long tOutput = mEnergy * outRec / inRec;
            mActive = tOutput >= outMin;
            if (mActive) {
                if (tOutput > outMax) {
                    if (!takesFlux) {
                        mExplosionPrevention++;
                        mEnergy = 0;
                        return;
                    }
                    tOutput = outMax;
                }
                emittedSize = sizeIrrelevant ? 1 : tOutput;
                emittedPackets = sizeIrrelevant ? tOutput : 1;
            }
            mEnergy = Math.max(0, mEnergy - inMax);
        }
    }

    private static final class Recorder implements ConverterProcess.Surroundings {
        long size;
        long packets;

        @Override
        public long emit(long size, long packets) {
            this.size = size;
            this.packets = packets;
            return packets;
        }

        @Override
        public void overcharge() {}
    }

    @ParameterizedTest
    @CsvSource({"128, 16, FLUX, HEAT", "32768, 4096, FLUX, ROTATION", "128, 16, FLUX, LIGHT", "128, 8, FLUX, COLD", "512, 64, FLUX, MAGNETISM",
            "32, 88, ROTATION, FLUX", "8192, 22528, ROTATION, FLUX", "32, 16, LIGHT, ELECTRICITY"})
    void everyTickMatchesTheOriginal(long input, long output, EnergyType from, EnergyType to) {
        Random random = new Random(input + output);
        Original original = new Original(input, output, from == EnergyType.FLUX, to.addsUpFromSmallPackets());
        ConverterProcess converter = new ConverterProcess(input, output, 1,
                new ConverterProcess.Rules(true, from == EnergyType.FLUX, to.addsUpFromSmallPackets()));
        long taken = 0;
        long given = 0;
        // Fewer than a hundred overloads, because the original forgives those without a sound.
        for (int tick = 0; tick < 5_000; tick++) {
            Recorder recorder = new Recorder();
            for (int i = random.nextInt(3); i > 0; i--) {
                boolean isFlux = from == EnergyType.FLUX;
                long size = isFlux ? 1 : random.nextLong(1, input * 5 / 4);
                long amount = isFlux ? random.nextLong(1, input * 3) : 1;
                long expected = original.doEnergyInjection(size, amount);
                long used = isFlux ? FluxExchange.accepted(converter.energy(), converter.input().maximum(), size, amount) : converter.insert(size, amount, false, recorder);
                if (isFlux) converter.load(converter.energy() + used * size, false);
                assertEquals(expected, used);
                taken += used * size;
            }
            original.tick();
            converter.tick(recorder);
            assertEquals(original.mEnergy, converter.energy());
            assertEquals(original.emittedSize, recorder.size);
            assertEquals(original.emittedPackets, recorder.packets);
            assertEquals(original.mActive, converter.isActive());
            given += recorder.size * recorder.packets;
        }
        double worth = (double) given * worthOf(to) / (taken * worthOf(from));
        assertTrue(worth > 0.2 && worth <= 0.6875, worth + " of the energy came out");
    }

    private static double worthOf(EnergyType type) {
        return type == EnergyType.FLUX ? 0.25 : 1;
    }

    @Test
    void onlyPushesAreWorthFlux() {
        assertEquals(64, FluxExchange.fluxPerPacket(EnergyType.PISTON, 16));
        assertEquals(0, FluxExchange.fluxPerPacket(EnergyType.PISTON, -16));
        assertEquals(1, FluxExchange.fluxPerPacket(EnergyType.FLUX, 1));
        for (EnergyType type : EnergyType.values()) {
            if (type != EnergyType.PISTON && type != EnergyType.FLUX) assertEquals(0, FluxExchange.fluxPerPacket(type, 16), type.toString());
        }
    }

    @Test
    void partsOfAPacketAreLost() {
        assertEquals(1, FluxExchange.packetsUsed(1, 64, 1));
        assertEquals(2, FluxExchange.packetsUsed(65, 64, 5));
        assertEquals(0, FluxExchange.packetsUsed(0, 64, 5));
        // Somebody else's mistakes must not make energy.
        assertEquals(0, FluxExchange.packetsUsed(-5, 64, 5));
        assertEquals(5, FluxExchange.packetsUsed(Integer.MAX_VALUE, 64, 5));
    }

    @Test
    void bigNumbersFitIntoSmallOnes() {
        assertEquals(Integer.MAX_VALUE, FluxExchange.offer(1, Long.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, FluxExchange.offer(Long.MAX_VALUE, 1));
        assertEquals(640, FluxExchange.offer(64, 10));
        assertEquals(256, FluxExchange.accepted(0, 256, 1, Long.MAX_VALUE));
        assertEquals(1, FluxExchange.accepted(255, 256, Long.MAX_VALUE, 5));
        assertEquals(0, FluxExchange.accepted(256, 256, 1, 5));
    }
}
