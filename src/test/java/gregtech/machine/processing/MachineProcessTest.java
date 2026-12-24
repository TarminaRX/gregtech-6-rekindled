package gregtech.machine.processing;

import gregtech.energy.EnergyType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** All expected numbers were worked out by hand from MultiTileEntityBasicMachine of the original. */
class MachineProcessTest {
    /** Every furnace recipe of the original: 16 energy per tick for 16 ticks. */
    private static final long SMELTING_POWER = 16;
    private static final long SMELTING_DURATION = 16;

    @Test
    void packetLimitsAreHalfAndTwiceTheInput() {
        assertEquals(new PacketLimits(16, 32, 64), PacketLimits.around(32));
    }

    @Test
    void firstTierDoesNotOverclock() {
        assertJob(machine(EnergyType.HEAT, 32), 16, 256);
    }

    @Test
    void higherTiersOverclockForTwiceTheEnergyPerStep() {
        // 128: from 64 to 256. One step: 16 * 4 = 64 per tick, 256 * 2 = 512 in total.
        assertJob(machine(EnergyType.HEAT, 128), 64, 512);
        // 512: from 256 to 1024. Two steps.
        assertJob(machine(EnergyType.HEAT, 512), 256, 1024);
        // 2048: from 1024 to 4096. Three steps.
        assertJob(machine(EnergyType.HEAT, 2048), 1024, 2048);
    }

    @Test
    void cheapOverclockingKeepsTheRecipeCost() {
        MachineProcess process = new MachineProcess(new ProcessSettings(
                EnergyType.HEAT, PacketLimits.around(2048), 10_000, true, false, 1, false));
        assertJob(process, 16, 256);
    }

    @Test
    void lowEfficiencyMakesRecipesMoreExpensive() {
        // 256 / 0.3 = 853.33, rounded up.
        MachineProcess process = new MachineProcess(new ProcessSettings(
                EnergyType.HEAT, PacketLimits.around(32), 3_000, false, false, 1, false));
        assertJob(process, 16, 854);
    }

    @Test
    void parallelRunsMultiplyThePower() {
        MachineProcess process = new MachineProcess(new ProcessSettings(
                EnergyType.HEAT, PacketLimits.around(128), 10_000, false, false, 16, false));
        assertEquals(16, process.runsWithinBatchLimit(SMELTING_POWER, SMELTING_DURATION));
        // The recommended 128 per tick can supply 8 runs of 16.
        assertEquals(8, process.runsWithinPower(16, SMELTING_POWER));
        assertEquals(1, process.runsWithinPower(16, 1_000));
        process.start(SMELTING_POWER, SMELTING_DURATION, 8);
        assertEquals(128, process.state().energyPerTick());
        assertEquals(8 * 256, process.state().requiredEnergy());
    }

    @Test
    void longParallelRunsMultiplyTheDurationInstead() {
        MachineProcess process = new MachineProcess(new ProcessSettings(
                EnergyType.HEAT, PacketLimits.around(32), 10_000, false, false, 64, true));
        assertEquals(64, process.runsWithinBatchLimit(SMELTING_POWER, SMELTING_DURATION));
        // At most 600 ticks at 64 per tick = 38400, which is enough for three runs of 12800.
        assertEquals(3, process.runsWithinBatchLimit(16, 800));
        assertEquals(1, process.runsWithinBatchLimit(16, 100_000));
        assertEquals(64, process.runsWithinPower(64, SMELTING_POWER));
        process.start(SMELTING_POWER, SMELTING_DURATION, 3);
        assertEquals(16, process.state().energyPerTick());
        assertEquals(768, process.state().requiredEnergy());
    }

    @Test
    void acceptsPacketsUpToItsMaximum() {
        MachineProcess process = machine(EnergyType.ELECTRICITY, 32);
        assertFalse(process.isPacketTooBig(64));
        assertTrue(process.isPacketTooBig(65));
        assertTrue(process.isPacketTooBig(-65));
        // 64 of room for packets of 24: the third one still fits partly and is used up as a whole.
        assertEquals(3, process.insert(24, 10, true));
        assertEquals(0, process.state().storedEnergy());
        assertEquals(3, process.insert(24, 10, false));
        assertEquals(72, process.state().storedEnergy());
    }

    @Test
    void wastesPacketsBelowTheMinimumExceptForHeat() {
        MachineProcess electric = machine(EnergyType.ELECTRICITY, 32);
        assertEquals(5, electric.insert(15, 5, false));
        assertEquals(0, electric.state().storedEnergy());

        MachineProcess heated = machine(EnergyType.HEAT, 32);
        assertEquals(16, heated.insert(1, 16, false));
        assertEquals(16, heated.state().storedEnergy());
        assertEquals(48, heated.insert(1, 100, false));
    }

    @Test
    void worksOnlyWithTheMinimumPower() {
        MachineProcess process = machine(EnergyType.HEAT, 32);
        process.insert(1, 15, false);
        assertFalse(process.hasEnoughEnergy());
        process.insert(1, 1, false);
        assertTrue(process.hasEnoughEnergy());
    }

    @Test
    void keepsNoEnergyForTheNextTick() {
        MachineProcess process = machine(EnergyType.HEAT, 32);
        process.insert(1, 40, false);
        process.drainBuffer();
        assertEquals(0, process.state().storedEnergy());
    }

    @Test
    void surplusProgressCountsForTheNextJob() {
        MachineProcess process = machine(EnergyType.HEAT, 32);
        process.start(SMELTING_POWER, SMELTING_DURATION, 1);
        for (int tick = 0; tick < 6; tick++) feed(process, 48);
        // 6 * 48 = 288, which is 32 more than needed.
        assertTrue(process.isJobDone());
        process.finish();
        assertFalse(process.hasJob());
        assertEquals(32, process.state().progress());
    }

    @Test
    void waitingForRoomLosesTheSurplusAndNeedsNoPower() {
        MachineProcess process = machine(EnergyType.HEAT, 128);
        process.start(SMELTING_POWER, SMELTING_DURATION, 1);
        for (int tick = 0; tick < 3; tick++) feed(process, 200);
        process.waitForRoom();
        assertEquals(512, process.state().progress());
        assertEquals(0, process.state().energyPerTick());
        assertTrue(process.isJobDone());
    }

    @Test
    void interruptionLosesProgressUnlessTheMachineKeepsIt() {
        MachineProcess usual = machine(EnergyType.HEAT, 32);
        usual.start(SMELTING_POWER, SMELTING_DURATION, 1);
        feed(usual, 32);
        usual.interrupt();
        assertEquals(0, usual.state().progress());
        assertTrue(usual.hasJob());

        MachineProcess patient = new MachineProcess(new ProcessSettings(
                EnergyType.HEAT, PacketLimits.around(32), 10_000, false, true, 1, false));
        patient.start(SMELTING_POWER, SMELTING_DURATION, 1);
        feed(patient, 32);
        patient.interrupt();
        assertEquals(32, patient.state().progress());
    }

    @Test
    void pistonsFinishOnlyWhenAPullFollowsAPush() {
        MachineProcess process = machine(EnergyType.PISTON, 32);
        process.start(32, 1, 1);
        stroke(process, 32);
        assertFalse(process.isJobDone());
        process.endStroke();
        stroke(process, -32);
        assertTrue(process.isJobDone());
        process.endStroke();
        stroke(process, -32);
        assertFalse(process.isJobDone());
    }

    @Test
    void progressIsRoundedUpForTheScreen() {
        MachineProcess process = machine(EnergyType.HEAT, 32);
        process.start(SMELTING_POWER, SMELTING_DURATION, 1);
        assertEquals(0, process.scaledProgress(100));
        feed(process, 16);
        assertEquals(7, process.scaledProgress(100)); // 6.25
    }

    private static MachineProcess machine(EnergyType type, long input) {
        return new MachineProcess(new ProcessSettings(type, PacketLimits.around(input), 10_000, false, false, 1, false));
    }

    private static void assertJob(MachineProcess process, long energyPerTick, long requiredEnergy) {
        process.start(SMELTING_POWER, SMELTING_DURATION, 1);
        assertEquals(energyPerTick, process.state().energyPerTick());
        assertEquals(requiredEnergy, process.state().requiredEnergy());
    }

    private static void feed(MachineProcess process, long heat) {
        process.insert(1, heat, false);
        process.advance();
        process.drainBuffer();
    }

    private static void stroke(MachineProcess process, long size) {
        process.insert(size, 1, false);
        process.advance();
        process.drainBuffer();
    }
}
