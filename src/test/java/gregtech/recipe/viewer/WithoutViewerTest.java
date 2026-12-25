package gregtech.recipe.viewer;

import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The game runs without JEI: this server started without it, and nothing outside its package knows it. */
@ExtendWith(EphemeralTestServerProvider.class)
class WithoutViewerTest {
    private static final Path SOURCES = Path.of(System.getProperty("gregtech.projectDir"), "src", "main", "java");

    @Test
    void gameRunsWithoutJei(MinecraftServer server) {
        assertFalse(ModList.get().isLoaded("jei"));
        assertFalse(RecipeViewerLinks.open("gt.recipe.anvil"), "Without a viewer, a click on the anvil's foot does nothing");
        assertFalse(ViewedMaps.all().isEmpty());
    }

    @Test
    void onlyItsIntegrationUsesJei(MinecraftServer server) throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            List<String> users = files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> !SOURCES.relativize(file).startsWith(Path.of("gregtech", "integration", "jei")))
                    .filter(WithoutViewerTest::mentionsJei)
                    .map(file -> SOURCES.relativize(file).toString()).toList();
            assertEquals(List.of(), users);
        }
    }

    private static boolean mentionsJei(Path file) {
        try {
            return Files.readString(file).contains("mezz.jei");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
