package gregtech.recipe.viewer;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import gregtech.recipe.RecipeMapSettings;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The table of how NEI showed each map against the head of each file in {@code reference/recipes}. */
@ExtendWith(EphemeralTestServerProvider.class)
class NeiLookTest {
    private static final Path RECIPES = Path.of(System.getProperty("gregtech.projectDir"), "reference", "recipes");

    @Test
    void tableIsTheOriginals(MinecraftServer server) throws IOException {
        List<String> wrong = new ArrayList<>();
        for (RecipeMapSettings settings : RecipeMapSettings.all()) {
            JsonObject head = headOf(settings.name());
            NeiLook expected = new NeiLook(head.get("shownInNei").getAsBoolean(), head.get("showsVoltageAndAmperage").getAsBoolean(),
                    head.get("combinePower").getAsBoolean(), head.get("power").getAsLong(), head.get("specialValuePre").getAsString(),
                    head.get("specialValuePost").getAsString());
            if (!expected.equals(NeiLook.of(settings.name()))) wrong.add(settings.name() + " is " + expected);
            if (head.get("specialValueMultiplier").getAsLong() != 1) wrong.add(settings.name() + " multiplies its special value");
            if (expected.isShown() != ViewedMaps.named(settings.name()).isPresent()) wrong.add(settings.name() + " has a page: " + !expected.isShown());
        }
        assertEquals(List.of(), wrong);
    }

    /** Everything before the list of recipes. */
    private static JsonObject headOf(String map) throws IOException {
        try (JsonReader reader = new JsonReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(RECIPES.resolve(map + ".json.gz"))),
                StandardCharsets.UTF_8))) {
            JsonObject head = new JsonObject();
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (name.equals("recipes") || name.equals("handlers")) reader.skipValue();
                else head.add(name, JsonParser.parseReader(reader));
            }
            return head;
        }
    }
}
