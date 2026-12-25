package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTBottles;
import gregtech.registry.GTExplosives;
import gregtech.registry.GTSmallTanks;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoodenBuckets;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Creates the recipes of bottles, wooden buckets, small containers, nozzles and boomsticks. */
final class DrinkCrafting {
    private static final int BOTTLES_PER_BUCKET = 4;
    /** Bottles by their number, and the kind of wooden bucket that fills four of them. */
    private static final Map<Integer, Integer> BUCKETS = Map.of(1003, 17, 1100, 2, 1200, 14, 1300, 8, 3500, 12, 3700, 13, 32_760, 18, 32_764, 10, 32_766, 15);
    private static final int MILK = 1100;
    private static final int JUICE = 2400;
    /** Everything that counts as juice, but not smoothies, wine or sauce. */
    private static final List<Integer> JUICES = List.of(100, 103, 109, 110, 200, 204, 300, 400, 900, 1400, 1500, 2000, 2100, 2300, 2400, 2500, 2600, 2700,
            2800, 2900, 3000, 3100, 3200, 3300, 3400, 3800, 3900, 4000, 4100, 4200, 4300, 4400, 4500, 4600, 4700, 4800, 4900, 5000, 5100, 5200, 5300, 5400,
            5500, 5600, 5700);
    private static final int MERCURY = 32_765;
    private static final int TAR = 32_762;
    private static final String MERCURY_MATERIAL = "Mercury";
    private static final List<String> HOOPS = List.of(MaterialGroup.COPPER.originalName(), "Tin", "Zinc", "Lead", "Bismuth", "Brass", "Bronze", "BismuthBronze", "Gold");
    private static final List<String> PLASTICS = List.of("Teflon", "PVC", "Bakelite", "HardPlastic", "Plastic");
    private static final List<String> SAND = List.of("SiliconDioxide", "Glass", "Flint", "Sand", "RedSand", "WhiteEndSand", "BlackEndSand", "NetherQuartz",
            "CertusQuartz", "ChargedCertusQuartz", "QuartzBlack", "Fluix", "SunnyQuartz", "LavenderQuartz", "RedQuartz", "BlazeQuartz", "SmokeyQuartz",
            "ManaQuartz", "ElvenQuartz", "MilkyQuartz", "VoidQuartz", "Quartzite");
    /** Cap nozzles by the number of the nozzle that they are made of. The one of carbide takes one of tungsten, as in the original. */
    private static final Map<Integer, Integer> NOZZLE_IN_CAP = Map.of(32_059, 32_747, 32_058, 32_746, 32_060, 32_748, 32_061, 32_749, 32_082, 32_749, 32_062, 32_750);
    private static final int CUP = 32_739;
    private static final int SMELTING_TICKS = 200;
    private static final int PLASTIC_NOZZLE = 32_747;

    private DrinkCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        BUCKETS.forEach((bottle, bucket) -> addPouring(files, bottle, bucket));
        ResourceLocation juice = GTBottles.byId().get(JUICE).getId();
        JsonArray juices = new JsonArray();
        JUICES.forEach(id -> juices.add(ShapedRecipe.item(GTBottles.byId().get(id).getId())));
        ShapedRecipe.add(files, juice.withSuffix("_from_other"), ShapedRecipe.shapeless(juice, 1, juices, glass()));
        ResourceLocation tar = GTBottles.byId().get(TAR).getId();
        ShapedRecipe.add(files, tar.withSuffix("_from_other"), ShapedRecipe.shapeless(tar, 1, ShapedRecipe.item(tar), glass()));
        addMercury(files);
        for (int metal = 0; metal < HOOPS.size(); metal++) {
            ResourceLocation bucket = GregTech.id("wooden_bucket/" + GTWoodenBuckets.METALS.get(metal) + "/empty");
            ShapedRecipe.add(files, bucket, new ShapedRecipe("WPW", " Wh").with('W', ShapedRecipe.tag(WoodData.ANY_PLANKS))
                    .with('P', part("plate", HOOPS.get(metal))).makes(bucket, 1));
        }
        addClay(files);
        addContainers(files);
        addNozzles(files);
        addBoomstick(files);
    }

    private static JsonObject glass() {
        return ShapedRecipe.item(ResourceLocation.withDefaultNamespace("glass_bottle"));
    }

    private static ResourceLocation bottle(int id) {
        return switch (id) {
            case 32_766 -> GTWoods.GLUE_BOTTLE.getId();
            case MERCURY -> GTTanks.MERCURY_BOTTLE.getId();
            default -> GTBottles.byId().get(id).getId();
        };
    }

    /** One bucket is enough for up to four bottles. What does not fit is lost. */
    private static void addPouring(Map<ResourceLocation, String> files, int bottle, int bucket) {
        JsonArray buckets = new JsonArray();
        if (bottle == MILK) buckets.add(ShapedRecipe.item(ResourceLocation.withDefaultNamespace("milk_bucket")));
        GTWoodenBuckets.byId().forEach((id, item) -> {
            if (id % GTWoodenBuckets.VARIANTS == bucket) buckets.add(ShapedRecipe.item(item.getId()));
        });
        ResourceLocation result = bottle(bottle);
        for (int count = 1; count <= BOTTLES_PER_BUCKET; count++) {
            List<JsonElement> ingredients = new ArrayList<>(List.of(buckets));
            ingredients.addAll(Collections.nCopies(count, glass()));
            ShapedRecipe.add(files, result.withSuffix("_from_bucket_" + count), ShapedRecipe.shapeless(result, count, ingredients.toArray(JsonElement[]::new)));
        }
    }

    private static void addMercury(Map<ResourceLocation, String> files) {
        ResourceLocation mercury = GTTanks.MERCURY_BOTTLE.getId();
        JsonArray whole = new JsonArray();
        for (String form : List.of("oreRaw", "plate", "ingot", "dust")) {
            ShapedRecipe.materialItem(MaterialCatalog.get().form(form), MaterialCatalog.get().material(MERCURY_MATERIAL)).ifPresent(whole::add);
        }
        whole.add(ShapedRecipe.item(mercury));
        ShapedRecipe.add(files, mercury.withSuffix("_from_whole"), ShapedRecipe.shapeless(mercury, 1, whole, glass()));
        JsonObject chunk = part("chunkGt", MERCURY_MATERIAL);
        JsonObject billet = part("billet", MERCURY_MATERIAL);
        JsonObject nugget = part("nugget", MERCURY_MATERIAL);
        ShapedRecipe.add(files, mercury.withSuffix("_from_chunks"), ShapedRecipe.shapeless(mercury, 1, chunk, chunk, chunk, chunk, glass()));
        ShapedRecipe.add(files, mercury.withSuffix("_from_billet"), ShapedRecipe.shapeless(mercury, 1, billet, nugget, nugget, nugget, glass()));
        ShapedRecipe.add(files, mercury.withSuffix("_from_billets"), ShapedRecipe.shapeless(mercury, 2, billet, billet, billet, glass(), glass()));
    }

    private static void addClay(Map<ResourceLocation, String> files) {
        CrucibleData.addClayPart(files, GTSmallTanks.CLAY_JUG, "jug/ceramic", "kCR", "C C", "CCC");
        ResourceLocation cup = GTSmallTanks.CLAY_CUP.getId();
        ShapedRecipe.add(files, cup, new ShapedRecipe("kPR").with('P', part("dust", "Porcelain"))
                .with('R', ShapedRecipe.tag(GTTools.usableAs("rolling_pin").location())).makes(cup, 1));
        // As long as it is soft, all of it can be used again.
        MaterialItemLookup.find(MaterialCatalog.get().form("dust"), MaterialCatalog.get().material("Porcelain")).map(BuiltInRegistries.ITEM::getKey).ifPresent(
                dust -> ShapedRecipe.add(files, dust.withSuffix("_from_clay_cup"), ShapedRecipe.shapeless(dust, 1, ShapedRecipe.item(cup))));
        JsonObject result = new JsonObject();
        result.addProperty("id", GTSmallTanks.byId().get(CUP).getId().toString());
        result.addProperty("count", 1);
        JsonObject firing = new JsonObject();
        firing.addProperty("type", "minecraft:smelting");
        firing.add("ingredient", ShapedRecipe.item(cup));
        firing.add("result", result);
        firing.addProperty("experience", 0);
        firing.addProperty("cookingtime", SMELTING_TICKS);
        ShapedRecipe.add(files, cup.withPrefix("smelting/"), firing);
    }

    private static void addContainers(Map<ResourceLocation, String> files) {
        GTSmallTanks.containers().forEach(container -> {
            String material = container.get().definition().parameters().getString("gt.material");
            ResourceLocation id = container.getId();
            switch (container.get().kind()) {
                case THERMOS -> ShapedRecipe.add(files, id, new ShapedRecipe("hPw", "PAP", "SBS").with('A', part("pipeMedium", material))
                        .with('B', part("pipeLarge", material)).with('S', part("foil", "Silver")).with('P', anyOf("plateCurved", PLASTICS)).makes(id, 1));
                case GAS_CYLINDER -> ShapedRecipe.add(files, id, new ShapedRecipe("RCR", "BCh", "TPd").with('P', part("plate", material))
                        .with('C', part("plateCurved", material)).with('R', part("ring", material)).with('B', part("round", material))
                        .with('T', part("screw", material)).makes(id, 1));
                case CUP, JUG -> {} // Those are fired from clay.
            }
        });
    }

    private static void addNozzles(Map<ResourceLocation, String> files) {
        GTSmallTanks.nozzles().forEach(nozzle -> {
            int number = nozzle.get().definition().id();
            String material = nozzle.get().definition().parameters().getString("gt.material");
            boolean isTough = !List.of("Plastic", MaterialGroup.STEEL.originalName(), "StainlessSteel").contains(material);
            JsonObject ring = part("ring", isTough ? material : MaterialGroup.RUBBER.originalName());
            ShapedRecipe recipe;
            if (nozzle.get().isCap()) {
                recipe = new ShapedRecipe("Rw", "BT", "Nd").with('B', part("round", material)).with('T', part("screw", material))
                        .with('N', ShapedRecipe.item(GTSmallTanks.byId().get(NOZZLE_IN_CAP.get(number)).getId()));
            } else {
                recipe = (number == PLASTIC_NOZZLE ? new ShapedRecipe("  s", "PRP", "x  ")
                        : new ShapedRecipe("  h", "PRP", "Z  ").with('Z', ShapedRecipe.tag(GTTools.usableAs("small_bending_cylinder").location())))
                        .with('P', part("plateCurved", material));
            }
            ShapedRecipe.add(files, nozzle.getId(), recipe.with('R', ring).makes(nozzle.getId(), 1));
        });
    }

    private static void addBoomstick(Map<ResourceLocation, String> files) {
        ResourceLocation stick = GTExplosives.BOOMSTICK.getId();
        JsonArray strings = new JsonArray();
        strings.add(ShapedRecipe.tag(Tags.Items.STRINGS.location()));
        strings.add(ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("plantGtFiber"))));
        ShapedRecipe.add(files, stick, new ShapedRecipe(" S ", "PGP", "DGD").with('S', strings)
                .with('P', ShapedRecipe.item(ResourceLocation.withDefaultNamespace("paper")))
                .with('G', ShapedRecipe.item(ResourceLocation.withDefaultNamespace("gunpowder")))
                .with('D', anyOf("dust", SAND)).makes(stick, 1));
    }

    private static JsonArray anyOf(String form, List<String> materials) {
        JsonArray all = new JsonArray();
        materials.forEach(material -> ShapedRecipe.materialItem(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)).ifPresent(all::add));
        return all;
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
