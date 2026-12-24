package gregtech.recipe;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import java.util.zip.GZIPInputStream;

/** Reads what the exporter recorded from the original mod, for tests to compare with. */
public final class ReferenceRecipes {
    private static final Path FOLDER = Path.of(System.getProperty("gregtech.projectDir"), "reference");

    private ReferenceRecipes() {}

    /** One side of a recipe: "2 plate of Bronze". */
    public record Entry(String form, String material, int count) {
        static Entry of(ItemStack stack) {
            Content content = MaterialItemLookup.contentOf(stack).orElseThrow();
            return new Entry(content.form().name(), content.material().name(), stack.getCount());
        }

        ItemStack toStack() {
            return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        }
    }

    /** A recipe without the original's placeholder for an empty slot, which counts as an input of 0 pieces. */
    public record Recipe(List<Entry> inputs, List<Entry> outputs, List<Integer> chances, long energyPerTick, long duration) {
        static Recipe of(MachineRecipe recipe) {
            return new Recipe(
                    recipe.inputs().stream().map(input -> Entry.of(input.item())).toList(),
                    recipe.outputs().stream().map(output -> Entry.of(output.item())).toList(),
                    recipe.outputs().stream().map(RecipeOutput::chance).toList(),
                    recipe.energyPerTick(), recipe.duration());
        }

        boolean isCertain() {
            return chances.stream().allMatch(chance -> chance == 10_000);
        }
    }

    public static JsonElement read(String file) {
        try (JsonReader reader = open(file)) {
            return JsonParser.parseReader(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The matching entries of a file that is a list and too large to keep in memory as a whole. */
    public static List<JsonObject> readMatching(String file, Predicate<JsonObject> condition) {
        List<JsonObject> matching = new ArrayList<>();
        try (JsonReader reader = open(file)) {
            reader.beginArray();
            while (reader.hasNext()) {
                JsonObject entry = JsonParser.parseReader(reader).getAsJsonObject();
                if (condition.test(entry)) matching.add(entry);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return matching;
    }

    /** The parts of a recipe that differ between recipes made on demand. Chances and fluids are left out. */
    public record Raw(List<RawStack> inputs, List<RawStack> outputs, long eut, long duration) {}

    public record RawStack(String item, int meta, String prefix, String material, int count) {}

    /** Reads the entries of a list inside a file one by one, for files that are too large to keep in memory. */
    static void forEach(String file, String list, Consumer<Raw> action) {
        Gson gson = new Gson();
        try (JsonReader reader = open(file)) {
            reader.beginObject();
            while (reader.hasNext()) {
                if (!reader.nextName().equals(list)) {
                    reader.skipValue();
                    continue;
                }
                reader.beginArray();
                while (reader.hasNext()) action.accept(gson.fromJson(reader, Raw.class));
                reader.endArray();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static JsonReader open(String file) throws IOException {
        InputStream stream = Files.newInputStream(FOLDER.resolve(file));
        if (file.endsWith(".gz")) stream = new GZIPInputStream(stream);
        return new JsonReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    /** The recipes of a map that the original adds one by one, as they are in the file. */
    static List<JsonObject> fixed(String map) {
        return stream(read("recipes/gt.recipe." + map + ".json.gz").getAsJsonObject().getAsJsonArray("recipes"))
                .map(JsonElement::getAsJsonObject)
                .toList();
    }

    static List<Recipe> onDemand(String map) {
        return fromRules(map).stream().map(ReferenceRecipes::parse).toList();
    }

    /** The recipes of a map that the original makes when they are needed, as they are in the file. */
    static List<JsonObject> fromRules(String map) {
        return stream(read("recipes-on-demand/gt.recipe." + map + ".json.gz").getAsJsonObject().getAsJsonArray("recipes"))
                .map(JsonElement::getAsJsonObject)
                .toList();
    }

    /** All recipes of a map, fixed ones first, as they are in the files. */
    static List<JsonObject> all(String map) {
        return Stream.concat(fixed(map).stream(), fromRules(map).stream()).toList();
    }

    /** The entries of a map that differ from one launch of the original to the next. */
    static List<Recipe> orderDependent(String map) {
        return stream(read("order-dependent.json").getAsJsonArray())
                .map(JsonElement::getAsJsonObject)
                .filter(entry -> entry.get("file").getAsString().endsWith("/gt.recipe." + map + ".json.gz"))
                .map(entry -> parse(entry.getAsJsonObject("record")))
                .toList();
    }

    public static Stream<JsonElement> stream(JsonArray array) {
        return StreamSupport.stream(array.spliterator(), false);
    }

    private static Recipe parse(JsonObject recipe) {
        return new Recipe(
                entries(recipe.getAsJsonArray("inputs")),
                entries(recipe.getAsJsonArray("outputs")),
                stream(recipe.getAsJsonArray("chances")).map(JsonElement::getAsInt).toList(),
                recipe.get("eut").getAsLong(),
                recipe.get("duration").getAsLong());
    }

    private static List<Entry> entries(JsonArray stacks) {
        return stream(stacks)
                .map(JsonElement::getAsJsonObject)
                .filter(stack -> stack.get("count").getAsInt() > 0)
                .map(stack -> new Entry(textOf(stack, "prefix"), textOf(stack, "material"), stack.get("count").getAsInt()))
                .toList();
    }

    private static String textOf(JsonObject stack, String key) {
        return stack.has(key) ? stack.get(key).getAsString() : stack.get("item").getAsString();
    }
}
