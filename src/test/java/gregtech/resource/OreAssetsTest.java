package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTOreBlocks;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class OreAssetsTest {

    @Test
    void everyBlockHasAModelWithExistingTextures(MinecraftServer server) {
        Map<ResourceLocation, String> files = createFiles();
        Set<String> models = new TreeSet<>();
        GTOreBlocks.all().values().forEach(blocks -> blocks.values().forEach(block -> {
            assertNotNull(files.get(block.getId().withPath(path -> "models/item/" + path + ".json")));
            models.add(json(files, block.getId().withPath(path -> "blockstates/" + path + ".json"))
                    .getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        }));
        assertFalse(models.isEmpty());

        Set<String> missing = new TreeSet<>();
        for (String model : models) {
            JsonObject textures = json(files, ResourceLocation.parse(model)
                    .withPath(path -> "models/" + path + ".json")).getAsJsonObject("textures");
            textures.asMap().values().stream()
                    .map(texture -> texture.getAsString())
                    .filter(texture -> !texture.startsWith("#"))
                    .map(ResourceLocation::parse)
                    // Tests run without the vanilla textures.
                    .filter(texture -> texture.getNamespace().equals(GregTech.MOD_ID))
                    .map(texture -> "/assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png")
                    .filter(texture -> OreAssets.class.getResource(texture) == null)
                    .forEach(missing::add);
        }
        assertEquals(List.of(), List.copyOf(missing));
    }

    // There is no newer way to read the elements of a model that has not been baked.
    @SuppressWarnings("deprecation")
    @Test
    void theGameUnderstandsTheModel(MinecraftServer server) {
        Map<ResourceLocation, String> files = createFiles();
        BlockModel iron = BlockModel.fromString(files.get(GregTech.id("models/block/ore/sandstone/metallic.json")));
        List<BlockElement> layers = iron.getElements();
        assertEquals(3, layers.size());
        assertTrue(layers.stream().allMatch(layer -> layer.faces.size() == 6));
        assertEquals(List.of(-1, 0, -1), layers.stream().map(OreAssetsTest::tintOfTop).toList());
        assertEquals("minecraft:block/sandstone_top", iron.getMaterial("top").texture().toString());

        BlockModel glowstone = BlockModel.fromString(files.get(
                GregTech.id("models/block/ore/netherrack/redstone_glowing.json")));
        assertEquals(List.of(0, 15, 15), glowstone.getElements().stream()
                .map(layer -> layer.getFaceData().blockLight()).toList());
    }

    @Test
    void blocksAreNamedAsInTheOriginal(MinecraftServer server) {
        JsonObject names = json(createFiles(), GregTech.id("lang/en_us.json"));
        assertEquals("Sand Native Lithium Ore", names.get("block.gregtech.ore.sand.lithium").getAsString());
        assertEquals("Stone Native Lithium Ore", names.get("block.gregtech.broken_ore.stone.lithium").getAsString());
        assertEquals("Small Native Copper Ore", names.get("block.gregtech.small_ore.basalt.copper").getAsString());
        assertEquals("Granite Native Copper Ore", names.get("block.gregtech.ore.granite_black.copper").getAsString());
        assertEquals("Small Ores", names.get("itemGroup.gregtech.ore_small").getAsString());
        assertEquals("Stone Ores", names.get("itemGroup.gregtech.ore_vanillastone").getAsString());
    }

    private static Map<ResourceLocation, String> createFiles() {
        Map<ResourceLocation, String> files = new HashMap<>();
        OreAssets.addTo(files);
        return files;
    }

    private static JsonObject json(Map<ResourceLocation, String> files, ResourceLocation file) {
        return JsonParser.parseString(files.get(file)).getAsJsonObject();
    }

    private static int tintOfTop(BlockElement layer) {
        BlockElementFace top = layer.faces.get(Direction.UP);
        return top.tintIndex();
    }
}
