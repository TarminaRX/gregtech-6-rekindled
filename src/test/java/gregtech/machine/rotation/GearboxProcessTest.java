package gregtech.machine.rotation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GearboxProcessTest {
    private static final int DOWN = 0;
    private static final int UP = 1;
    private static final int NORTH = 2;
    private static final int SOUTH = 3;
    private static final int WEST = 4;
    private static final int EAST = 5;

    /** The arithmetic of the original's {@code MultiTileEntityGearBox}, line by line. */
    private static final class Original {
        static final int[] B = {1, 2, 4, 8, 16, 32, 64};
        static final int[] OPOS = {1, 0, 3, 2, 5, 4};
        static final int[][] BUT_AXIS = {{2, 3, 4, 5}, {2, 3, 4, 5}, {0, 1, 4, 5}, {0, 1, 4, 5}, {0, 1, 2, 3}, {0, 1, 2, 3}};

        final World world;
        final long mMaxThroughPut;
        boolean mJammed, mUsedGear, mGearsWork;
        long mCurrentSpeed, mCurrentPower, mTransferredLast, mTimer;
        int mAxleGear;
        byte mInputtedSides, mOrder, mRotationData, mIgnorePower;
        int shattered;

        Original(World world, long max) {
            this.world = world;
            mMaxThroughPut = max;
            mGearsWork = checkGears();
        }

        static boolean connected(int side, int mask) {
            return (mask & B[side]) != 0;
        }

        /** AXIS_XYZ: 1 is west and east, 2 is down and up, 3 is north and south. */
        static boolean axis(int axis, int side) {
            return axis == 1 && side >= 4 || axis == 2 && side <= 1 || axis == 3 && (side == 2 || side == 3);
        }

        void onTick2() {
            mTimer++;
            if (mJammed || !mGearsWork) mCurrentPower = 0;
            mTransferredLast = Math.abs(mCurrentPower * mCurrentSpeed);
            if (mUsedGear && mCurrentPower > 0) {
                boolean temp = true;
                while (temp) {
                    temp = false;
                    long tUsable = Math.max(1, mCurrentPower / 3);
                    for (byte i = 0; i < 6; i++) {
                        byte tSide = (byte) ((mOrder + i) % 6);
                        if (!connected(tSide, mInputtedSides)) {
                            if (connected(tSide, mAxleGear & 63)) {
                                long tUsed = world.insert(tSide, (mRotationData & B[tSide]) != 0 ? +mCurrentSpeed : -mCurrentSpeed, tUsable);
                                if (tUsed > 0) {
                                    mCurrentPower -= tUsed;
                                    if (mCurrentPower <= 0) {temp = false; break;}
                                    temp = true;
                                }
                            } else if (axis((mAxleGear >>> 6) & 3, tSide) && connected(OPOS[tSide], mAxleGear & 63)) {
                                long tUsed = world.insert(tSide, (mRotationData & B[OPOS[tSide]]) == 0 ? +mCurrentSpeed : -mCurrentSpeed, tUsable);
                                if (tUsed > 0) {
                                    mCurrentPower -= tUsed;
                                    if (mCurrentPower <= 0) {temp = false; break;}
                                    temp = true;
                                }
                            }
                        }
                    }
                    if (++mOrder >= 6) mOrder = 0;
                }
            }
            mTransferredLast -= Math.abs(mCurrentPower * mCurrentSpeed);
            if (!mUsedGear) mRotationData &= (byte) ~B[6];
            mInputtedSides = 0;
            mUsedGear = false;
        }

        byte getRotations(int aSide, boolean aNegative) {
            if (!mGearsWork) return 0;
            byte rRotationData = (byte) (aNegative ? B[aSide] : 0);
            if (axis((mAxleGear >>> 6) & 3, aSide)) {
                if (!aNegative) rRotationData |= (byte) B[OPOS[aSide]];
                if (connected(aSide, mAxleGear & 63)) {
                    if (!aNegative) for (int tSide : BUT_AXIS[aSide]) if (connected(tSide, mAxleGear & 63)) rRotationData |= (byte) B[tSide];
                    return (byte) ((rRotationData & mAxleGear & 63) | B[6]);
                }
                if (connected(OPOS[aSide], mAxleGear & 63)) {
                    if (aNegative) for (int tSide : BUT_AXIS[aSide]) if (connected(tSide, mAxleGear & 63)) rRotationData |= (byte) B[tSide];
                    return (byte) ((rRotationData & mAxleGear & 63) | B[6]);
                }
                throw new AssertionError();
            }
            if (connected(aSide, mAxleGear & 63)) {
                if (aNegative) rRotationData |= (byte) B[OPOS[aSide]];
                if (!aNegative) for (int tSide : BUT_AXIS[aSide]) if (connected(tSide, mAxleGear & 63)) rRotationData |= (byte) B[tSide];
                return (byte) ((rRotationData & mAxleGear & 63) | B[6]);
            }
            throw new AssertionError();
        }

        boolean checkGears() {
            mIgnorePower = 0;
            mCurrentSpeed = mCurrentPower = 0;
            switch (Integer.bitCount(mAxleGear & 63)) {
                case 0: return true;
                case 1: return true;
                case 2:
                    if ((mAxleGear & 48) != 48 && (mAxleGear & 3) != 3 && (mAxleGear & 12) != 12) return true;
                    switch ((mAxleGear >>> 6) & 3) {
                        case 1: return (mAxleGear & 48) != 0;
                        case 2: return (mAxleGear & 3) != 0;
                        case 3: return (mAxleGear & 12) != 0;
                    }
                    return false;
                case 3: case 4:
                    switch ((mAxleGear >>> 6) & 3) {
                        case 1: if ((mAxleGear & 48) == 48) return false; break;
                        case 2: if ((mAxleGear & 3) == 3) return false; break;
                        case 3: if ((mAxleGear & 12) == 12) return false; break;
                    }
                    byte tAxisUsed = 0;
                    if ((mAxleGear & 48) != 0) tAxisUsed++;
                    if ((mAxleGear & 3) != 0) tAxisUsed++;
                    if ((mAxleGear & 12) != 0) tAxisUsed++;
                    return tAxisUsed < 3;
            }
            return false;
        }

        long doInject(int aSide, long aSpeed, long aPower, boolean aDoInject) {
            if (aSpeed == 0 || mJammed) return 0;
            if (!axis((mAxleGear >>> 6) & 3, aSide) && !connected(aSide, mAxleGear & 63)) return 0;
            if (!aDoInject) return mIgnorePower == 0 ? aPower : 0;
            mInputtedSides |= (byte) B[aSide];
            long tSpeed = Math.abs(aSpeed);
            if (tSpeed > mMaxThroughPut) {
                if (mTimer < 10) return aPower;
                shattered = Integer.bitCount(mAxleGear & 63);
                mAxleGear = 0;
                mGearsWork = checkGears();
                return aPower;
            }
            if (axis((mAxleGear >>> 6) & 3, aSide) && !connected(aSide, mAxleGear & 63) && !connected(OPOS[aSide], mAxleGear & 63)) {
                return world.insert(OPOS[aSide], aSpeed, aPower);
            }
            if (!mGearsWork) return aPower;
            if (mUsedGear) {
                byte tRotationData = getRotations(aSide, aSpeed < 0);
                if (tRotationData != mRotationData) {
                    mRotationData = 0;
                    mJammed = true;
                    return aPower;
                }
                if (mIgnorePower != 0) return 0;
                mCurrentSpeed = Math.min(tSpeed, mCurrentSpeed);
                mCurrentPower += aPower;
                return aPower;
            }
            if ((mRotationData = getRotations(aSide, aSpeed < 0)) != 0) {
                mUsedGear = true;
                if (mCurrentPower > 0) mIgnorePower++; else mIgnorePower = 0;
                if (mIgnorePower != 0) return 0;
                mCurrentSpeed = tSpeed;
                mCurrentPower = aPower;
                return aPower;
            }
            return 0;
        }
    }

    /** What is around a gearbox: every side takes a certain number of packets per tick. */
    private static final class World implements GearboxProcess.Surroundings {
        final long[] room = new long[6];
        final List<String> turned = new ArrayList<>();
        int shattered = -1;
        boolean jammed;

        long insert(int side, long speed, long packets) {
            long used = Math.min(room[side], packets);
            room[side] -= used;
            turned.add(side + ":" + speed + "x" + used);
            return used;
        }

        @Override
        public long turn(int side, long speed, long packets) {
            return insert(side, speed, packets);
        }

        @Override
        public void jam() {
            jammed = true;
        }

        @Override
        public void shatter(int gears) {
            shattered = gears;
        }
    }

    /** 0 is no axle, then as in the original. */
    private static int ourAxle(int original) {
        return switch (original) {
            case 1 -> 2;
            case 2 -> 0;
            case 3 -> 1;
            default -> GearboxProcess.NO_AXLE;
        };
    }

    /** Every one of the 256 ways to put gears and an axle into it, with random inputs from all sides. */
    @Test
    void everyTickMatchesTheOriginal() {
        Random random = new Random(6);
        int jams = 0;
        int passed = 0;
        for (int setup = 0; setup < 256; setup++) {
            for (int run = 0; run < 12; run++) {
                World originalWorld = new World();
                Original original = new Original(originalWorld, 64);
                original.mAxleGear = setup;
                original.mGearsWork = original.checkGears();
                GearboxProcess gearbox = new GearboxProcess(64);
                gearbox.load(setup & 63, ourAxle(setup >> 6), false);
                World world = new World();
                int inputs = run % 3 + 1;
                int firstInput = random.nextInt(6);
                boolean isBlocked = run % 4 == 3;
                for (int tick = 0; tick < 400; tick++) {
                    for (int side = 0; side < 6; side++) world.room[side] = originalWorld.room[side] = isBlocked && tick < 300 ? 0 : random.nextInt(5);
                    for (int i = 0; i < inputs; i++) {
                        int side = (firstInput + i * 2 + (random.nextInt(50) == 0 ? 1 : 0)) % 6;
                        long speed = (random.nextInt(500) == 0 ? 65 : random.nextInt(0, 65)) * (random.nextInt(50) == 0 ? -1 : 1);
                        long power = random.nextInt(1, 9);
                        assertEquals(original.doInject(side, speed, power, false), gearbox.insert(side, speed, power, true, world));
                        assertEquals(original.doInject(side, speed, power, true), gearbox.insert(side, speed, power, false, world));
                    }
                    original.onTick2();
                    gearbox.tick(world);
                    assertEquals(originalWorld.turned, world.turned);
                    assertEquals(original.mRotationData & 0xFF, gearbox.turning());
                    assertEquals(original.mTransferredLast, gearbox.energyLastTick());
                    assertEquals(original.mJammed, gearbox.isJammed());
                    assertEquals(original.mGearsWork, gearbox.fits());
                    assertEquals(original.mAxleGear & 63, gearbox.gears());
                    assertEquals(original.shattered, Math.max(0, world.shattered));
                    passed += world.turned.size();
                    originalWorld.turned.clear();
                    world.turned.clear();
                    if (gearbox.isJammed()) {
                        assertTrue(world.jammed);
                        jams++;
                        original.mJammed = false;
                        original.mGearsWork = original.checkGears();
                        gearbox.toggle();
                    }
                }
            }
        }
        assertTrue(jams > 1_000 && passed > 100_000, "The test should cover that as well: " + jams + " jams, " + passed + " outputs");
    }

    @Test
    void aCornerTurnsTheOtherWay() {
        World world = run(gears(WEST, UP), WEST, 16, 3);
        assertEquals(List.of("1:16x1", "1:16x1", "1:16x1"), world.turned);
        world = run(gears(WEST, UP), WEST, -16, 3);
        assertEquals(List.of("1:-16x1", "1:-16x1", "1:-16x1"), world.turned);
    }

    @Test
    void anAxleWithoutGearsOnlyPassesThrough() {
        GearboxProcess gearbox = new GearboxProcess(64);
        gearbox.changeAxle(WEST);
        World world = new World();
        world.room[EAST] = 2;
        assertEquals(2, gearbox.insert(WEST, -16, 5, false, world));
        assertEquals(List.of("5:-16x2"), world.turned);
        assertEquals(0, gearbox.insert(UP, 16, 5, false, world));
        gearbox.changeAxle(EAST);
        assertEquals(GearboxProcess.NO_AXLE, gearbox.axle());
    }

    @Test
    void onlySomeGearsFitTogether() {
        assertTrue(gears(WEST, UP).fits());
        assertFalse(gears(WEST, EAST).fits(), "They do not touch each other");
        assertTrue(gears(WEST, UP, EAST).fits());
        assertFalse(gears(WEST, UP, NORTH).fits(), "Three that all touch each other are stuck");
        assertTrue(gears(WEST, UP, EAST, DOWN).fits());
        assertFalse(gears(WEST, UP, EAST, DOWN, SOUTH).fits());
        GearboxProcess onOneAxle = gears(WEST, EAST);
        onOneAxle.changeAxle(WEST);
        assertTrue(onOneAxle.fits());
        onOneAxle.changeGear(UP);
        assertFalse(onOneAxle.fits(), "The axle and the third gear want to turn it in different ways");
    }

    @Test
    void inputsThatDoNotFitJamIt() {
        GearboxProcess gearbox = gears(WEST, UP, EAST);
        World world = new World();
        gearbox.insert(WEST, 16, 1, false, world);
        gearbox.insert(EAST, 16, 1, false, world);
        assertEquals(gearbox.isJammed(), world.jammed);
        boolean sameWay = !gearbox.isJammed();
        gearbox = gears(WEST, UP, EAST);
        gearbox.insert(WEST, 16, 1, false, world);
        gearbox.insert(EAST, -16, 1, false, world);
        assertEquals(sameWay, gearbox.isJammed(), "One of the two directions fits");
        assertEquals(0, gears(NORTH).insert(WEST, 16, 1, false, world), "There is no gear on that side");
    }

    private static GearboxProcess gears(int... sides) {
        GearboxProcess gearbox = new GearboxProcess(64);
        for (int side : sides) gearbox.changeGear(side);
        return gearbox;
    }

    /** Puts power in once and lets everything take as much as it likes. */
    private static World run(GearboxProcess gearbox, int side, long speed, long packets) {
        World world = new World();
        Arrays.fill(world.room, Long.MAX_VALUE);
        assertEquals(packets, gearbox.insert(side, speed, packets, false, world));
        gearbox.tick(world);
        return world;
    }
}
