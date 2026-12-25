package gregtech.machine.multiblock.process;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.energy.EnergyType;
import gregtech.machine.processing.MachineProcess;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.processing.ProcessSettings;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LargeSpecialMachinesTest {
    static List<Traces.Run> rods() {
        return Traces.of("rod");
    }

    static List<Traces.Run> generators() {
        return Traces.of("von");
    }

    static List<Traces.Run> drills() {
        return Traces.of("drill");
    }

    static List<Traces.Run> reactors() {
        return Traces.of("fusion");
    }

    /** Lightning is 1000 times as likely as in the game, and gives less, or nothing would happen. */
    @ParameterizedTest
    @MethodSource("rods")
    void lightningRodsMatchTheOriginal(Traces.Run run) {
        long seed = run.header().number();
        assertEquals(18_000 * LightningRodProcess.VOLTAGE, run.header().number());
        int height = (int) run.header().number();
        Random random = new Random(seed);
        LightningRodProcess rod = new LightningRodProcess(60 * LightningRodProcess.VOLTAGE);
        for (Traces.Columns tick : run.ticks()) {
            boolean complete = tick.flag();
            int length = (int) tick.number();
            boolean raining = tick.flag();
            boolean thundering = tick.flag();
            long takes = tick.number();
            int[] strike = new int[1];
            rod.tick(complete, height, length, new LightningRodProcess.Surroundings() {
                @Override
                public long emit(long size, long packets) {
                    assertEquals(LightningRodProcess.VOLTAGE, size);
                    return Math.min(takes, packets);
                }

                @Override
                public boolean isThundering() {
                    return thundering;
                }

                @Override
                public boolean isRaining() {
                    return raining;
                }

                @Override
                public int random(int bound) {
                    return random.nextInt(bound == 1_000_000 ? 1_000 : bound);
                }

                /** They are 200, 255 and 256 blocks away, and the last of them is too far. */
                @Override
                public int rivals() {
                    return 2;
                }

                @Override
                public boolean isOpenAbove(int blocksAboveMain) {
                    assertEquals(length + 5, blocksAboveMain);
                    return true;
                }

                @Override
                public void strike(int blocksAboveMain) {
                    strike[0] = height + blocksAboveMain;
                }
            });
            assertEquals(tick.number(), rod.energy(), tick.toString());
            assertEquals(tick.number(), strike[0], tick.toString());
        }
    }

    @ParameterizedTest
    @MethodSource("generators")
    void theVonDaGraaggGeneratorMatchesTheOriginal(Traces.Run run) {
        VonDaGraaggProcess generator = new VonDaGraaggProcess();
        for (Traces.Columns tick : run.ticks()) {
            long size = tick.number();
            long packets = tick.number();
            boolean complete = tick.flag();
            assertEquals(tick.number(), generator.insert(size, packets, false), tick.toString());
            generator.tick(complete);
            assertEquals(tick.number(), generator.energy(), tick.toString());
            assertEquals(tick.number(), generator.range(), tick.toString());
        }
    }

    @Test
    void theGeneratorCoversASquare() {
        VonDaGraaggProcess generator = new VonDaGraaggProcess();
        generator.insert(1_600, 1, false);
        generator.tick(true);
        assertTrue(generator.covers(100, -100));
        assertFalse(generator.covers(101, 0));
        generator.tick(true);
        assertFalse(generator.covers(0, 0));
    }

    @ParameterizedTest
    @MethodSource("drills")
    void bedrockDrillsMatchTheOriginal(Traces.Run run) {
        int seed = (int) run.header().number();
        int stones = (int) run.header().number();
        List<Material> ores = Arrays.stream(run.header().text().split(";")).map(MaterialCatalog.get()::material).toList();
        Random random = new Random(seed);
        BedrockDrillProcess drill = new BedrockDrillProcess(stones + 1, seed);
        long[] lubricant = new long[1];
        for (Traces.Columns tick : run.ticks()) {
            String message = tick.toString();
            long size = tick.number();
            long packets = tick.number();
            boolean room = tick.flag();
            boolean complete = tick.flag();
            lubricant[0] += tick.number();
            assertEquals(tick.number(), drill.insert(size, packets, false), message);
            tick.number();
            String[] piece = {"-"};
            drill.tick(ores, new BedrockDrillProcess.Surroundings() {
                @Override
                public boolean makeRoom() {
                    return room;
                }

                @Override
                public boolean isComplete() {
                    return complete;
                }

                @Override
                public boolean useLubricant(long amount) {
                    if (lubricant[0] < amount) return false;
                    lubricant[0] -= amount;
                    return true;
                }

                /**
                 * The original chooses a byproduct with random numbers from elsewhere. That makes no difference here,
                 * because each ore has one at most, but for hexorium, whose colour is random anyway.
                 */
                @Override
                public int random(int bound) {
                    return bound <= 3 ? 0 : random.nextInt(bound);
                }

                @Override
                public void digOre(String material, int rock) {
                    piece[0] = "O" + rock + ":" + material;
                }

                @Override
                public void digRock(int rock) {
                    piece[0] = "R" + rock;
                }

                @Override
                public void digBedrockDust() {
                    piece[0] = "B";
                }
            });
            assertEquals(tick.number(), drill.energy(), message);
            assertEquals(tick.number(), drill.rock(), message);
            assertEquals(tick.number(), lubricant[0], message);
            assertEquals(tick.text(), piece[0], message);
        }
    }

    private record FusionRecipe(long eut, long duration, long startEnergy) {}

    private static final Map<String, FusionRecipe> FUSION = Map.of(
            "deuterium", new FusionRecipe(-8_192, 730, 95_682_560), "helium", new FusionRecipe(0, 1_890, 247_726_080));

    /** The order of the steps is the one that {@link FusionReactorProcess} describes. */
    @ParameterizedTest
    @MethodSource("reactors")
    void fusionReactorsMatchTheOriginal(Traces.Run run) {
        PacketLimits limits = new PacketLimits(1, 8_192, 16_384);
        MachineProcess machine = new MachineProcess(new ProcessSettings(EnergyType.TIME, limits, 10_000, false, true, 1, false));
        FusionReactorProcess fusion = new FusionReactorProcess(limits);
        long overcharges = 0;
        for (Traces.Columns tick : run.ticks()) {
            String message = tick.toString();
            FusionRecipe recipe = FUSION.get(tick.text());
            boolean stopped = tick.flag();
            boolean complete = tick.flag();
            long size = tick.number();
            long packets = tick.number();
            long[] takes = {tick.number(), tick.number(), tick.number(), tick.number()};
            long used = 0;
            if (size > 0 && !stopped) {
                if (fusion.isTooStrong(size)) overcharges++;
                used = fusion.insertLight(size, packets, false);
            }
            assertEquals(tick.number(), used, message);
            assertEquals(tick.number(), overcharges, message);

            long[] offered = new long[4];
            if (!stopped) machine.passTime();
            boolean active = false;
            if (complete && machine.hasEnoughEnergy()) {
                if (!machine.hasJob() && recipe != null) {
                    machine.start(recipe.eut, recipe.duration, 1);
                    fusion.start(recipe, recipe.eut, recipe.startEnergy);
                }
                if (machine.hasJob() && fusion.isCharged()) {
                    active = true;
                    for (int i = 0; fusion.electricity() > 0 && i < offered.length; i++) {
                        offered[i] = fusion.electricity();
                        if (takes[i] > 0) break;
                    }
                    machine.advance();
                    if (machine.isJobDone()) {
                        machine.finish();
                        fusion.endJob();
                    }
                }
            } else {
                machine.interrupt();
            }
            machine.drainBuffer();
            fusion.setActive(active);

            assertEquals(tick.number(), fusion.missingLight(), message);
            assertEquals(tick.number(), fusion.electricity(), message);
            assertEquals(tick.number(), machine.state().progress(), message);
            assertEquals(tick.number(), machine.state().requiredEnergy(), message);
            assertEquals(tick.flag(), fusion.isActive(), message);
            assertArrayEquals(new long[] {tick.number(), tick.number(), tick.number(), tick.number()}, offered, message);
        }
    }

    /** Every fluid of the original in tanks of all materials, looking in three directions. */
    @Test
    void tanksMatchTheOriginal() throws IOException {
        Map<String, LargeTankProcess.Contents> fluids = new HashMap<>();
        for (JsonElement element : reference("fluids.json")) {
            JsonObject fluid = element.getAsJsonObject();
            List<String> tags = new ArrayList<>();
            fluid.getAsJsonArray("tags").forEach(tag -> tags.add(tag.getAsString()));
            fluids.put(fluid.get("name").getAsString(), new LargeTankProcess.Contents(
                    fluid.get("temperature").getAsLong(), tags.contains("MAGIC"), tags.contains("ACID"), tags.contains("PLASMA"),
                    tags.contains("POWER_CONDUCTING"), tags.contains("SIMPLE"),
                    !tags.contains("LIQUID") && (fluid.get("gaseous").getAsBoolean() || tags.contains("GAS")), fluid.get("density").getAsLong() < 0));
        }
        Map<Integer, String> proofs = new HashMap<>();
        for (JsonElement element : reference("machines.json")) {
            JsonObject machine = element.getAsJsonObject();
            proofs.put(machine.get("id").getAsInt(), machine.get("parameters").getAsString());
        }
        int compared = 0;
        for (Traces.Columns line : Traces.of("tanks").getFirst().ticks()) {
            int id = (int) line.number();
            LargeTankProcess.Facing facing = List.of(LargeTankProcess.Facing.DOWN, LargeTankProcess.Facing.UP, LargeTankProcess.Facing.SIDEWAYS).get((int) line.number());
            String parameters = proofs.get(id);
            LargeTankProcess tank = new LargeTankProcess(new LargeTankProcess.Limits(parameters.contains("gt.gasproof:1b"),
                    parameters.contains("gt.acidproof:1b"), parameters.contains("gt.plasmaproof:1b"), parameters.contains("gt.magicproof:1b"),
                    line.number(), id == 17_001));
            for (String entry : line.text().split(";")) {
                String name = entry.substring(0, entry.indexOf('='));
                if (!fluids.containsKey(name)) throw new AssertionError("Unknown fluid " + name);
                assertEquals(entry.substring(entry.indexOf('=') + 1), whatHappens(tank, fluids.get(name), facing), id + " " + facing + " " + name);
                compared++;
            }
        }
        assertTrue(compared > 5_000);
    }

    private static JsonArray reference(String file) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of(System.getProperty("gregtech.projectDir"), "reference", file))).getAsJsonArray();
    }

    private static String whatHappens(LargeTankProcess tank, LargeTankProcess.Contents contents, LargeTankProcess.Facing facing) {
        String[] result = {"N"};
        tank.tick(contents, facing, new LargeTankProcess.Surroundings() {
            @Override
            public void empty() {
                if (result[0].equals("N")) result[0] = "V";
            }

            @Override
            public void fizz() {}

            @Override
            public void meltDown() {
                result[0] = "M";
            }

            @Override
            public void dissolve() {
                result[0] = "D";
            }

            @Override
            public void corrupt() {
                result[0] = "C";
            }

            @Override
            public void pushOut() {
                result[0] = "P";
            }
        });
        return result[0];
    }

    /** From the formulas in {@code MultiTileEntityLogisticsCore}. */
    @Test
    void theLogisticsCoreCountsItsEnergy() {
        LogisticsCoreProcess.Processors processors = new LogisticsCoreProcess.Processors(4, 9, 200, 2);
        assertEquals(new LogisticsCoreProcess.Processors(4, 9, 108, 2), processors);
        assertEquals(11, processors.range());
        assertEquals(20 + 4 + 9 + 108 + 2, processors.upkeep());
        assertEquals(128 + 4 * 64 * 2, processors.energyToWork());
        assertEquals(128 + 4 * 256 * 2, processors.capacity());
        assertEquals(32_000, processors.litresPerMove());

        LogisticsCoreProcess core = new LogisticsCoreProcess();
        assertEquals(5, core.insert(processors, 255, 5, false));
        assertEquals(0, core.energy());
        assertEquals(5, core.insert(processors, -512, 5, false));
        assertEquals(2_560, core.energy());
        assertEquals(0, core.insert(processors, 512, 1, false));
        assertTrue(core.canWork(processors));
        core.payForItems(64);
        core.payForFluid(251);
        core.payUpkeep(processors);
        assertEquals(2_560 - 64 - 2 - 143, core.energy());
        for (int all = 1; all < 120; all++) {
            for (int used = 0; used <= all + 1; used++) {
                long signal = used <= 0 ? 0 : used >= all ? 15 : 14 - Math.max(0, Math.min(13, (all - used) * 14L / all));
                long picture = used <= 0 ? 0 : used >= all ? 10 : 9 - Math.max(0, Math.min(8, (all - used) * 9L / all));
                assertEquals(signal, LogisticsCoreProcess.display(used, all, 15));
                assertEquals(picture, LogisticsCoreProcess.display(used, all, 10));
            }
        }
    }
}
