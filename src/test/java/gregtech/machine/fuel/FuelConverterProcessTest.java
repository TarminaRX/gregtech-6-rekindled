package gregtech.machine.fuel;

import gregtech.machine.multiblock.process.FluidAmount;
import gregtech.machine.multiblock.process.FluidFuel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FuelConverterProcessTest {
    /** Fluids that nothing knows can be left over from an older version. */
    private static final String UNKNOWN = "unknown";

    /**
     * The ticks of the original's {@code MultiTileEntityGeneratorHotFluid} and {@code MultiTileEntityMotorLiquid}, copied
     * line by line, with {@code TE_Behavior_Active_Trinary}.
     */
    private static final class Original {
        final boolean isMotor;
        final long mRate;
        final long mEfficiency;
        final Map<String, FluidFuel<String>> fuels;
        long mEnergy;
        boolean mStopped;
        boolean mActive;
        long mData;
        byte mState;
        final String[] fluid = new String[2];
        final long[] amount = new long[2];
        long emitted;

        Original(boolean isMotor, long rate, long efficiency, Map<String, FluidFuel<String>> fuels) {
            this.isMotor = isMotor;
            this.fuels = fuels;
            mRate = rate;
            mEfficiency = efficiency;
        }

        void drain(int tank, long drained) {
            amount[tank] -= drained;
            if (amount[tank] <= 0) {
                amount[tank] = 0;
                fluid[tank] = null;
            }
        }

        boolean canFillAll(FluidFuel<String> recipe) {
            if (recipe.exhaust().isEmpty()) return true;
            FluidAmount<String> out = recipe.exhaust().getFirst();
            long capacity = isMotor ? mRate * 10 : Long.MAX_VALUE;
            return fluid[1] == null ? out.amount() <= capacity : fluid[1].equals(out.fluid()) && amount[1] + out.amount() <= capacity;
        }

        boolean isRecipeInputEqual(FluidFuel<String> recipe) {
            if (fluid[0] == null || amount[0] < recipe.litres()) return false;
            drain(0, recipe.litres());
            return true;
        }

        void burn(FluidFuel<String> recipe) {
            mEnergy += recipe.energy() * mEfficiency / 10000;
            if (recipe.exhaust().isEmpty()) return;
            fluid[1] = recipe.exhaust().getFirst().fluid();
            amount[1] += recipe.exhaust().getFirst().amount();
        }

        void tick(long takes, boolean blowsAway) {
            emitted = 0;
            if (isMotor) {
                if (mEnergy >= mRate) {
                    emitted = mRate;
                    mEnergy -= mRate;
                }
            } else if (mEnergy > 0) {
                emitted = Math.min(mRate, mEnergy);
                mEnergy -= Math.min(mRate, mEnergy);
            }
            if (mEnergy < mRate * 2 && !mStopped) {
                mActive = false;
                if (isMotor || amount[1] < mRate * 20) {
                    FluidFuel<String> tRecipe = fluid[0] == null ? null : fuels.get(fluid[0]);
                    if (tRecipe != null) {
                        if (canFillAll(tRecipe)) {
                            if (isRecipeInputEqual(tRecipe)) {
                                mActive = true;
                                burn(tRecipe);
                                while (mEnergy < mRate * 2 && canFillAll(tRecipe) && isRecipeInputEqual(tRecipe)) {
                                    burn(tRecipe);
                                    if (fluid[0] == null) break;
                                }
                            } else if (mData == 0) {
                                drain(0, amount[0]);
                            }
                        }
                    } else {
                        drain(0, amount[0]);
                    }
                }
            }
            if (mEnergy < 0) mEnergy = 0;
            if (fluid[1] != null) {
                drain(1, Math.min(takes, amount[1]));
                if (isMotor && fluid[1] != null && blowsAway) drain(1, amount[1]);
            }
            mData <<= 1;
            if (mActive) mData |= 1;
            if (mData == 0 || mStopped) mState = 0;
            else if (mData == ~0L) mState = 1;
            else mState = 2;
        }
    }

    @ParameterizedTest
    @CsvSource({"16,10000", "128,9000", "1024,10000"})
    void heatExchangersWorkLikeTheOriginal(long rate, int efficiency) {
        Map<String, FluidFuel<String>> fuels = OriginalFuels.read("hot");
        compare(new Original(false, rate, efficiency, fuels), new HeatExchangerProcess<>(rate, efficiency, fuels::get), fuels);
    }

    @ParameterizedTest
    @CsvSource({"16,10000", "24,10000", "512,10000"})
    void dieselEnginesWorkLikeTheOriginal(long rate, int efficiency) {
        Map<String, FluidFuel<String>> fuels = OriginalFuels.read("engine");
        compare(new Original(true, rate, efficiency, fuels), new DieselEngineProcess<>(rate, efficiency, fuels::get), fuels);
    }

    private static void compare(Original original, FuelConverterProcess<String> port, Map<String, FluidFuel<String>> fuels) {
        Random random = new Random(original.mRate);
        List<String> fluids = new ArrayList<>(fuels.keySet());
        fluids.add(UNKNOWN);
        int working = 0;
        int idle = 0;
        for (int tick = 0; tick < 100_000; tick++) {
            // Now a flood and then a drought, so that it runs dry as well.
            if (random.nextInt(tick / 500 % 2 == 0 ? 3 : 400) == 0) {
                String fluid = original.fluid[0] != null ? original.fluid[0] : fluids.get(random.nextInt(fluids.size()));
                long added = Math.min(original.mRate * 10 - original.amount[0], 1 + random.nextInt((int) original.mRate));
                original.fluid[0] = fluid;
                original.amount[0] += added;
                assertEquals(added, port.input().fill(fluid, added));
            }
            if (original.isMotor && random.nextInt(300) == 0) {
                original.mStopped = !original.mStopped;
                ((DieselEngineProcess<String>) port).setStopped(original.mStopped);
            }
            long takes = tick / 2_000 % 3 == 0 ? 0 : random.nextInt((int) original.mRate);
            boolean open = tick / 1_000 % 3 != 0;
            original.tick(takes, open);
            long[] emitted = new long[1];
            port.tick(new FuelConverterProcess.Surroundings<>() {
                @Override
                public void emit(long amount) {
                    emitted[0] += amount;
                }

                @Override
                public long pushOut(String fluid, long amount) {
                    return Math.min(takes, amount);
                }

                @Override
                public boolean blowsAway(String fluid) {
                    return open;
                }
            });
            String message = "tick " + tick;
            assertEquals(original.emitted, emitted[0], message);
            assertEquals(original.mEnergy, port.energy(), message);
            assertEquals(original.fluid[0], port.input().fluid(), message);
            assertEquals(original.amount[0], port.input().amount(), message);
            assertEquals(original.fluid[1], port.output().fluid(), message);
            assertEquals(original.amount[1], port.output().amount(), message);
            assertEquals(original.mActive, port.isActive(), message);
            assertEquals(original.mState > 0, port.looksActive(), message);
            if (port.isActive()) working++;
            if (!port.looksActive()) idle++;
        }
        assertTrue(working > 5_000 && idle > 100, working + " ticks of work and " + idle + " without");
    }

    /** Nothing comes from nowhere: all the energy of the fuel comes out, and not more. */
    @Test
    void givesExactlyTheEnergyOfItsFuel() {
        Map<String, FluidFuel<String>> fuels = OriginalFuels.read("hot");
        HeatExchangerProcess<String> exchanger = new HeatExchangerProcess<>(16, 10_000, fuels::get);
        exchanger.input().fill("lava", 100);
        FluidFuel<String> lava = fuels.get("lava");
        long doses = 100 / lava.litres();
        long[] given = new long[1];
        for (int tick = 0; tick < 100_000; tick++) {
            exchanger.tick(new FuelConverterProcess.Surroundings<>() {
                @Override
                public void emit(long amount) {
                    given[0] += amount;
                }

                @Override
                public long pushOut(String fluid, long amount) {
                    return 0;
                }

                @Override
                public boolean blowsAway(String fluid) {
                    return false;
                }
            });
        }
        assertEquals(doses * lava.energy(), given[0]);
        if (!lava.exhaust().isEmpty()) assertEquals(doses * lava.exhaust().getFirst().amount(), exchanger.output().amount());
        assertFalse(exchanger.looksActive());
    }
}
