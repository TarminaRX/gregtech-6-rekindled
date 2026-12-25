package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class TransportResourcesTest {
    private static Stream<DeferredBlock<? extends Block>> blocks() {
        return Stream.of(GTItemPipes.pipes(), GTHoppers.hoppers(), GTPipelines.machines(), GTPipelines.pipelines().stream()).flatMap(blocks -> blocks);
    }

    @Test
    void everyStateHasAModelWhoseTexturesExist(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        TransportAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.get(ResourceLocation.parse("gregtech:lang/en_us.json"))).getAsJsonObject();
        blocks().forEach(block -> {
            assertTrue(names.has(Util.makeDescriptionId("block", block.getId())), block.getId().toString());
            assertTrue(files.containsKey(block.getId().withPrefix("models/item/").withSuffix(".json")));
            JsonObject variants = JsonParser.parseString(files.get(block.getId().withPrefix("blockstates/").withSuffix(".json")))
                    .getAsJsonObject().getAsJsonObject("variants");
            if (!variants.has("")) assertEquals(block.get().getStateDefinition().getPossibleStates().size(), variants.size());
            variants.asMap().values().forEach(variant -> {
                ResourceLocation model = ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString());
                String content = files.get(model.withPrefix("models/").withSuffix(".json"));
                assertNotNull(content, model.toString());
                checkTextures(JsonParser.parseString(content).getAsJsonObject());
            });
        });
        // Three sizes in four texture sets, with and without rings. No material of them glows.
        assertEquals(3 * 4 * 2, files.keySet().stream().filter(file -> file.getPath().startsWith("models/block/item_pipe/")).count());
    }

    private void checkTextures(JsonObject model) {
        if (model.has("children")) model.getAsJsonObject("children").asMap().values().forEach(child -> checkTextures(child.getAsJsonObject()));
        model.getAsJsonObject("textures").asMap().values().stream().map(texture -> texture.getAsString()).filter(texture -> !texture.startsWith("#"))
                .forEach(texture -> assertNotNull(getClass().getResource(
                        "/assets/gregtech/textures/" + ResourceLocation.parse(texture).getPath() + ".png"), texture));
    }

    @Test
    void allDropAndNeedAWrench(MinecraftServer server) {
        blocks().forEach(block -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))), block.getId().toString());
            assertTrue(GTTools.WRENCH.get().create(ToolMaterials.of("Adamantium", "Steel")).isCorrectToolForDrops(block.get().defaultBlockState())
                    || block.getId().getPath().contains("vibranium"), block.getId().toString());
            assertTrue(block.get().defaultBlockState().requiresCorrectToolForDrops());
        });
        Block osmium = block("item_pipe/osmium_elemental/medium");
        assertFalse(GTTools.WRENCH.get().create(ToolMaterials.of("Bronze", "Steel")).isCorrectToolForDrops(osmium.defaultBlockState()));
    }

    @Test
    void oldNumbersLeadToThem(MinecraftServer server) {
        assertEquals(Set.of(block("item_pipe/brass/medium").asItem()), OldItems.find(OldItems.MACHINES, 25002));
        assertEquals(Set.of(block("item_pipe/vibranium_silver/restrictive_huge").asItem()), OldItems.find(OldItems.MACHINES, 25907));
        assertEquals(Set.of(block("hopper/lead").asItem()), OldItems.find(OldItems.MACHINES, 8000));
        assertEquals(Set.of(block("queue_hopper/steel").asItem()), OldItems.find(OldItems.MACHINES, 8210));
        assertEquals(Set.of(block("pump/bronze").asItem()), OldItems.find(OldItems.MACHINES, 16001));
        assertEquals(Set.of(block("pipeline/fluid/draconium").asItem()), OldItems.find(GTPipelines.ORIGINAL_PIPELINES, 4));
    }

    /** Like fluid pipes they are a form of their material. */
    @Test
    void pipesCanBeMelted(MinecraftServer server) {
        assertEquals(Optional.of(List.of(new MaterialAmount("Brass", 3 * MaterialUnits.UNIT))),
                ItemContents.of(block("item_pipe/brass/medium").asItem().getDefaultInstance()));
    }

    private static Block block(String path) {
        return blocks().filter(block -> block.getId().getPath().equals(path)).findFirst().orElseThrow().get();
    }
}
