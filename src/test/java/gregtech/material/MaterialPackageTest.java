package gregtech.material;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MaterialPackageTest {
    private static final Path PACKAGE = Path.of(System.getProperty("gregtech.projectDir"), "src/main/java/gregtech/material");

    @Test
    void doesNotUseMinecraft() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(PACKAGE)) {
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
