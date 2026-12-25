package gregtech.block.plant;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTPlants;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class PlantTest {
    private static final BlockPos POS = new BlockPos(8, 101, 8);

    @Test
    void flowersGrowOnTheirGroundAndDropThemselves(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(18, GTPlants.flowers().size());
        GTPlants.flowers().forEach((type, flower) -> {
            for (Block ground : List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.SAND, Blocks.RED_SAND, Blocks.STONE)) {
                level.setBlock(POS.below(), ground.defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean isSand = ground == Blocks.SAND || ground == Blocks.RED_SAND;
                boolean isRight = ground != Blocks.STONE && isSand == type.inDesert();
                assertEquals(isRight, flower.get().defaultBlockState().canSurvive(level, POS), type.name() + " on " + ground);
            }
            assertDrops(level, flower.get(), flower.toStack());
            FlowerPotBlock pot = GTPlants.pots().get(type).get();
            assertDrops(level, pot, new ItemStack(Blocks.FLOWER_POT), flower.toStack());
            assertEquals(pot, ((FlowerPotBlock) Blocks.FLOWER_POT).getFullPotsView().get(flower.getId()).get());
        });
    }

    @Test
    void glowtusShinesOnStillWater(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(16, GTPlants.glowtus().size());
        for (var glowtus : GTPlants.glowtus()) {
            for (Block ground : List.of(Blocks.WATER, Blocks.ICE, Blocks.GRASS_BLOCK)) {
                level.setBlock(POS.below(), ground.defaultBlockState(), Block.UPDATE_CLIENTS);
                assertEquals(ground == Blocks.WATER, glowtus.get().defaultBlockState().canSurvive(level, POS));
            }
            assertEquals(15, glowtus.get().defaultBlockState().getLightEmission(level, POS));
            assertDrops(level, glowtus.get(), glowtus.toStack());
        }
    }

    private static void assertDrops(ServerLevel level, Block block, ItemStack... expected) {
        List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), level, POS, null);
        assertEquals(List.of(expected).toString(), drops.toString());
    }

    @Test
    void everyPlantHasItsPicture() {
        Path textures = Path.of(System.getProperty("gregtech.projectDir"), "src/main/resources/assets/gregtech/textures/block");
        Stream.concat(GTPlants.flowers().values().stream(), GTPlants.glowtus().stream())
                .forEach(plant -> assertTrue(Files.exists(textures.resolve(plant.getId().getPath() + ".png")), plant.getId().toString()));
    }

    /** In both directions: the original's 21 recipes, and none for the flowers that it has none for. */
    @Test
    void craftsWhatTheOriginalDoes(MinecraftServer server) {
        int same = 0;
        List<Item> alone = new ArrayList<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", candidate -> candidate.has("inputs") && candidate.get("inputs").toString().contains("gt.block.flower."))) {
            JsonArray inputs = recipe.getAsJsonArray("inputs");
            ItemStack[] grid = new ItemStack[inputs.size()];
            for (int i = 0; i < grid.length; i++) {
                JsonObject input = inputs.get(i).getAsJsonObject();
                grid[i] = !input.has("ore") ? new ItemStack(OldItems.find(input.get("item").getAsString(), input.get("meta").getAsInt()).iterator().next())
                        : (input.get("ore").getAsString().equals("craftingToolSaw") ? GTTools.SAW : GTTools.KNIFE).get().create(ToolMaterials.of("Steel", "Wood"));
            }
            if (grid.length == 1) alone.add(grid[0].getItem());
            JsonObject output = recipe.getAsJsonObject("output");
            ItemStack expected = MaterialItemLookup.stack(output.get("prefix").getAsString(),
                    MaterialCatalog.get().material(output.get("material").getAsString()), output.get("count").getAsInt());
            assertEquals(expected.toString(), Crafting.craft(server, 1, grid.length, grid).toString());
            same++;
        }
        assertEquals(21, same);
        GTPlants.flowers().forEach((type, flower) -> {
            if (!alone.contains(flower.asItem())) assertTrue(Crafting.craft(server, 1, 1, flower.toStack()).isEmpty(), type.name());
        });
    }
}
