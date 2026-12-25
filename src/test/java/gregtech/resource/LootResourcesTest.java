package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.storage.DungeonLoot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class LootResourcesTest {
    @Test
    void everyKindOfTreasureHasAName(MinecraftServer server) {
        JsonObject names = JsonParser.parseString(GeneratedPacks.createFiles(PackType.CLIENT_RESOURCES).get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        DungeonLoot.ALL.forEach(kind -> assertTrue(names.has(kind.translationKey()), kind.translationKey()));
    }
}
