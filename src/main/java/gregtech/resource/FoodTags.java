package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.food.FoodType;
import gregtech.registry.GTFood;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Creates the tags of food. They follow from its names in the original's OreDictionary, and animals look for some of them. */
final class FoodTags {
    static final String BOTTLES = GregTech.MOD_ID + ":gt.multiitem.bottles";
    /** Bottled ingredients of crafting recipes, by damage value in the original. They belong here as soon as they exist. */
    private static final Map<String, Integer> BOTTLED = Map.of("foodKetchup", 3101, "foodHeavycream", 1101, "foodBarbecuesauce", 805);
    /** Groups with several words, or that others call something else. */
    private static final Map<String, String> SPECIAL_NAMES = Map.ofEntries(
            Map.entry("cropAppleDarkRed", "c:crops/dark_red_apple"),
            Map.entry("cropAppleGreen", "c:crops/green_apple"),
            Map.entry("cropAppleRed", "c:crops/red_apple"),
            Map.entry("cropAppleYellow", "c:crops/yellow_apple"),
            Map.entry("cropChilipepper", "c:crops/chili_pepper"),
            Map.entry("cropCurrantsBlack", "c:crops/black_currants"),
            Map.entry("cropCurrantsRed", "c:crops/red_currants"),
            Map.entry("cropCurrantsWhite", "c:crops/white_currants"),
            Map.entry("cropGrapeGreen", "c:crops/green_grapes"),
            Map.entry("cropGrapePurple", "c:crops/purple_grapes"),
            Map.entry("cropGrapeRed", "c:crops/red_grapes"),
            Map.entry("cropGrapeWhite", "c:crops/white_grapes"),
            Map.entry("foodAbyssalDough", "c:foods/abyssal_dough"),
            Map.entry("foodBarbecuesauce", "c:foods/barbecue_sauce"),
            Map.entry("foodBoiledegg", "c:foods/boiled_egg"),
            Map.entry("foodChocolateDough", "c:foods/chocolate_dough"),
            Map.entry("foodChocolatebar", "c:foods/chocolate_bar"),
            Map.entry("foodChocolateraisins", "c:foods/chocolate_raisins"),
            Map.entry("foodDough", "c:foods/dough"),
            Map.entry("foodEggDough", "c:foods/egg_dough"),
            Map.entry("foodFirmtofu", "c:foods/firm_tofu"),
            Map.entry("foodFriedegg", "c:foods/fried_egg"),
            Map.entry("foodHeavycream", "c:foods/heavy_cream"),
            Map.entry("foodRaisincookies", "c:foods/raisin_cookies"),
            Map.entry("foodRibbbq", "c:foods/barbecue_rib"),
            Map.entry("foodScrambledegg", "c:foods/scrambled_egg"),
            Map.entry("foodScrapmeat", "c:foods/scrap_meat"),
            Map.entry("foodSugarDough", "c:foods/sugar_dough"),
            Map.entry("itemAntler", "gregtech:antlers"),
            Map.entry("itemEgg", "c:eggs"),
            Map.entry("itemHoof", "gregtech:hooves"),
            Map.entry("itemHorn", "gregtech:horns"),
            Map.entry("itemIvory", "gregtech:ivory"),
            Map.entry("itemPlantRemains", "gregtech:plant_remains"),
            Map.entry("itemTusk", "gregtech:tusks"),
            Map.entry("listAllcitrus", "c:foods/citrus"),
            Map.entry("listAllicecream", "c:foods/ice_cream"),
            Map.entry("listAllmeatsubstitute", "c:foods/meat_substitute"),
            Map.entry("listAllveggie", "c:foods/vegetable"),
            Map.entry("slimeball", "c:slime_balls"));
    private static final String CROP = "crop";
    private static final String FOOD = "food";
    private static final String LIST = "listAll";
    private static final String ICE_CREAM = "icecream";

    private final Map<ResourceLocation, Set<ResourceLocation>> tags = new HashMap<>();

    private FoodTags() {}

    static void addTo(Map<ResourceLocation, String> files) {
        FoodTags tags = new FoodTags();
        GTFood.items().forEach((type, item) -> {
            type.oreNames().forEach(name -> tagOf(name).ifPresent(tag -> tags.add(tag, item.getId())));
            type.barOf().ifPresent(material -> {
                tags.add(common("ingots/" + material.replaceAll("(?<=[a-z])(?=[A-Z])", "_").toLowerCase(Locale.ROOT)), item.getId());
                tags.add(common("ingots"), item.getId());
            });
            if (type.stat().isPresent()) tags.add(common("foods"), item.getId());
            tags.addForAnimals(type, item.getId());
        });
        // An apple of vanilla is a red one.
        tags.add(tagOf("cropAppleRed").orElseThrow(), ResourceLocation.withDefaultNamespace("apple"));
        BOTTLED.forEach((name, meta) -> OldItems.find(BOTTLES, meta)
                .forEach(bottle -> tags.add(tagOf(name).orElseThrow(), BuiltInRegistries.ITEM.getKey(bottle))));
        tags.tags.forEach((tag, items) -> {
            JsonArray entries = new JsonArray();
            items.forEach(item -> entries.add(item.toString()));
            TagFiles.add(files, "tags/item/", tag, entries);
        });
    }

    /** Whether anything in a group exists. Bottles may not. */
    static boolean exists(String oreName) {
        return !BOTTLED.containsKey(oreName) || !OldItems.find(BOTTLES, BOTTLED.get(oreName)).isEmpty();
    }

    /** @param oreName a group of the original's OreDictionary. Empty if nobody needs it as a tag */
    static Optional<ResourceLocation> tagOf(String oreName) {
        String special = SPECIAL_NAMES.get(oreName);
        if (special != null) return Optional.of(ResourceLocation.parse(special));
        for (String start : List.of(CROP, FOOD, LIST)) {
            if (!oreName.startsWith(start)) continue;
            String name = oreName.substring(start.length()).toLowerCase(Locale.ROOT);
            if (start.equals(CROP)) return Optional.of(common("crops/" + name));
            for (String state : List.of("raw", "cooked")) {
                if (name.endsWith(state)) name = state + "_" + name.substring(0, name.length() - state.length());
            }
            if (name.endsWith(ICE_CREAM) && !name.equals(ICE_CREAM)) name = name.substring(0, name.length() - ICE_CREAM.length()) + "_ice_cream";
            return Optional.of(common("foods/" + name));
        }
        return Optional.empty();
    }

    /** With these, animals follow whoever holds it, heal, grow and have children. The original only did the last for most. */
    private void addForAnimals(FoodType type, ResourceLocation item) {
        if (type.does("FeedCat")) {
            add(ItemTags.CAT_FOOD.location(), item);
            add(ItemTags.OCELOT_FOOD.location(), item);
        }
        if (type.does("FeedDog")) add(ItemTags.WOLF_FOOD.location(), item);
        if (type.does("FeedPig")) add(ItemTags.PIG_FOOD.location(), item);
    }

    private void add(ResourceLocation tag, ResourceLocation item) {
        tags.computeIfAbsent(tag, added -> new LinkedHashSet<>()).add(item);
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }
}
