package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class TankResourcesTest {
    @Test
    void everyModelAndTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        TankAssets.addTo(files);
        files.putAll(ToolAssets.create());
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                        .filter(texture -> !texture.startsWith("#"))
                        .map(texture -> "textures/" + ResourceLocation.parse(texture).getPath() + ".png")
                        .filter(path -> TankResourcesTest.class.getResource("/assets/gregtech/" + path) == null).forEach(missing::add);
                if (json.has("elements")) checkVariables(json, missing);
            }
            if (json.has("variants")) {
                json.getAsJsonObject("variants").asMap().values().stream()
                        .map(variant -> ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString()))
                        .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json")))
                        .forEach(model -> missing.add(model.toString()));
            }
        });
        assertEquals(Set.of(), missing);
        GTTanks.byId().values().forEach(block -> {
            assertTrue(files.containsKey(block.getId().withPrefix("blockstates/").withSuffix(".json")), block.toString());
            assertTrue(files.containsKey(block.getId().withPrefix("models/item/").withSuffix(".json")), block.toString());
        });
        assertEquals(20 + 14 + 1, GTTanks.barrels().size());
        assertEquals(6, GTTanks.taps().size());
        assertEquals(6, GTTanks.funnels().size());
        assertEquals(4, GTTanks.measuringPots().size());
    }

    private static void checkVariables(JsonObject model, Set<String> missing) {
        model.getAsJsonArray("elements").forEach(element -> element.getAsJsonObject().getAsJsonObject("faces").asMap().values().forEach(face -> {
            String variable = face.getAsJsonObject().get("texture").getAsString().substring(1);
            if (!model.getAsJsonObject("textures").has(variable)) missing.add(variable);
        }));
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        JsonObject names = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(
                TankResourcesTest.class.getResourceAsStream("/assets/gregtech/lang/en_us.json")), StandardCharsets.UTF_8)).getAsJsonObject();
        Map<Integer, String> originals = new HashMap<>();
        GTTanks.barrels().forEach(block -> originals.put(block.get().definition().id(), block.get().definition().displayName()));
        GTTanks.fittings().forEach(block -> originals.put(block.get().definition().id(), block.get().definition().displayName()));
        GTTanks.measuringPots().forEach(block -> originals.put(block.get().definition().id(), block.get().definition().displayName()));
        GTTanks.byId().forEach((id, block) -> assertEquals(originals.get(id), names.get(block.get().getDescriptionId()).getAsString()));
        GTTanks.clayPartsById().values().forEach(clay -> assertTrue(names.has(clay.get().getDescriptionId())));
    }

    @Test
    void firingClayWorksForAllOfThem(MinecraftServer server) {
        assertEquals("tap/ceramic", fire(server, GTTanks.CLAY_TAP.toStack()));
        assertEquals("funnel/ceramic", fire(server, GTTanks.CLAY_FUNNEL.toStack()));
        assertEquals("measuring_pot/ceramic", fire(server, GTTanks.CLAY_MEASURING_POT.toStack()));
        assertEquals("faucet/ceramic", fire(server, GTCrucibles.CLAY_FAUCET.toStack()));
    }

    private static String fire(MinecraftServer server, ItemStack clay) {
        SingleRecipeInput furnace = new SingleRecipeInput(clay);
        ItemStack result = server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, server.overworld())
                .orElseThrow().value().assemble(furnace, server.registryAccess());
        return BuiltInRegistries.ITEM.getKey(result.getItem()).getPath();
    }

    @Test
    void theMercuryBottleLeavesItsGlassInTheGrid(MinecraftServer server) {
        assertTrue(GTTanks.MERCURY_BOTTLE.toStack().getCraftingRemainingItem().is(Items.GLASS_BOTTLE));
        assertTrue(new ItemStack(GTTools.THERMOMETER.get()).isStackable());
    }
}
