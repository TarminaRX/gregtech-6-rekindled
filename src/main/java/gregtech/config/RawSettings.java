package gregtech.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import gregtech.GregTech;
import net.neoforged.fml.loading.FMLPaths;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads values of a settings file before it is described. Only for numbers that decide which other settings exist, such as the number of
 * custom ore slots.
 */
final class RawSettings {
    private RawSettings() {}

    static Map<String, Integer> integers(String fileName, List<String> paths) {
        Map<String, Integer> values = new HashMap<>();
        try {
            Path file = FMLPaths.CONFIGDIR.get().resolve(fileName);
            if (!Files.exists(file)) return values;
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                CommentedConfig config = new TomlParser().parse(reader);
                for (String path : paths) {
                    Object value = config.get(path);
                    if (value instanceof Number number) values.put(path, number.intValue());
                }
            }
        } catch (Exception | LinkageError e) {
            GregTech.LOGGER.warn("Cannot read {} ahead of time, so it offers no custom slots", fileName, e);
        }
        return values;
    }
}
