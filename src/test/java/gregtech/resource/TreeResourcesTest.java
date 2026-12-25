package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTTrees;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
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
class TreeResourcesTest {
    private static Map<ResourceLocation, String> files() {
        Map<ResourceLocation, String> files = new HashMap<>();
        TreeAssets.addTo(files);
        return files;
    }

    @Test
    void everyModelAndTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = files();
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                        .map(texture -> "/assets/gregtech/textures/" + ResourceLocation.parse(texture).getPath() + ".png")
                        .filter(path -> TreeResourcesTest.class.getResource(path) == null).forEach(missing::add);
            }
            Stream<JsonElement> models = json.has("variants") ? json.getAsJsonObject("variants").asMap().values().stream()
                    .map(variant -> variant.getAsJsonObject().get("model")) : Stream.ofNullable(json.get("parent"));
            models.map(model -> ResourceLocation.parse(model.getAsString())).filter(model -> model.getNamespace().equals(GregTech.MOD_ID))
                    .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json")))
                    .forEach(model -> missing.add(model.toString()));
        });
        assertEquals(Set.of(), missing);
    }

    /** Exactly one model for each state that looks different. Stages, distances and water do not show. */
    @Test
    void everyStateHasOneModel(MinecraftServer server) {
        Map<ResourceLocation, String> files = files();
        List<DeferredBlock<? extends Block>> blocks = Stream.concat(
                GTTrees.all().stream().flatMap(GTTrees.TreeBlocks::all), Stream.of(GTTrees.RUBBER_RESIN_HOLE, GTTrees.SAP_BAG)).toList();
        assertEquals(7 * GTTrees.all().size() + 2, blocks.size());
        for (DeferredBlock<? extends Block> block : blocks) {
            Set<String> variants = JsonParser.parseString(files.get(block.getId().withPrefix("blockstates/").withSuffix(".json")))
                    .getAsJsonObject().getAsJsonObject("variants").keySet();
            block.get().getStateDefinition().getPossibleStates().forEach(state -> {
                Set<String> properties = new TreeSet<>();
                for (Property<?> property : state.getProperties()) properties.add(property.getName() + "=" + valueName(state.getValue(property)));
                long matching = variants.stream().filter(variant -> variant.isEmpty() || properties.containsAll(List.of(variant.split(",")))).count();
                assertEquals(1, matching, state.toString());
            });
        }
    }

    private static String valueName(Object value) {
        return value instanceof net.minecraft.util.StringRepresentable named ? named.getSerializedName() : value.toString();
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        JsonObject names = JsonParser.parseString(files().get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        Map<String, String> expected = Map.of("sapling", "Rubber Sapling", "leaves", "Rubber Leaves", "log", "Rubber Log", "bark_log", "Rubber Log",
                "beam", "Rubber Beam", "planks", "Rubberwood Planks", "slab", "Rubberwood Slab", "resin_hole", "Rubber Resin Hole");
        expected.forEach((path, name) -> assertEquals(name, names.get("block.gregtech." + path + ".rubber").getAsString()));
        assertEquals("Resin/Sap Bag", names.get("block.gregtech.sap_bag").getAsString());
        assertEquals("Rubber Resin", names.get(GTTrees.RUBBER_RESIN.get().getDescriptionId()).getAsString());
        GTTrees.all().stream().flatMap(GTTrees.TreeBlocks::all).forEach(block -> assertTrue(names.has(block.get().getDescriptionId())));
    }
}
