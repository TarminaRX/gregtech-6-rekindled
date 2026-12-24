package gregtech.material;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Some packages have to work without the game, so that plain unit tests can check them. */
class MaterialPackageTest {
    private static final Path SOURCES = Path.of(System.getProperty("gregtech.projectDir"), "src/main/java/gregtech");

    @ParameterizedTest
    @ValueSource(strings = {"material", "machine/processing", "machine/melting"})
    void doesNotUseMinecraft(String folder) throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCES.resolve(folder))) {
            files = walk.filter(path -> path.toString().endsWith(".java")).toList();
        }
        assertFalse(files.isEmpty());
        for (Path file : files) {
            List<String> forbidden = Files.readAllLines(file).stream()
                    .filter(line -> line.startsWith("import net.minecraft") || line.startsWith("import net.neoforged"))
                    .toList();
            assertEquals(List.of(), forbidden, file.toString());
        }
    }
}
