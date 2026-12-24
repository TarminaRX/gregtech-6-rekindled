package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTSteamMachines;
import gregtech.tool.ToolTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SteamMachineResourcesTest {
    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        SteamMachineAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.values().stream().map(text -> JsonParser.parseString(text).getAsJsonObject()).forEach(json -> collectMissing(json, files, missing));
        collectMissing(read("models/block/machine/boiler_steam.json"), files, missing);
        assertEquals(Set.of(), missing);

        GTSteamMachines.all().forEach(block -> {
            JsonObject blockState = JsonParser.parseString(files.get(block.getId().withPrefix("blockstates/").withSuffix(".json"))).getAsJsonObject();
            assertEquals(block.get().getStateDefinition().getPossibleStates().size(), blockState.getAsJsonObject("variants").size());
        });
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        JsonObject names = read("lang/en_us.json");
        GTSteamMachines.all().forEach(block -> assertEquals(block.get().definition().displayName(),
                names.get(block.get().getDescriptionId()).getAsString()));
    }

    @Test
    void wrenchesPickThemUp(MinecraftServer server) {
        GTSteamMachines.all().forEach(block -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))));
            var state = block.get().defaultBlockState();
            assertTrue(state.is(ToolTypes.WRENCH.mineable()));
            int level = block.get().definition().harvestLevel();
            assertEquals(level == 1, state.is(BlockTags.NEEDS_STONE_TOOL));
            assertEquals(level == 2, state.is(BlockTags.NEEDS_IRON_TOOL));
            assertEquals(level == 3, state.is(BlockTags.NEEDS_DIAMOND_TOOL));
        });
        for (String tab : new String[] {"steam_boilers", "engines"}) {
            assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id(tab)).getIconItem().getDescriptionId().endsWith(".steam.steel"));
        }
    }

    private static void collectMissing(JsonObject json, Map<ResourceLocation, String> files, Set<String> missing) {
        if (json.has("textures")) {
            json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                    .filter(texture -> !texture.startsWith("#"))
                    .filter(texture -> resource("textures/" + ResourceLocation.parse(texture).getPath() + ".png") == null)
                    .forEach(missing::add);
        }
        if (json.has("variants")) {
            json.getAsJsonObject("variants").asMap().values().stream()
                    .map(variant -> ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString()))
                    .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json")))
                    .forEach(model -> missing.add(model.toString()));
        }
    }

    private static JsonObject read(String path) {
        return JsonParser.parseReader(new InputStreamReader(resource(path), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static InputStream resource(String path) {
        return SteamMachineAssets.class.getResourceAsStream("/assets/gregtech/" + path);
    }
}
