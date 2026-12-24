package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.registry.GTElectric;
import gregtech.registry.GTTools;
import gregtech.registry.GTWires;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Models, names, drops and tags of wires and everything else that is electric. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricResourcesTest {
    private final Map<ResourceLocation, String> files = new HashMap<>();

    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        WireAssets.addTo(files);
        ElectricAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.values().stream().map(text -> JsonParser.parseString(text).getAsJsonObject()).forEach(json -> collectMissing(json, missing));
        assertEquals(Set.of(), missing);
        GTElectric.machines().forEach(block -> {
            int states = block.get().getStateDefinition().getPossibleStates().size();
            int variants = file(block.getId().withPrefix("blockstates/")).getAsJsonObject("variants").size();
            // The colour shows how an engine is set, so all settings share a model.
            assertEquals(block.getId().getPath().startsWith("engine/") ? states / 32 : states, variants, block.getId().toString());
        });
        // Sizes and texture sets, not materials, decide how many models there are.
        assertTrue(files.keySet().stream().filter(file -> file.getPath().startsWith("models/block/wire/")).count() < 200);
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        WireAssets.addTo(files);
        ElectricAssets.addTo(files);
        JsonObject generated = file(GregTech.id("lang/en_us"));
        GTWires.wires().forEach(wire -> assertEquals(wire.get().type().definition().displayName(),
                generated.get(wire.get().getDescriptionId()).getAsString()));
        GTElectric.machines().forEach(block -> assertEquals(((MachineBlock) block.get()).definition().displayName(),
                generated.get(block.get().getDescriptionId()).getAsString()));
        GTElectric.batteries().forEach(battery -> assertEquals(battery.get().type().definition().displayName(),
                generated.get(battery.get().getDescriptionId()).getAsString()));
        JsonObject names = JsonParser.parseReader(new InputStreamReader(
                getClass().getResourceAsStream("/assets/gregtech/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String tab : List.of("electric_wires", "dynamos", "motors", "heaters", "coolers", "magnets", "lasers", "transformers",
                "battery_boxes", "batteries", "solar_panels")) {
            assertTrue(names.has("itemGroup.gregtech." + tab), tab);
            assertFalse(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id(tab)).getIconItem().isEmpty(), tab);
        }
    }

    @Test
    void theRightToolsPickThemUp(MinecraftServer server) {
        Stream.concat(GTWires.wires().map(wire -> wire.getId()), Stream.concat(GTElectric.machines().map(block -> block.getId()),
                GTElectric.batteries().map(battery -> battery.getId()))).forEach(id -> assertNotSame(LootTable.EMPTY,
                server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id.withPrefix("blocks/"))), id.toString()));
        GTWires.wires().forEach(wire -> {
            assertEquals(wire.get().type().definition().stackSize(), wire.toStack().getMaxStackSize());
            assertTrue(wire.get().defaultBlockState().requiresCorrectToolForDrops());
        });
        ItemStack cutter = GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
        assertTrue(cutter.isCorrectToolForDrops(state("wire_gt01/tin")));
        assertFalse(wrench.isCorrectToolForDrops(state("wire_gt01/tin")));
        assertTrue(wrench.isCorrectToolForDrops(state("battery_box/lv")));
        assertFalse(wrench.isCorrectToolForDrops(state("battery_box/luv")), "Iridium is too hard");
        assertTrue(state("battery/alkaline/lv").is(BlockTags.MINEABLE_WITH_PICKAXE));
        assertFalse(state("battery/alkaline/lv").requiresCorrectToolForDrops());
    }

    private void collectMissing(JsonObject json, Set<String> missing) {
        if (json.has("textures")) {
            json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                    .filter(texture -> !texture.startsWith("#"))
                    .filter(texture -> getClass().getResource("/assets/gregtech/textures/" + ResourceLocation.parse(texture).getPath() + ".png") == null)
                    .forEach(missing::add);
        }
        if (json.has("variants")) {
            json.getAsJsonObject("variants").asMap().values().stream().map(variant -> variant.getAsJsonObject().get("model").getAsString())
                    .forEach(model -> collectMissingModel(model, missing));
        }
        if (json.has("overrides")) {
            json.getAsJsonArray("overrides").forEach(override -> collectMissingModel(override.getAsJsonObject().get("model").getAsString(), missing));
        }
    }

    private void collectMissingModel(String model, Set<String> missing) {
        if (!files.containsKey(ResourceLocation.parse(model).withPrefix("models/").withSuffix(".json"))) missing.add(model);
    }

    private JsonObject file(ResourceLocation path) {
        return JsonParser.parseString(files.get(path.withSuffix(".json"))).getAsJsonObject();
    }

    private static BlockState state(String block) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(block)).defaultBlockState();
    }
}
