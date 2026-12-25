package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.OldItems;
import gregtech.tool.ToolTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Names, pictures, drops, tags and tooltips of large machines and their parts. */
@ExtendWith(EphemeralTestServerProvider.class)
class MultiblockResourcesTest {
    private static MachineDefinition definitionOf(Block block) {
        return block instanceof MultiblockPartBlock part ? part.definition() : ((MachineBlock) block).definition();
    }

    @Test
    void identifiersAreThoseOthersRelyOn(MinecraftServer server) {
        assertEquals(45, GTMultiblocks.parts().size());
        Map.of(18000, "multiblock_part/fire_bricks", 18001, "wall/wood", 18002, "wall/stainless_steel", 18008, "wall/galvanized_steel",
                        18032, "dense_wall/tantalum_hafnium_carbide", 18041, "large_coil/niobium_titanium", 18101, "multiblock_part/heat_transmitter",
                        18200, "multiblock_part/versatile_quadcore_processor_unit")
                .forEach((number, path) -> assertEquals(path, GTMultiblocks.parts().get(number).getId().getPath()));
        assertEquals("multiblock/cryo_distillation_tower", GTMultiblocks.mains().get(17111).getId().getPath());
        GTMultiblocks.all().forEach(block -> assertEquals(Set.of(block.asItem()), OldItems.find(OldItems.MACHINES, definitionOf(block.get()).id())));
    }

    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        MultiblockAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                for (JsonElement texture : json.getAsJsonObject("textures").asMap().values()) {
                    String path = "/assets/gregtech/textures/" + ResourceLocation.parse(texture.getAsString()).getPath() + ".png";
                    if (getClass().getResource(path) == null) missing.add(path);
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
        GTMultiblocks.all().forEach(block -> assertEquals(block.get().getStateDefinition().getPossibleStates().size(),
                JsonParser.parseString(files.get(block.getId().withPrefix("blockstates/").withSuffix(".json"))).getAsJsonObject()
                        .getAsJsonObject("variants").size(), block.getId().toString()));
        GTMultiblocks.largeMachines().forEach(machine ->
                assertNotNull(getClass().getResource("/assets/gregtech/" + machine.get().screenTexture().getPath())));
    }

    @Test
    void namesAndTooltipsAreThere(MinecraftServer server) throws IOException {
        Map<ResourceLocation, String> files = new HashMap<>();
        MultiblockAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        // Tanks and crucibles share their lines with the small ones, which are in the ordinary language file.
        try (Reader ordinary = new InputStreamReader(getClass().getResourceAsStream("/assets/gregtech/lang/en_us.json"), StandardCharsets.UTF_8)) {
            names.asMap().putAll(JsonParser.parseReader(ordinary).getAsJsonObject().asMap());
        }
        GTMultiblocks.all().forEach(block -> {
            assertEquals(definitionOf(block.get()).displayName(), names.get(block.get().getDescriptionId()).getAsString());
            List<Component> lines = new ArrayList<>();
            block.get().appendHoverText(new ItemStack(block), Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            lines.forEach(line -> assertTrue(names.has(((TranslatableContents) line.getContents()).getKey()), line.toString()));
            assertTrue(lines.size() >= 2);
        });
        assertEquals("3x3x8 of Distillation Tower Parts", names.get("tooltip.gregtech.multiblock.distillation_tower.2").getAsString());
    }

    @Test
    void everythingDropsItselfAndNeedsTheRightTool(MinecraftServer server) {
        GTMultiblocks.all().forEach(block -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))));
            MachineDefinition definition = definitionOf(block.get());
            BlockState state = block.get().defaultBlockState();
            assertEquals(definition.harvestLevel(), ToolLevels.requiredBy(state), definition.displayName());
            assertTrue(state.is(switch (definition.harvestTool()) {
                case "wrench" -> ToolTypes.WRENCH.mineable();
                case "pickaxe" -> BlockTags.MINEABLE_WITH_PICKAXE;
                default -> BlockTags.MINEABLE_WITH_AXE;
            }), definition.displayName());
        });
    }
}
