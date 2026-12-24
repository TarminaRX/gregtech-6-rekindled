package gregtech.material;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Reads the data exported from the original mod. The build copies it from the project's {@code reference} folder. */
public final class ReferenceDataLoader {
    private static final String FOLDER = "/gregtech/reference/";
    private static final Gson GSON = new Gson();

    private ReferenceDataLoader() {}

    static MaterialCatalog loadCatalog() {
        return new MaterialCatalog(
                read("materials.json", new TypeToken<List<Material>>() {}),
                read("prefixes.json", new TypeToken<List<MaterialForm>>() {}),
                read("names.json", new TypeToken<Map<String, Map<String, String>>>() {}));
    }

    /** Reads one file of the {@code reference} folder. The build only ships those listed in build.gradle. */
    public static <T> T read(String fileName, TypeToken<T> type) {
        try (InputStream file = ReferenceDataLoader.class.getResourceAsStream(FOLDER + fileName)) {
            if (file == null) throw new IllegalStateException("Missing reference data: " + FOLDER + fileName);
            InputStream stream = fileName.endsWith(".gz") ? new GZIPInputStream(file) : file;
            Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            return GSON.fromJson(reader, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read reference data: " + fileName, e);
        }
    }
}
