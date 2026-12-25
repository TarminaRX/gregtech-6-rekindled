package gregtech.machine.multiblock.process;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.machine.rotation.ConverterProcess;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Dynamos, turbines and heat exchangers. */
class LargeConvertersTest {
    static List<Traces.Run> dynamos() {
        return Traces.of("dynamo");
    }

    static List<Traces.Run> steamTurbines() {
        return Traces.of("steam");
    }

    static List<Traces.Run> gasTurbines() {
        return Traces.of("gas");
    }

    static List<Traces.Run> exchangers() {
        return Traces.of("exchanger");
    }

    private static final class World implements ConverterProcess.Surroundings {
        long takes;
        long size;
        int overcharges;

        void next(long takes) {
            this.takes = takes;
            size = 0;
        }

        @Override
        public long emit(long size, long packets) {
            assertEquals(1, packets);
            this.size = size;
            return Math.min(takes, packets);
        }

        @Override
        public void overcharge() {
            overcharges++;
        }
    }

    /** The original's own fuels, from the export. */
    private static FluidFuel.Lookup<String> fuels(String map) {
        Map<String, FluidFuel<String>> fuels = new HashMap<>();
        try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(
                Path.of(System.getProperty("gregtech.projectDir"), "reference/recipes/gt.recipe.fuels." + map + ".json.gz"))), StandardCharsets.UTF_8)) {
            for (JsonElement element : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("recipes")) {
                JsonObject recipe = element.getAsJsonObject();
                FluidAmount<String> input = fluids(recipe.getAsJsonArray("fluidInputs")).getFirst();
                long energy = Math.abs(recipe.get("eut").getAsLong() * recipe.get("duration").getAsLong());
                fuels.put(input.fluid(), new FluidFuel<>(input.amount(), energy, fluids(recipe.getAsJsonArray("fluidOutputs"))));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return fuels::get;
    }

    private static List<FluidAmount<String>> fluids(JsonArray array) {
        List<FluidAmount<String>> fluids = new ArrayList<>();
        for (JsonElement element : array) {
            fluids.add(new FluidAmount<>(element.getAsJsonObject().get("fluid").getAsString(), element.getAsJsonObject().get("amount").getAsLong()));
        }
        return fluids;
    }

    @ParameterizedTest
    @MethodSource("dynamos")
    void dynamosMatchTheOriginal(Traces.Run run) {
        run.header().number();
        LargeDynamoProcess dynamo = new LargeDynamoProcess(run.header().number(), run.header().number());
        World world = new World();
        for (Traces.Columns tick : run.ticks()) {
            long size = tick.number();
            long packets = tick.number();
            dynamo.setStopped(!tick.flag());
            world.next(tick.number());
            String message = tick.toString();
            assertEquals(tick.number(), dynamo.insert(size, packets, false, world), message);
            dynamo.tick(world);
            assertEquals(tick.number(), dynamo.energy(), message);
            assertEquals(tick.flag(), dynamo.isActive(), message);
            assertEquals(tick.number(), world.size, message);
            assertEquals(tick.number(), world.overcharges, message);
        }
    }

    @ParameterizedTest
    @MethodSource("steamTurbines")
    void steamTurbinesMatchTheOriginal(Traces.Run run) {
        run.header().number();
        LargeSteamTurbineProcess turbine = new LargeSteamTurbineProcess(run.header().number(), run.header().number());
        World world = new World();
        for (Traces.Columns tick : run.ticks()) {
            String message = tick.toString();
            long offered = tick.number();
            long added = tick.number();
            turbine.setStopped(!tick.flag());
            assertEquals(added, turbine.steamAccepted(offered), message);
            turbine.addSteam(added);
            turbine.removeWater(tick.number());
            world.next(tick.number());
            turbine.tick(world);
            LargeSteamTurbineProcess.State state = turbine.state();
            assertEquals(tick.number(), state.energy(), message);
            assertEquals(tick.number(), state.steam(), message);
            assertEquals(tick.number(), state.water(), message);
            assertEquals(tick.number(), state.usedSteam(), message);
            assertEquals(tick.number(), state.energyNextTick(), message);
            assertEquals(tick.flag(), turbine.isActive(), message);
            assertEquals(tick.number(), world.size, message);
            assertEquals(tick.number(), world.overcharges, message);
        }
    }

    @ParameterizedTest
    @MethodSource("gasTurbines")
    void gasTurbinesMatchTheOriginal(Traces.Run run) {
        run.header().number();
        LargeGasTurbineProcess<String> turbine = new LargeGasTurbineProcess<>(run.header().number(), run.header().number(), fuels("gas"));
        World world = new World();
        for (Traces.Columns tick : run.ticks()) {
            String message = tick.toString();
            String fuel = tick.text();
            long added = tick.number();
            turbine.setStopped(!tick.flag());
            if (added > 0) {
                assertEquals(true, turbine.accepts(fuel), message);
                assertEquals(added, turbine.fuelTank().fill(fuel, added), message);
            }
            for (ProcessTank<String> tank : turbine.exhaustTanks()) assertDrains(tick.number(), tank, message);
            world.next(tick.number());
            turbine.tick(world);
            assertEquals(tick.number(), turbine.energy(), message);
            assertEquals(tick.number(), turbine.fuelTank().amount(), message);
            for (ProcessTank<String> tank : turbine.exhaustTanks()) assertEquals(tick.number(), tank.amount(), message);
            assertEquals(tick.flag(), turbine.isActive(), message);
            assertEquals(tick.number(), world.size, message);
        }
    }

    private static void assertDrains(long amount, ProcessTank<String> tank, String message) {
        assertEquals(amount, tank.drain(amount), message);
    }

    @ParameterizedTest
    @MethodSource("exchangers")
    void heatExchangersMatchTheOriginal(Traces.Run run) {
        run.header().number();
        LargeHeatExchangerProcess<String> exchanger = new LargeHeatExchangerProcess<>(run.header().number(), fuels("hot"));
        for (Traces.Columns tick : run.ticks()) {
            String message = tick.toString();
            String fuel = tick.text();
            long added = tick.number();
            if (added > 0) {
                assertEquals(true, exchanger.accepts(fuel), message);
                assertEquals(added, exchanger.hotTank().fill(fuel, added), message);
            }
            long takes = tick.number();
            long[] given = new long[2];
            exchanger.tick(new LargeHeatExchangerProcess.Surroundings<>() {
                @Override
                public void emitHeat(long amountEach) {
                    given[0] = amountEach * LargeHeatExchangerProcess.TRANSMITTERS;
                }

                @Override
                public long pushOut(String fluid, long amount) {
                    return given[1] = Math.min(takes, amount);
                }
            });
            assertEquals(tick.number(), exchanger.energy(), message);
            assertEquals(tick.number(), exchanger.hotTank().amount(), message);
            assertEquals(tick.number(), exchanger.coldTank().amount(), message);
            assertEquals(tick.number(), given[0], message);
            assertEquals(tick.number(), given[1], message);
            assertEquals(tick.flag(), exchanger.isActive(), message);
            assertEquals(tick.flag(), exchanger.wasActive(), message);
        }
    }
}
