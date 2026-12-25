package gregtech.machine.burningbox;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FluidizedBedProcessTest {
    /** The tick of the original's {@code MultiTileEntityGeneratorFluidBed}, copied line by line. */
    private static final class Original {
        final long mRate;
        final long mEfficiency;
        long mEnergy;
        boolean mBurning;
        /** Energy of the pieces in the slot. */
        final List<Long> slot = new ArrayList<>();
        boolean mOutput1;
        List<String> events = new ArrayList<>();

        Original(long rate, long efficiency) {
            mRate = rate;
            mEfficiency = efficiency;
        }

        void tick(boolean air, boolean flaming, boolean roomForAshes) {
            events.clear();
            if (mBurning) {
                if (mEnergy >= mRate) {
                    events.add("heat");
                    mEnergy -= mRate;
                    events.add("spread");
                }
                if (mEnergy < mRate * 2) {
                    events.add("scorch");
                    if (roomForAshes) mOutput1 = false;
                    if (!mOutput1 && air) {
                        if (!slot.isEmpty()) {
                            mOutput1 = true;
                            mEnergy += slot.removeFirst() * mEfficiency / 10000;
                        }
                    }
                }
                if (mEnergy < mRate) mBurning = false;
            } else if (flaming) {
                mBurning = true;
            }
            if (mEnergy < 0) mEnergy = 0;
        }
    }

    @ParameterizedTest
    @CsvSource({"64,5000", "80,4500", "448,8500", "4096,10000"})
    void burnsLikeTheOriginal(long rate, int efficiency) {
        Random random = new Random(rate);
        long[] pieces = {1_080_000, 120_000, 30_000, 13_333, 1_666};
        Original original = new Original(rate, efficiency);
        FluidizedBedProcess port = new FluidizedBedProcess(rate, efficiency);
        List<Long> slot = new ArrayList<>();
        boolean[] ashes = new boolean[1];
        int burning = 0;
        for (int tick = 0; tick < 100_000; tick++) {
            if (slot.size() < 64 && random.nextInt(50) == 0) {
                long piece = pieces[random.nextInt(pieces.length)];
                original.slot.add(piece);
                slot.add(piece);
            }
            if (random.nextInt(200) == 0) {
                original.mBurning = true;
                port.setBurning(true);
            }
            boolean air = random.nextInt(50) != 0;
            boolean flaming = random.nextInt(200) == 0;
            boolean room = random.nextInt(10) != 0;
            original.tick(air, flaming, room);
            List<String> events = new ArrayList<>();
            FireSurroundings fire = FluidBurnerProcessTest.surroundings(events, air, flaming);
            port.tick(new FluidizedBedProcess.Surroundings() {
                @Override
                public boolean clearAshes() {
                    if (room) ashes[0] = false;
                    return !ashes[0];
                }

                @Override
                public long takeFuel() {
                    if (slot.isEmpty()) return 0;
                    ashes[0] = true;
                    return slot.removeFirst();
                }

                @Override
                public void emitHeat() {
                    fire.emitHeat();
                }

                @Override
                public void spreadFire() {
                    fire.spreadFire();
                }

                @Override
                public void scorchFront() {
                    fire.scorchFront();
                }

                @Override
                public boolean hasAir() {
                    return fire.hasAir();
                }

                @Override
                public boolean catchesFire() {
                    return fire.catchesFire();
                }
            });
            String message = "tick " + tick;
            assertEquals(original.events, events, message);
            assertEquals(original.mEnergy, port.energy(), message);
            assertEquals(original.mBurning, port.isBurning(), message);
            assertEquals(original.mOutput1, ashes[0], message);
            assertEquals(original.slot, slot, message);
            if (port.isBurning()) burning++;
        }
        assertTrue(burning > 1_000, burning + " ticks with a fire");
    }
}
