package gregtech.machine.burningbox;

import gregtech.machine.fuel.OriginalFuels;
import gregtech.machine.multiblock.process.FluidFuel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FluidBurnerProcessTest {
    private static final Map<String, FluidFuel<String>> FUELS = OriginalFuels.read("burn");

    /** The tick of the original's {@code MultiTileEntityGeneratorLiquid}, copied line by line. */
    private static final class Original {
        final long mRate;
        final long mEfficiency;
        long mEnergy;
        boolean mBurning;
        int mCooldown;
        String fluid;
        long amount;
        List<String> events = new ArrayList<>();

        Original(long rate, long efficiency) {
            mRate = rate;
            mEfficiency = efficiency;
        }

        void setEmpty() {
            fluid = null;
            amount = 0;
        }

        boolean isRecipeInputEqual(FluidFuel<String> recipe) {
            if (fluid == null || amount < recipe.litres()) return false;
            amount -= recipe.litres();
            if (amount <= 0) setEmpty();
            return true;
        }

        void tick(boolean air, boolean flaming) {
            events.clear();
            if (mBurning || mCooldown > 0) {
                if (mEnergy >= mRate) {
                    events.add("heat");
                    mEnergy -= mRate;
                    events.add("spread");
                }
                if (mEnergy < mRate * 2) {
                    mBurning = false;
                    events.add("scorch");
                    if (air) {
                        FluidFuel<String> tRecipe = fluid == null ? null : FUELS.get(fluid);
                        if (tRecipe != null && isRecipeInputEqual(tRecipe)) {
                            mBurning = true;
                            mCooldown = 100;
                            mEnergy += tRecipe.energy() * mEfficiency / 10000;
                            while (mEnergy < mRate * 2 && isRecipeInputEqual(tRecipe)) {
                                mEnergy += tRecipe.energy() * mEfficiency / 10000;
                                if (fluid == null) break;
                            }
                        } else {
                            setEmpty();
                        }
                    } else {
                        mCooldown = 0;
                    }
                }
                if (mEnergy < mRate) mBurning = false;
            } else if (flaming) {
                mBurning = true;
            }
            if (mEnergy < 0) mEnergy = 0;
            if (mCooldown > 0) mCooldown--;
        }
    }

    @ParameterizedTest
    @CsvSource({"24,7500", "16,10000", "32,7000", "448,8500", "1024,10000"})
    void burnsLikeTheOriginal(long rate, int efficiency) {
        Random random = new Random(rate);
        List<String> fluids = new ArrayList<>(FUELS.keySet());
        Original original = new Original(rate, efficiency);
        FluidBurnerProcess<String> port = new FluidBurnerProcess<>(rate, efficiency, FUELS::get);
        List<String> events = new ArrayList<>();
        int burning = 0;
        for (int tick = 0; tick < 50_000; tick++) {
            if (random.nextInt(random.nextInt(4) == 0 ? 3 : 60) == 0) {
                String fluid = original.fluid != null ? original.fluid : fluids.get(random.nextInt(fluids.size()));
                long added = Math.min(rate * 10 - original.amount, 1 + random.nextInt((int) rate * 4));
                original.fluid = fluid;
                original.amount += added;
                assertEquals(added, port.tank().fill(fluid, added));
            }
            if (random.nextInt(150) == 0) {
                original.mBurning = true;
                original.mCooldown = 100;
                port.light();
            }
            if (random.nextInt(2_000) == 0) {
                original.mBurning = false;
                original.mCooldown = 0;
                port.extinguish();
            }
            boolean air = random.nextInt(300) != 0;
            boolean flaming = random.nextInt(200) == 0;
            original.tick(air, flaming);
            events.clear();
            port.tick(surroundings(events, air, flaming));

            String message = "tick " + tick + " with " + original.fluid;
            assertEquals(original.events, events, message);
            assertEquals(original.mEnergy, port.energy(), message);
            assertEquals(original.mBurning, port.isBurning(), message);
            assertEquals(original.mCooldown, port.glowing(), message);
            assertEquals(original.fluid, port.tank().fluid(), message);
            assertEquals(original.amount, port.tank().amount(), message);
            if (port.isBurning()) burning++;
        }
        assertTrue(burning > 5_000 && burning < 49_000, burning + " ticks with a fire");
    }

    static FireSurroundings surroundings(List<String> events, boolean air, boolean flaming) {
        return new FireSurroundings() {
            @Override
            public void emitHeat() {
                events.add("heat");
            }

            @Override
            public void spreadFire() {
                events.add("spread");
            }

            @Override
            public void scorchFront() {
                events.add("scorch");
            }

            @Override
            public boolean hasAir() {
                return air;
            }

            @Override
            public boolean catchesFire() {
                return flaming;
            }
        };
    }
}
