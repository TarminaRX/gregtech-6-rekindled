package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTHandwork;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Creates the recipes of the blocks for work by hand, and of the clay that a juicer is made of. */
final class HandworkCrafting {
    private static final String IRON = "AnyIronOrSteel";
    private static final String STAINLESS_STEEL = "StainlessSteel";
    private static final int CLAY_IN_JUICER = 4;
    private static final int BRICK_SLAB = 4;

    private static final String PLANKS = "gregtech:gt.block.planks";
    private static final int KINDS_OF_PLANKS = 16;
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    private static final List<Integer> BOTTLES_OF_GLUE = List.of(2200, 2201, 2202, 32762, 32766);
    private static final int WOODEN_BUCKET_OF_GLUE = 2015;
    private static final int BUCKET_VARIANTS = 100;
    private static final int BUCKET_WOODS = 9;

    private HandworkCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        add(files, GTHandwork.COINAGE_MOLD, new ShapedRecipe("yhf", "PPP", "III").with('P', part("plateDouble", IRON)).with('I', part("ingot", IRON)));
        add(files, GTHandwork.SIFTING_TABLE, new ShapedRecipe("TdT", "WxW", "SPS").with('P', part("plateDouble", IRON))
                .with('S', part("stickLong", IRON)).with('T', part("screw", IRON)).with('W', part("wireFine", IRON)));
        add(files, GTHandwork.GRINDSTONE, new ShapedRecipe("SAS", "SwS", "PPP").with('P', part("plateDouble", IRON))
                .with('S', part("stickLong", IRON)).with('A', part("stick", IRON)));
        add(files, GTHandwork.DUST_FUNNEL, new ShapedRecipe("hws", "PHP", "SPS").with('P', part("plate", IRON))
                .with('S', part("stick", IRON)).with('H', item(Items.HOPPER)));
        // Bowls are made of clay, and all others here. Any of them can be put on a table.
        GTHandwork.vessels().forEach(vessel -> {
            ShapedRecipe recipe = vessel.get().isTable() ? onTable(vessel.getId()) : switch (vessel.get().kind()) {
                case BOWL -> null;
                case POT -> new ShapedRecipe(" f ", "PhP", "PPP").with('P', part("plate", STAINLESS_STEEL));
                case WOODEN_POT -> new ShapedRecipe("sGh", "PLP", "PPP").with('P', anyPlanks()).with('L', part("stickLong", "Lead")).with('G', glue());
            };
            if (recipe != null) add(files, vessel, recipe);
        });

        ResourceLocation clay = GTHandwork.CLAY_JUICER.getId();
        ShapedRecipe.add(files, clay, new ShapedRecipe("kCR", "CCC").with('C', ShapedRecipe.tag(GregTech.id("clay_balls")))
                .with('R', ShapedRecipe.tag(GTTools.usableAs("rolling_pin").location())).makesExactly(clay, 1));
        ShapedRecipe.add(files, GregTech.id("clay_ball_from_clay_juicer"),
                ShapedRecipe.shapeless(BuiltInRegistries.ITEM.getKey(Items.CLAY_BALL), CLAY_IN_JUICER, ShapedRecipe.item(clay)));
    }

    private static void add(Map<ResourceLocation, String> files, DeferredHolder<?, ?> block, ShapedRecipe recipe) {
        ShapedRecipe.add(files, block.getId(), recipe.makesExactly(block.getId(), 1));
    }

    private static ShapedRecipe onTable(ResourceLocation table) {
        ResourceLocation vessel = table.withPath(path -> path.substring(0, path.length() - "_table".length()));
        return new ShapedRecipe("M", "S").with('M', ShapedRecipe.item(vessel)).with('S', item(OldItems.find("minecraft:stone_slab", BRICK_SLAB).iterator().next()));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }

    /** Those of vanilla, also newer ones, and all of the original that exist already. */
    private static JsonElement anyPlanks() {
        JsonArray planks = new JsonArray();
        planks.add(ShapedRecipe.tag(ItemTags.PLANKS.location()));
        Set<Item> own = new LinkedHashSet<>();
        for (String fireproof : List.of("", ".fireproof")) {
            for (int kind = 0; kind < KINDS_OF_PLANKS; kind++) own.addAll(OldItems.find(PLANKS + fireproof, kind));
            own.addAll(OldItems.find(PLANKS + "2" + fireproof, 0));
        }
        own.forEach(plank -> planks.add(item(plank)));
        return planks;
    }

    /** Bottles and wooden buckets of it, as far as they exist. */
    private static JsonElement glue() {
        JsonArray glue = new JsonArray();
        for (int wood = 0; wood < BUCKET_WOODS; wood++) {
            OldItems.find(OldItems.SMALL_THINGS, WOODEN_BUCKET_OF_GLUE + wood * BUCKET_VARIANTS).forEach(bucket -> glue.add(item(bucket)));
        }
        BOTTLES_OF_GLUE.forEach(bottle -> OldItems.find(BOTTLES, bottle).forEach(found -> glue.add(item(found))));
        return glue;
    }
}
