package gregtech.material;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.material.MaterialEnchantments.Use;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares what materials give with {@code reference/enchantments.json}, in both directions. */
class MaterialEnchantmentsTest {
    private static final Map<Use, String> LISTS = Map.of(Use.TOOL, "tools", Use.WEAPON, "weapons", Use.AMMO, "ammo",
            Use.RANGED, "ranged", Use.FISHING, "fishing", Use.ARMOR, "armor");

    @Test
    void everyListMatches() throws IOException {
        JsonObject file = read();
        Set<String> exported = new HashSet<>();
        int entries = 0;
        for (JsonElement element : file.getAsJsonArray("materials")) {
            JsonObject record = element.getAsJsonObject();
            Material material = MaterialCatalog.get().material(record.get("material").getAsString());
            exported.add(material.name());
            for (Map.Entry<Use, String> list : LISTS.entrySet()) {
                List<Leveled> expected = new ArrayList<>();
                for (JsonElement entry : record.getAsJsonArray(list.getValue())) {
                    JsonObject enchantment = entry.getAsJsonObject();
                    expected.add(new Leveled(MaterialEnchantments.idOf(enchantment.get("enchantment").getAsString()), enchantment.get("level").getAsInt()));
                }
                assertEquals(expected, MaterialEnchantments.of(material, list.getKey()), material.name() + " " + list.getValue());
                entries += expected.size();
            }
        }
        assertTrue(entries > 600, "Only " + entries);
        for (Material material : MaterialCatalog.get().materials()) {
            if (exported.contains(material.name())) continue;
            for (Use use : Use.values()) assertEquals(List.of(), MaterialEnchantments.of(material, use), material.name());
        }
    }

    @Test
    void knowsEveryEnchantmentOfTheOriginal() throws IOException {
        for (JsonElement element : read().getAsJsonArray("enchantments")) {
            String id = MaterialEnchantments.idOf(element.getAsJsonObject().get("name").getAsString());
            assertTrue(id.startsWith("minecraft:") || id.startsWith("gregtech:"), id);
        }
        assertEquals(List.of(new Leveled("minecraft:sharpness", 2)), MaterialEnchantments.of(MaterialCatalog.get().material("Steel"), Use.WEAPON));
    }

    static JsonObject read() throws IOException {
        try (Reader reader = Files.newBufferedReader(Path.of(System.getProperty("gregtech.projectDir"), "reference/enchantments.json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
