package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTClayware;
import gregtech.registry.GTRocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Creates the furnace recipes of the original. Ovens use them as well. */
final class SmeltingRecipes {
    /** An item of the original. Most items with a material are found by form and material, whatever their old id was. */
    record OldItem(String item, int meta, String prefix, String material, int count) {}

    record OldRecipe(OldItem input, OldItem output, float experience) {}

    /** What happened to the recipes of the original. */
    record Summary(int created, int alreadyInMinecraft, int duplicates, int missingItems) {}

    record Result(Map<ResourceLocation, String> files, Summary summary) {}

    /** Any damage value. */
    private static final int WILDCARD = 32767;

    /** Vanilla items that recipes need but that do not stand for a material item. */
    private static final Map<String, Item> VANILLA_ITEMS = Map.of(
            "minecraft:glass_bottle", Items.GLASS_BOTTLE,
            "minecraft:gravel", Items.GRAVEL,
            "minecraft:piston", Items.PISTON,
            "minecraft:sticky_piston", Items.STICKY_PISTON,
            "minecraft:stone", Items.STONE);

    /** Inputs whose recipe Minecraft still has today. A second one would make the result a matter of luck. */
    static final Map<String, List<Item>> ALREADY_IN_MINECRAFT = Map.ofEntries(
            Map.entry("minecraft:beef", List.of(Items.BEEF)),
            Map.entry("minecraft:cactus", List.of(Items.CACTUS)),
            Map.entry("minecraft:chicken", List.of(Items.CHICKEN)),
            Map.entry("minecraft:clay", List.of(Items.CLAY)),
            Map.entry("minecraft:clay_ball", List.of(Items.CLAY_BALL)),
            Map.entry("minecraft:cobblestone", List.of(Items.COBBLESTONE)),
            Map.entry("minecraft:fish", List.of(Items.COD, Items.SALMON)),
            Map.entry("minecraft:netherrack", List.of(Items.NETHERRACK)),
            Map.entry("minecraft:porkchop", List.of(Items.PORKCHOP)),
            Map.entry("minecraft:potato", List.of(Items.POTATO)),
            Map.entry("minecraft:quartz_ore", List.of(Items.NETHER_QUARTZ_ORE)),
            Map.entry("minecraft:sand", List.of(Items.SAND, Items.RED_SAND)));

    private SmeltingRecipes() {}

    static void addTo(Map<ResourceLocation, String> files) {
        Result result = create();
        files.putAll(result.files());
        GregTech.LOGGER.debug("Smelting recipes: {}", result.summary());
    }

    static Result create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        Set<Item> inputs = new HashSet<>();
        int alreadyInMinecraft = 0;
        int duplicates = 0;
        int missingItems = 0;
        for (OldRecipe recipe : ReferenceDataLoader.read("smelting.json", new TypeToken<List<OldRecipe>>() {})) {
            if (ALREADY_IN_MINECRAFT.containsKey(recipe.input().item())) {
                alreadyInMinecraft++;
                continue;
            }
            Optional<Item> input = find(recipe.input());
            Optional<Item> output = find(recipe.output());
            if (input.isEmpty() || output.isEmpty()) {
                missingItems++;
            } else if (inputs.add(input.get())) {
                GeneratedPack.addJson(files, location(input.get()), smelting(input.get(), output.get(), recipe));
            } else {
                // Old ids of the same material, or an entry for a damage value next to one for any damage value.
                duplicates++;
            }
        }
        return new Result(files, new Summary(files.size(), alreadyInMinecraft, duplicates, missingItems));
    }

    private static Optional<Item> find(OldItem old) {
        if (old.prefix() != null) {
            MaterialCatalog catalog = MaterialCatalog.get();
            Optional<Item> item = MaterialItemLookup.find(catalog.form(old.prefix()), catalog.material(old.material()));
            if (item.isPresent()) return item;
        }
        Optional<Item> rock = GTRocks.findOriginal(old.item(), old.meta()).map(block -> block.asItem());
        if (rock.isPresent()) return rock;
        Optional<Item> clayware = GTClayware.findOriginal(old.item(), old.meta());
        if (clayware.isPresent()) return clayware;
        boolean isBaseItem = old.meta() == 0 || old.meta() == WILDCARD;
        return isBaseItem ? Optional.ofNullable(VANILLA_ITEMS.get(old.item())) : Optional.empty();
    }

    private static ResourceLocation location(Item input) {
        return GregTech.id("recipe/smelting/" + BuiltInRegistries.ITEM.getKey(input).getPath());
    }

    private static JsonObject smelting(Item input, Item output, OldRecipe recipe) {
        JsonObject ingredient = new JsonObject();
        ingredient.addProperty("item", BuiltInRegistries.ITEM.getKey(input).toString());
        JsonObject result = new JsonObject();
        result.addProperty("id", BuiltInRegistries.ITEM.getKey(output).toString());
        result.addProperty("count", recipe.output().count());

        JsonObject content = new JsonObject();
        content.addProperty("type", "minecraft:smelting");
        content.add("ingredient", ingredient);
        content.add("result", result);
        content.addProperty("experience", recipe.experience());
        return content;
    }
}
