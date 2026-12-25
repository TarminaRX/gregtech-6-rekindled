package gregtech.food;

import gregtech.TestLevels;
import gregtech.TestPlayers;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import gregtech.block.plant.Berry;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTFood;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What other parts of the mod know about food. */
@ExtendWith(EphemeralTestServerProvider.class)
class FoodElsewhereTest {
    @Test
    void nutsFromTreesAreFood(MinecraftServer server) {
        server.executeBlocking(() -> {
            ServerPlayer player = TestPlayers.holding(TestLevels.overworld(server), GTWoods.HAZELNUT.toStack());
            player.getFoodData().setFoodLevel(2);
            ItemStack nut = player.getMainHandItem();
            assertEquals(16, nut.getUseDuration(player));
            nut.finishUsingItem(player.level(), player);
            assertEquals(16, player.getData(GTFood.BODY).fat());
            assertEquals(4, player.getFoodData().getFoodLevel());
            assertTrue(nut.isEmpty());
        });
    }

    @Test
    void barsAreIngots() {
        MaterialCatalog catalog = MaterialCatalog.get();
        assertEquals(GTFood.food(32_101).get(), MaterialItemLookup.find(catalog.form("ingot"), catalog.material("Tofu")).orElseThrow());
        assertEquals("Butter", MaterialItemLookup.contentOf(GTFood.food(32_117).toStack()).orElseThrow().material().name());
    }

    @Test
    void ribsAreMeatAndBone() {
        assertEquals(2, ItemContents.of(GTFood.food(1200).toStack()).orElseThrow().size());
    }

    /** Recipes, loot and dungeons look food up by its old number. */
    @Test
    void everyOldNumberIsFound() {
        JsonArray all = ReferenceDataLoader.read("food-items.json", new TypeToken<JsonArray>() {});
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (JsonElement element : all) {
            JsonObject item = element.getAsJsonObject();
            String name = item.get("item").getAsString();
            if (!name.equals(FoodType.FOOD) && !name.equals(FoodType.CANS)) continue;
            if (OldItems.find(name, item.get("meta").getAsInt()).isEmpty()) missing.add(name + ":" + item.get("meta"));
            else found++;
        }
        assertEquals(List.of(), missing);
        assertEquals(266 + 57, found);
        assertEquals(Set.of(GTFood.EMPTY_CAN.get()), OldItems.find(OldItems.SMALL_THINGS, 998));
        assertEquals(Set.of(GTFood.SANDWICH_BLOCK.get().asItem()), OldItems.find(OldItems.MACHINES, 32_105));
    }

    @Test
    void bushesGrowEightBerries() {
        List<Item> expected = new ArrayList<>(List.of(Items.STRING));
        for (int berry = 110; berry <= 190; berry += berry == 110 ? 20 : 10) expected.add(GTFood.food(berry).get());
        assertEquals(expected, Berry.wild().stream().map(Berry::item).toList());
        assertEquals(0x0000FF, Berry.of(GTFood.food(110).get()).ripe());
    }

    @Test
    void cookedSalmonIsNotCod() {
        assertEquals(Set.of(Items.COOKED_COD), OldItems.find("minecraft:cooked_fished", 0));
        assertEquals(Set.of(Items.COOKED_SALMON), OldItems.find("minecraft:cooked_fished", 1));
    }
}
