package gregtech.machine.fuel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.machine.multiblock.process.FluidAmount;
import gregtech.machine.multiblock.process.FluidFuel;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/** The original's own fuels, straight from the export and without the game. */
public final class OriginalFuels {
    private OriginalFuels() {}

    /** @param map such as "burn" */
    public static Map<String, FluidFuel<String>> read(String map) {
        Map<String, FluidFuel<String>> fuels = new TreeMap<>();
        Path file = Path.of(System.getProperty("gregtech.projectDir"), "reference/recipes/gt.recipe.fuels." + map + ".json.gz");
        try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
            for (JsonElement element : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("recipes")) {
                JsonObject recipe = element.getAsJsonObject();
                FluidAmount<String> input = fluids(recipe.getAsJsonArray("fluidInputs")).getFirst();
                long energy = Math.abs(recipe.get("eut").getAsLong() * recipe.get("duration").getAsLong());
                fuels.put(input.fluid(), new FluidFuel<>(input.amount(), energy, fluids(recipe.getAsJsonArray("fluidOutputs"))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return fuels;
    }

    private static List<FluidAmount<String>> fluids(JsonArray array) {
        List<FluidAmount<String>> fluids = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject fluid = element.getAsJsonObject();
            fluids.add(new FluidAmount<>(fluid.get("fluid").getAsString(), fluid.get("amount").getAsLong()));
        }
        return fluids;
    }
}
