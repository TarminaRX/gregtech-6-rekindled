package gregtech.material;

import com.google.gson.Gson;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import gregtech.config.MaterialSettings;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;

/** Reads the data exported from the original mod. The build copies it from the project's {@code reference} folder. */
public final class ReferenceDataLoader {
    private static final String FOLDER = "/gregtech/reference/";
    private static final Gson GSON = new Gson();

    private ReferenceDataLoader() {}

    static MaterialCatalog loadCatalog() {
        return new MaterialCatalog(
                MaterialSettings.apply(read("materials.json", new TypeToken<List<Material>>() {})),
                MaterialSettings.applyToForms(read("prefixes.json", new TypeToken<List<MaterialForm>>() {})),
                read("names.json", new TypeToken<Map<String, Map<String, String>>>() {}));
    }

    /** Reads one file of the {@code reference} folder. The build only ships those listed in build.gradle. */
    public static <T> T read(String fileName, TypeToken<T> type) {
        try (Reader reader = open(fileName)) {
            return GSON.fromJson(reader, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read reference data: " + fileName, e);
        }
    }

    /**
     * Reads the entries of a list inside a file one by one, so that a long list is never in memory as a whole.
     *
     * @param list the key of the list in the file
     */
    public static <T> void readEach(String fileName, String list, Class<T> type, Consumer<T> action) {
        TypeAdapter<T> adapter = GSON.getAdapter(type);
        try (JsonReader reader = new JsonReader(open(fileName))) {
            boolean found = false;
            reader.beginObject();
            while (reader.hasNext()) {
                if (!reader.nextName().equals(list)) {
                    reader.skipValue();
                    continue;
                }
                found = true;
                reader.beginArray();
                while (reader.hasNext()) action.accept(adapter.read(reader));
                reader.endArray();
            }
            if (!found) throw new IllegalStateException("There is no " + list + " in " + fileName);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read reference data: " + fileName, e);
        }
    }

    private static Reader open(String fileName) throws IOException {
        InputStream file = ReferenceDataLoader.class.getResourceAsStream(FOLDER + fileName);
        if (file == null) throw new IllegalStateException("Missing reference data: " + FOLDER + fileName);
        return new InputStreamReader(fileName.endsWith(".gz") ? new GZIPInputStream(file) : file, StandardCharsets.UTF_8);
    }
}
