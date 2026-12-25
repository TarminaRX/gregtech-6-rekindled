package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class WoodResourcesTest {
    private static Map<ResourceLocation, String> files() {
        Map<ResourceLocation, String> files = new HashMap<>();
        TreeAssets.addTo(files);
        WoodAssets.addTo(files);
        return files;
    }

    @Test
    void everyModelAndTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = files();
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString).map(ResourceLocation::parse)
                    .filter(texture -> texture.getNamespace().equals(GregTech.MOD_ID))
                    .map(texture -> "/assets/gregtech/textures/" + texture.getPath() + ".png")
                    .filter(path -> WoodResourcesTest.class.getResource(path) == null).forEach(missing::add);
            Stream<JsonElement> models = json.has("variants") ? json.getAsJsonObject("variants").asMap().values().stream()
                    .map(variant -> variant.getAsJsonObject().get("model")) : Stream.ofNullable(json.get("parent"));
            models.map(model -> ResourceLocation.parse(model.getAsString())).filter(model -> model.getNamespace().equals(GregTech.MOD_ID))
                    .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json"))).forEach(model -> missing.add(model.toString()));
        });
        assertEquals(Set.of(), missing);
    }

    @Test
    void everyBlockAndItemHasANameAndAModel(MinecraftServer server) {
        Map<ResourceLocation, String> files = files();
        JsonObject names = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        List<DeferredBlock<? extends Block>> blocks = Stream.concat(GTWoods.blocks().stream(), GTTrees.all().stream().flatMap(GTTrees.TreeBlocks::all)).toList();
        assertEquals(Set.copyOf(blocks).size(), blocks.size());
        for (DeferredBlock<? extends Block> block : blocks) {
            assertTrue(names.has(block.get().getDescriptionId()), block.getId().toString());
            for (String folder : List.of("blockstates/", "models/item/")) {
                assertTrue(files.containsKey(block.getId().withPrefix(folder).withSuffix(".json")), folder + block.getId());
            }
        }
        GTWoods.panels().values().forEach(panel -> assertTrue(files.containsKey(panel.item().getId().withPrefix("models/item/").withSuffix(".json"))));
        Map<String, String> expected = Map.of("leaves.rainbowood", "Rainbow Leaves", "planks.wood", "Wood Planks", "fireproof_slab.crate", "Crate Slab (Fireproof)",
                "log.dead", "Dead Log", "fireproof_beam.rubber_wood", "Rubber Wood Beam (Fireproof)", "sap_hole.maple", "Tapped Maple",
                "fireproof_planks.blue_spruce", "Blue Spruce Planks (Fireproof)", "planks.treated", "Treated Planks", "fireproof_log.cinnamon", "Cinnamon Log (Fireproof)");
        expected.forEach((path, name) -> assertEquals(name, names.get("block.gregtech." + path).getAsString()));
    }
}
