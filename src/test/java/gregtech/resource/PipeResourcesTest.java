package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import gregtech.pipe.FluidPipeBlock;
import gregtech.registry.GTPipes;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class PipeResourcesTest {
    @Test
    void pipesShareAFewModelsWhoseTexturesExist(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        PipeAssets.addTo(files);
        List<JsonObject> models = files.entrySet().stream()
                .filter(file -> file.getKey().getPath().startsWith("models/block/"))
                .map(file -> JsonParser.parseString(file.getValue()).getAsJsonObject()).toList();
        // Seven sizes in eight texture sets, two of which exist as glowing ones as well.
        assertEquals(7 * (8 + 2), models.size());
        for (JsonObject model : models) {
            for (String name : List.of("side", "open_end")) {
                ResourceLocation texture = ResourceLocation.parse(model.getAsJsonObject("textures").get(name).getAsString());
                assertNotNull(getClass().getResource("/assets/gregtech/textures/" + texture.getPath() + ".png"), texture.toString());
            }
        }
        GTPipes.fluidPipes().forEach(pipe -> {
            String state = files.get(pipe.getId().withPrefix("blockstates/").withSuffix(".json"));
            String model = JsonParser.parseString(state).getAsJsonObject()
                    .getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString();
            assertTrue(files.containsKey(ResourceLocation.parse(model).withPrefix("models/").withSuffix(".json")), model);
        });
    }

    @Test
    void pipesDropThemselvesAndNeedTheRightTool(MinecraftServer server) {
        GTPipes.fluidPipes().forEach(pipe -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, pipe.getId().withPrefix("blocks/"))));
            assertEquals(pipe.get().type().definition().stackSize(), pipe.toStack().getMaxStackSize());
        });
        assertTrue(canMine("Steel", "medium/steel"));
        assertFalse(canMine("Bronze", "medium/tungsten"));
        assertFalse(canMine("Steel", "medium/wood"));
        assertTrue(state("medium/wood").is(BlockTags.MINEABLE_WITH_AXE));
        assertFalse(state("medium/wood").requiresCorrectToolForDrops());
        assertTrue(state("medium/steel").requiresCorrectToolForDrops());
        assertFalse(state("medium/rubber").requiresCorrectToolForDrops());
    }

    /** A medium pipe consists of three units, as many as the curved plates it is bent from. */
    @Test
    void pipesCanBeMelted(MinecraftServer server) {
        Optional<List<MaterialAmount>> contents = ItemContents.of(pipe("medium/bronze").toStack());
        assertEquals(Optional.of(List.of(new MaterialAmount("Bronze", 3 * MaterialUnits.UNIT))), contents);
    }

    private static boolean canMine(String wrench, String pipe) {
        ItemStack tool = GTTools.WRENCH.get().create(ToolMaterials.of(wrench, wrench));
        return tool.isCorrectToolForDrops(state(pipe));
    }

    private static BlockState state(String pipe) {
        return pipe(pipe).get().defaultBlockState();
    }

    private static DeferredBlock<FluidPipeBlock> pipe(String path) {
        return GTPipes.fluidPipes().filter(pipe -> pipe.getId().getPath().equals("fluid_pipe/" + path)).findFirst().orElseThrow();
    }
}
