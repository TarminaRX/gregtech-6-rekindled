package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.recipe.Crafting;
import gregtech.registry.GTStorageBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import gregtech.material.MaterialCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class StorageBlockResourcesTest {
    @Test
    void thousandsOfBlocksShareAFewModelsWithExistingTextures(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        StorageBlockAssets.addTo(files);
        Set<String> models = new HashSet<>();
        GTStorageBlocks.stream().forEach(block -> {
            assertNotNull(files.get(block.getId().withPath(path -> "models/item/" + path + ".json")));
            models.add(JsonParser.parseString(files.get(block.getId().withPath(path -> "blockstates/" + path + ".json"))).getAsJsonObject()
                    .getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        });
        assertTrue(models.size() < 40, "There are " + models.size() + " models");
        for (String model : models) assertNotNull(files.get(ResourceLocation.parse(model).withPath(path -> "models/" + path + ".json")), model);

        files.forEach((file, content) -> {
            if (!file.getPath().startsWith("models/block/")) return;
            JsonObject textures = JsonParser.parseString(content).getAsJsonObject().getAsJsonObject("textures");
            textures.asMap().values().forEach(texture -> {
                String path = "/assets/gregtech/textures/" + ResourceLocation.parse(texture.getAsString()).getPath() + ".png";
                assertNotNull(StorageBlockAssets.class.getResource(path), path);
            });
        });
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        StorageBlockAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        assertEquals("Block of Bronze Ingot", names.get("block.gregtech.storage.ingot.bronze").getAsString());
        assertEquals("Partial Crate of Bronze Ingot", names.get("block.gregtech.crate.ingot.bronze").getAsString());
        assertEquals("Crate of Bronze Ingot", names.get("block.gregtech.crate_64.ingot.bronze").getAsString());
        assertEquals("Blocks of Ingots", names.get("itemGroup.gregtech.block_ingot").getAsString());
    }

    @Test
    void otherModsFindThem(MinecraftServer server) {
        assertTrue(isIn("blockIngot", "Bronze", "c:storage_blocks/bronze"));
        assertTrue(isIn("blockIngot", "Bronze", "c:storage_blocks"));
        assertTrue(isIn("blockIngot", "Bronze", "gregtech:block_ingot/bronze"));
        assertTrue(isIn("blockIngot", "Copper", "gregtech:block_ingot/any_copper"));
        assertTrue(isIn("blockRaw", "Tin", "c:storage_blocks/raw_tin"));
        assertTrue(isIn("blockGem", "Ruby", "c:storage_blocks/ruby"));
        assertTrue(!isIn("blockDust", "Bronze", "c:storage_blocks/bronze"), "Not worth nine ingots");
        assertTrue(isIn("crateGt64Dust", "Bronze", "gregtech:crate_gt64_dust/bronze"));
        assertTrue(!isIn("crateGt64Dust", "Bronze", "c:storage_blocks"));
        assertTrue(new ItemStack(Items.IRON_BLOCK).is(tag("c:storage_blocks/iron")));
    }

    /** The three recipes of the original for a crate, with a screw of each group. */
    @Test
    void crateFromPlanksAndAScrew(MinecraftServer server) {
        MaterialCatalog catalog = MaterialCatalog.get();
        for (String screw : List.of("Iron", "Steel", "HSLASteel", "Oak", "PVC")) {
            ItemStack crate = Crafting.craft(server, 2, 2, new ItemStack[] {MaterialItemLookup.stack("screw", catalog.material(screw), 1), tool("saw"),
                    new ItemStack(Items.OAK_PLANKS), tool("screwdriver")});
            assertTrue(crate.is(GTStorageBlocks.EMPTY_CRATE.asItem()), screw + " makes " + crate);
        }
        assertTrue(GTStorageBlocks.EMPTY_CRATE.toStack().is(tag("minecraft:planks")));
    }

    private static ItemStack tool(String name) {
        return (name.equals("saw") ? GTTools.SAW : GTTools.SCREWDRIVER).get().create(ToolMaterials.of("Steel", "Steel"));
    }

    private static boolean isIn(String form, String material, String tag) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return GTStorageBlocks.find(catalog.form(form), catalog.material(material)).orElseThrow().toStack().is(tag(tag));
    }

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(name));
    }
}
