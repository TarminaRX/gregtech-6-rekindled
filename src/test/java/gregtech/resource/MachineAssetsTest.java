package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MachineAssetsTest {
    @Test
    void everyModelAndTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        MachineAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                for (JsonElement texture : json.getAsJsonObject("textures").asMap().values()) {
                    ResourceLocation id = ResourceLocation.parse(texture.getAsString());
                    if (resource("textures/" + id.getPath() + ".png") == null) missing.add(id.toString());
                }
            }
            if (json.has("variants")) {
                for (JsonElement variant : json.getAsJsonObject("variants").asMap().values()) {
                    ResourceLocation model = ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString());
                    if (!files.containsKey(model.withPrefix("models/").withSuffix(".json"))) missing.add(model.toString());
                }
            }
        });
        assertEquals(Set.of(), missing);
        GTMachines.basicMachines().forEach(machine -> assertNotNull(resource(machine.get().screenTexture().getPath())));
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        JsonObject names = JsonParser.parseReader(
                new InputStreamReader(resource("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Map<ResourceLocation, String> generated = new HashMap<>();
        MachineAssets.addTo(generated);
        names.asMap().putAll(JsonParser.parseString(generated.get(GregTech.id("lang/en_us.json"))).getAsJsonObject().asMap());
        assertEquals("Furnace", names.get("container.gregtech.furnace").getAsString());
        GTMachines.all().forEach(block -> assertEquals(block.get().definition().displayName(),
                names.get(block.get().getDescriptionId()).getAsString()));
    }

    @Test
    void everyMachineDropsItselfAndNeedsTheRightTool(MinecraftServer server) {
        GTMachines.all().forEach(block -> {
            var table = server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/")));
            assertNotSame(LootTable.EMPTY, table);
            boolean brick = block.getId().getPath().endsWith("/brick");
            assertEquals(brick, block.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE));
            assertEquals(!brick, block.get().defaultBlockState().is(ToolTypes.WRENCH.mineable()));
        });
        assertTrue(GTMachines.basicMachines("oven").getFirst().get().defaultBlockState().is(BlockTags.NEEDS_IRON_TOOL));
        assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id("burning_boxes")).getIconItem().getDescriptionId()
                .endsWith("burning_box.solid.steel"));
        assertEquals(31 + 5 * 4, GTMachines.all().count());
    }

    @Test
    void moldsAndPartsHaveNamesAndPictures(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        TechnologyAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.remove(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        assertEquals(GTTechnology.entries().size() + GTSelectorTags.all().size(), files.size());
        files.values().forEach(model -> assertNotNull(resource("textures/" + ResourceLocation.parse(JsonParser.parseString(model)
                .getAsJsonObject().getAsJsonObject("textures").get("layer0").getAsString()).getPath() + ".png"), model));
        assertEquals("Bullet Casing Mold (Small)", names.get(GTTechnology.get(10896).get().getDescriptionId()).getAsString());
        assertEquals("Needs Circuit Wiring", names.get(GTTechnology.get(30000).get().getDescriptionId() + ".tooltip").getAsString());
        assertEquals("Selector Tag", names.get(GTSelectorTags.all().getLast().get().getDescriptionId()).getAsString());
    }

    private static InputStream resource(String path) {
        return MachineAssets.class.getResourceAsStream("/assets/gregtech/" + path);
    }
}
