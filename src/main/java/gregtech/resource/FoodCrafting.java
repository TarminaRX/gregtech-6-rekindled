package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFood;
import gregtech.registry.GTTools;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the crafting recipes of food. Numbers are damage values in the original's food. */
final class FoodCrafting {
    private static final int CUCUMBER = 41;
    private static final int TOMATO = 11;
    private static final int ONION = 31;
    private static final int CHEESE = 1001;
    private static final int HAM = 1103;
    private static final int ANANAS = 271;
    private static final int FLAT_DOUGH = 4000;
    private static final int FLAT_DOUGH_WITH_KETCHUP = 4002;
    private static final int MOST_DOUGH_PER_KETCHUP = 5;
    private static final int SLIMEBALL_OF_BORAX = 12_099;
    private static final int STICKY_GOO = 12_098;

    /** Half a roll, and both halves together. */
    private record Bread(int whole, int slice, int both) {}

    private static final Bread BUN = new Bread(5001, 5002, 5003);
    private static final Bread BREAD = new Bread(0, 6002, 6003);
    private static final Bread BAGUETTE = new Bread(7001, 7002, 7003);

    private final Map<ResourceLocation, String> files;

    private FoodCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        FoodCrafting crafting = new FoodCrafting(files);
        crafting.addSlices();
        crafting.addDough();
        crafting.addPizzas();
        crafting.addSandwiches();
        crafting.addSnacks();
        crafting.addSlime();
        crafting.addCan();
    }

    private void addSlices() {
        slice("cropLemon", 1);
        slice("cropTomato", TOMATO);
        slice("cropOnion", ONION);
        slice("cropCucumber", CUCUMBER);
        slice("cropPickle", 43);
        slice("cropCarrot", 81);
        slice("cropBanana", 91);
        slice("cropAppleGreen", 211);
        slice("cropAppleYellow", 221);
        slice("cropAppleRed", 231);
        slice("cropAppleDarkRed", 241);
        slice("cropAnanas", ANANAS);
        slice("foodCheese", CHEESE);
        slice("foodBoiledegg", 1072);
        slice("foodHamraw", 1102);
        slice("foodHamcooked", HAM);
        slice("foodChocolateDough", 2000);
        slice(food(32_004), 2002, 4);
        slice(food(32_005), 2004, 4);
        slice("foodAbyssalDough", 2006);
        slice(food(14_001), 14_002, 8);
        slice("cropPotato", 9000, 1);
        add(8000, "", new ShapedRecipe("k", "X").with('X', group("cropPotato")).makesExactly(GTFood.food(8000).getId(), 1));
    }

    private void addDough() {
        shapeless(FLAT_DOUGH, 1, "", group("foodDough"), rollingPin());
        shapeless(11_000, 1, "", food(32_003), rollingPin());
        shapeless(3000, 1, "", times(4, group("foodSugarDough")));
        shapeless(5000, 1, "", group("foodDough"));
        shapeless(6000, 1, "", times(2, group("foodDough")));
        shapeless(7000, 1, "", times(3, group("foodDough")));
        shapeless(14_000, 1, "", times(4, group("foodDough")));
        for (Bread bread : List.of(BUN, BREAD, BAGUETTE)) {
            slice(bread == BREAD ? vanilla("bread") : food(bread.whole), bread.slice, 2);
            shapeless(bread.both, 1, "", times(2, food(bread.slice)));
            shapeless(bread.slice, 2, "_from_both", food(bread.both));
        }
        if (FoodTags.exists("foodHeavycream")) {
            ShapedRecipe.add(files, GregTech.id("cake"), new ShapedRecipe("C", "Z").with('C', group("foodHeavycream")).with('Z', food(3001))
                    .makes(ResourceLocation.withDefaultNamespace("cake"), 1));
        }
    }

    private void addPizzas() {
        if (FoodTags.exists("foodKetchup")) {
            for (int count = 1; count <= MOST_DOUGH_PER_KETCHUP; count++) {
                shapeless(FLAT_DOUGH_WITH_KETCHUP, count, "_" + count, Stream.concat(Stream.of(group("foodKetchup")), Stream.of(times(count, food(FLAT_DOUGH)))).toArray(JsonElement[]::new));
            }
        }
        pizza(4010, times(3, food(CHEESE)));
        pizza(4012, part("dust", "MeatCooked"));
        pizza(4014, food(CUCUMBER), food(TOMATO), food(ONION));
        pizza(4016, food(ANANAS), food(ANANAS), food(HAM), food(CHEESE));
    }

    private void addSandwiches() {
        filled(BUN, 5010, food(CUCUMBER), food(TOMATO), food(ONION));
        filled(BUN, 5011, times(3, food(CHEESE)));
        filled(BUN, 5012, part("ingot", "MeatCooked"));
        filled(BUN, 5013, group("foodChum"));
        filled(BUN, 5016, part("ingot", "Tofu"));
        filled(BUN, 5017, part("ingot", "SoylentGreen"));
        filled(BUN, 5018, part("ingot", "FishCooked"));
        filled(BREAD, 6010, veggies(2));
        filled(BREAD, 6011, times(5, food(CHEESE)));
        filled(BREAD, 6014, times(3, group("foodBaconcooked")));
        filled(BREAD, 6015, vanilla("cooked_beef"));
        filled(BAGUETTE, 7010, veggies(3));
        filled(BAGUETTE, 7011, times(7, food(CHEESE)));
        filled(BAGUETTE, 7014, times(6, group("foodBaconcooked")));
        filled(BAGUETTE, 7015, times(2, vanilla("cooked_beef")));
    }

    private void addSnacks() {
        JsonObject stick = ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyWood"));
        shapeless(32_700, 1, "", stick, group("cropPotato"));
        shapeless(32_701, 1, "", stick, vanilla("baked_potato"));
        shapeless(10_010, 1, "", stick, group("foodChum"));
        shapeless(8011, 1, "", part("plateDouble", "Paper"), food(8010));
        shapeless(9011, 1, "", part("foil", "Aluminium"), food(9010));
        shapeless(9021, 1, "", part("foil", "Aluminium"), food(9020));
        if (FoodTags.exists("foodBarbecuesauce")) shapeless(1202, 1, "", group("foodRibcooked"), group("foodBarbecuesauce"));
    }

    /** What sticks does so in pistons and leads as well. Vanilla only knows its own slime. */
    private void addSlime() {
        for (int slime : List.of(STICKY_GOO, SLIMEBALL_OF_BORAX)) {
            String from = "_from_" + GTFood.food(slime).getId().getPath().substring("food/".length());
            ShapedRecipe.add(files, GregTech.id("sticky_piston" + from), new ShapedRecipe("S", "P").with('S', food(slime)).with('P', vanilla("piston"))
                    .makes(ResourceLocation.withDefaultNamespace("sticky_piston"), 1));
            ShapedRecipe.add(files, GregTech.id("lead" + from), new ShapedRecipe(" ~~", " S~", "~  ").with('S', food(slime)).with('~', ShapedRecipe.tag(ResourceLocation.fromNamespaceAndPath("c", "strings")))
                    .makes(ResourceLocation.withDefaultNamespace("lead"), 1));
        }
    }

    private void addCan() {
        ResourceLocation can = GTFood.EMPTY_CAN.getId();
        ShapedRecipe.add(files, can, new ShapedRecipe("fh", "CP").with('C', ShapedRecipe.tag(GTTools.usableAs("small_bending_cylinder").location()))
                .with('P', part("plateCurved", "TinAlloy")).makesExactly(can, 1));
    }

    private void slice(String oreName, int result) {
        slice(oreName, result, 4);
    }

    private void slice(String oreName, int result, int count) {
        slice(group(oreName), result, count);
    }

    private void slice(JsonObject whole, int result, int count) {
        add(result, "", new ShapedRecipe("kX").with('X', whole).makesExactly(GTFood.food(result).getId(), count));
    }

    private void pizza(int result, JsonElement... toppings) {
        shapeless(result, 1, "", with(toppings, food(FLAT_DOUGH_WITH_KETCHUP)));
    }

    /** Works with two halves of a roll and with both of them in one piece. */
    private void filled(Bread bread, int result, JsonElement... filling) {
        shapeless(result, 1, "", with(filling, food(bread.both)));
        shapeless(result, 1, "_from_slices", with(filling, food(bread.slice), food(bread.slice)));
    }

    private void shapeless(int result, int count, String suffix, JsonElement... ingredients) {
        add(result, suffix, ShapedRecipe.shapeless(GTFood.food(result).getId(), count, ingredients));
    }

    private void add(int result, String suffix, JsonObject recipe) {
        ShapedRecipe.add(files, GTFood.food(result).getId().withSuffix(suffix), recipe);
    }

    private static JsonElement[] veggies(int slices) {
        return Stream.of(times(slices, food(CUCUMBER)), times(slices, food(TOMATO)), times(1, food(ONION))).flatMap(Arrays::stream).toArray(JsonElement[]::new);
    }

    private static JsonElement[] with(JsonElement[] ingredients, JsonElement... more) {
        return Stream.concat(Arrays.stream(more), Arrays.stream(ingredients)).toArray(JsonElement[]::new);
    }

    private static JsonElement[] times(int count, JsonElement ingredient) {
        return Collections.nCopies(count, ingredient).toArray(JsonElement[]::new);
    }

    private static JsonObject food(int meta) {
        return ShapedRecipe.item(GTFood.food(meta).getId());
    }

    private static JsonObject vanilla(String item) {
        return ShapedRecipe.item(ResourceLocation.withDefaultNamespace(item));
    }

    private static JsonObject group(String oreName) {
        return ShapedRecipe.tag(FoodTags.tagOf(oreName).orElseThrow());
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static JsonObject rollingPin() {
        return ShapedRecipe.tag(GTTools.usableAs("rolling_pin").location());
    }
}
