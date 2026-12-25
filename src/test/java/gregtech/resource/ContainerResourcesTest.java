package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.storage.SlotsMenu;
import gregtech.registry.GTStorage;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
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

/** Models, names, drops and tags of chests, safes, drawers, lockers and crafting tables. */
@ExtendWith(EphemeralTestServerProvider.class)
class ContainerResourcesTest {
    private final Map<ResourceLocation, String> files = new HashMap<>();

    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        ContainerAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.values().stream().map(text -> JsonParser.parseString(text).getAsJsonObject()).forEach(json -> collectMissing(json, missing));
        assertEquals(Set.of("gregtech:block/storage/crate"), missing, "The crate is a file of storage blocks");
        GTStorage.byId().forEach((id, block) -> {
            int states = block.get().getStateDefinition().getPossibleStates().size();
            int variants = file(block.getId().withPrefix("blockstates/")).getAsJsonObject("variants").size();
            boolean isChest = block.getId().getPath().startsWith("chest/");
            assertEquals(isChest ? 1 : states, variants, block.getId().toString());
            assertTrue(files.containsKey(block.getId().withPath(path -> "models/item/" + path + ".json")));
        });
        assertTrue(files.keySet().stream().filter(file -> file.getPath().startsWith("models/block/")).count() < 150);
        for (String picture : List.of("entity/chest/metalchest_colored", "entity/chest/metalchest_plain", "entity/chest/woodchest_colored",
                "entity/chest/woodchest_plain", "entity/chest/lootchest_colored", "entity/chest/lootchest_plain",
                "gui/machine/advanced_crafting_table", "gui/machine/charging_crafting_table")) assertTrue(hasTexture(picture), picture);
        for (SlotsMenu.Layout layout : SlotsMenu.Layout.values()) assertTrue(hasTexture("gui/chest/" + layout.picture()), layout.name());
    }

    @Test
    void numbersNamesAndTabsAreThoseOfTheOriginal(MinecraftServer server) {
        ContainerAssets.addTo(files);
        JsonObject names = file(GregTech.id("lang/en_us"));
        GTStorage.byId().forEach((id, block) -> {
            assertEquals(MachineDefinitions.matching(machine -> machine.id() == id).getFirst().displayName(),
                    names.get(block.get().getDescriptionId()).getAsString());
            assertEquals(Set.of(block.asItem()), OldItems.find(OldItems.MACHINES, id));
        });
        for (GTStorage.Key key : GTStorage.Key.values()) assertEquals(Set.of(key.item().get()), OldItems.find(OldItems.SMALL_THINGS, key.originalId()));
        assertEquals("Iron Key", names.get("item.gregtech.key.iron").getAsString());
        for (String tab : List.of("chests", "safes", "crafting_tables", "drawers_and_lockers")) {
            assertNotNull(names.get("itemGroup.gregtech." + tab), tab);
            assertFalse(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id(tab)).getIconItem().isEmpty(), tab);
        }
        for (String path : List.of("chest/hsla_steel", "chest/tungsten/wooden", "safe/bedrock_hsla_alloy", "locked_safe/tin_alloy", "chest/mossy_stone")) {
            assertTrue(BuiltInRegistries.BLOCK.containsKey(GregTech.id(path)), path);
        }
    }

    @Test
    void theRightToolsPickThemUp(MinecraftServer server) {
        GTStorage.byId().values().stream().filter(block -> block != GTStorage.GARBAGE_DUMP).forEach(block -> assertTrue(LootTable.EMPTY
                != server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))), block.getId().toString()));
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack pickaxe = GTTools.PICKAXE.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack axe = GTTools.AXE.get().create(ToolMaterials.of("Steel", "Steel"));
        for (String path : List.of("safe/steel", "locked_safe/steel", "drawer/steel", "locker/steel", "charging_locker/steel",
                "advanced_crafting_table/steel", "charging_crafting_table/steel", "ender_garbage_dump")) {
            assertTrue(wrench.isCorrectToolForDrops(state(path)), path);
            assertFalse(pickaxe.isCorrectToolForDrops(state(path)), path);
            assertTrue(state(path).requiresCorrectToolForDrops(), path);
        }
        assertFalse(wrench.isCorrectToolForDrops(state("safe/tungsten_carbide")));
        assertTrue(pickaxe.isCorrectToolForDrops(state("chest/steel")));
        assertTrue(axe.isCorrectToolForDrops(state("chest/steel/wooden")));
        assertFalse(state("chest/steel/wooden").requiresCorrectToolForDrops());
        assertTrue(axe.isCorrectToolForDrops(state("loot_crate")));
        assertFalse(state("ender_garbage_bin").requiresCorrectToolForDrops());
    }

    private void collectMissing(JsonObject json, Set<String> missing) {
        if (json.has("textures")) {
            json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                    .filter(texture -> texture.startsWith("gregtech:")).map(texture -> ResourceLocation.parse(texture).getPath())
                    .filter(texture -> !hasTexture(texture)).forEach(missing::add);
        }
        if (json.has("variants")) {
            json.getAsJsonObject("variants").asMap().values().stream().map(variant -> variant.getAsJsonObject().get("model").getAsString())
                    .filter(model -> !files.containsKey(ResourceLocation.parse(model).withPrefix("models/").withSuffix(".json"))).forEach(missing::add);
        }
    }

    private boolean hasTexture(String path) {
        return getClass().getResource("/assets/gregtech/textures/" + path + ".png") != null;
    }

    private JsonObject file(ResourceLocation path) {
        return JsonParser.parseString(files.get(path.withSuffix(".json"))).getAsJsonObject();
    }

    private static BlockState state(String block) {
        return BuiltInRegistries.BLOCK.getOptional(GregTech.id(block)).orElseThrow(() -> new AssertionError(block)).defaultBlockState();
    }
}
