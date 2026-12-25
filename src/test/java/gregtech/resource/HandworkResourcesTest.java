package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTHandwork;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoods;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Looks, names and recipes of the blocks for work by hand. The recipes are compared with the export, place by place. */
@ExtendWith(EphemeralTestServerProvider.class)
class HandworkResourcesTest {
    private static final Map<String, String> TOOLS = Map.of("HardHammer", "hard_hammer", "Wrench", "wrench", "WireCutter", "wire_cutter", "File", "file",
            "Saw", "saw", "Screwdriver", "screwdriver", "Chisel", "chisel", "Knife", "knife", "RollingPin", "rolling_pin");
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();

    @Test
    void everyStateHasItsModel(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        HandworkAssets.addTo(files);
        GTHandwork.all().forEach(block -> {
            JsonObject variants = JsonParser.parseString(files.get(block.getId().withPath(path -> "blockstates/" + path + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(block.get().getStateDefinition().getPossibleStates().size(), variants.size());
            variants.asMap().values().forEach(variant -> {
                ResourceLocation model = ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString());
                assertTrue(files.containsKey(model.withPath(path -> "models/" + path + ".json")), model.toString());
            });
        });
    }

    @Test
    void namesAndTooltipsAreThere(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        HandworkAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.entrySet().stream().filter(file -> file.getKey().getPath().startsWith("lang/")).findFirst().orElseThrow().getValue()).getAsJsonObject();
        GTHandwork.all().forEach(block -> {
            assertEquals(block.get().definition().displayName(), names.get(block.get().getDescriptionId()).getAsString());
            assertTrue(block.get().description().size() >= 3);
            for (Component line : block.get().description()) {
                String key = ((TranslatableContents) line.getContents()).getKey();
                assertTrue(names.has(key), key);
            }
        });
        assertTrue(names.has(GTHandwork.CLAY_JUICER.get().getDescriptionId()));
    }

    @Test
    void recipesAreThoseOfTheOriginal(MinecraftServer server) {
        Set<String> expected = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && recipe.get("type").getAsString().equals("shaped"))) {
            JsonObject output = recipe.getAsJsonObject("output");
            String item = output.get("item").getAsString();
            int number = output.get("meta").getAsInt();
            if (!(item.equals(OldItems.MACHINES) && GTHandwork.byId().containsKey(number)) && !(item.equals(OldItems.SMALL_THINGS) && number == 994)) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(OldItems.find(item, number).iterator().next());
            expected.add(id.getPath());
            List<ItemStack> grid = new ArrayList<>();
            for (JsonElement input : recipe.getAsJsonArray("inputs")) grid.add(ingredient(input));
            ItemStack made = Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.toArray(ItemStack[]::new));
            assertEquals(id, BuiltInRegistries.ITEM.getKey(made.getItem()));
            assertEquals(1, made.getCount());
            // Another tool or a missing part must not do.
            for (int slot = 0; slot < grid.size(); slot++) {
                if (grid.get(slot).isEmpty()) continue;
                ItemStack removed = grid.set(slot, new ItemStack(Items.SADDLE));
                assertTrue(Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.toArray(ItemStack[]::new)).isEmpty(), id + " without " + removed);
                grid.set(slot, removed);
            }
        }
        // Those of clay come out of a furnace.
        assertEquals(GTHandwork.all().size() - 2 + 1, expected.size());
        Map<ResourceLocation, String> files = new HashMap<>();
        HandworkCrafting.addTo(files);
        assertEquals(expected.size() + 1, files.size());
        assertEquals(4, Crafting.craft(server, 1, 1, GTHandwork.CLAY_JUICER.toStack()).getCount());
    }

    @Test
    void aFurnaceHardensBowlAndJuicer(MinecraftServer server) {
        Map.of("clay_bowl", "ceramic_bowl", "clay_juicer", "juicer").forEach((clay, ceramic) -> {
            ItemStack raw = new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id(clay)));
            var recipe = server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(raw), server.overworld()).orElseThrow();
            assertEquals(GregTech.id(ceramic), BuiltInRegistries.ITEM.getKey(recipe.value().getResultItem(server.registryAccess()).getItem()));
        });
    }

    private static ItemStack ingredient(JsonElement input) {
        if (input.isJsonNull()) return ItemStack.EMPTY;
        JsonObject stack = input.getAsJsonObject();
        if (!stack.has("ore")) return new ItemStack(OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt()).iterator().next());
        String name = stack.get("ore").getAsString();
        if (name.equals("itemClay")) return new ItemStack(Items.CLAY_BALL);
        if (name.equals("plankAnyWood")) return new ItemStack(Items.OAK_PLANKS);
        if (name.equals("itemGlue")) return new ItemStack(OldItems.find("gregtech:gt.multiitem.bottles", 2200).stream().findFirst()
                .orElseGet(() -> GTWoods.GLUE_BOTTLE.get()));
        if (name.startsWith("craftingTool")) {
            TagKey<Item> tag = GTTools.usableAs(TOOLS.get(name.substring("craftingTool".length())));
            Item tool = BuiltInRegistries.ITEM.getTag(tag).orElseThrow().get(0).value();
            return tool instanceof MaterialToolItem own ? own.create(ToolMaterials.of("Steel", "Steel")) : new ItemStack(tool);
        }
        MaterialForm form = LONGEST_NAMES_FIRST.stream().filter(candidate -> name.startsWith(candidate.name())).findFirst().orElseThrow();
        ResourceLocation tag = MaterialItemTags.tagOf(form, name.substring(form.name().length()));
        return new ItemStack(BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tag)).orElseThrow().get(0).value());
    }
}
