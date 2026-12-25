package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTGround;
import gregtech.registry.GTPaper;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.List;
import java.util.function.Predicate;

/**
 * What a mortar grinds: small or brittle pieces of most materials, and some everyday items.
 *
 * <p>Items that are younger than Minecraft 1.7.10 have no recipe.
 */
public final class MortarRecipes {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_UNIT = 16;

    private static final Predicate<Material> GRINDABLE = material -> material.hasTag(MaterialTags.GRINDABLE);
    /** Brittle or soft enough to be ground even as a larger piece. */
    private static final Predicate<Material> WEAK = GRINDABLE.and(material ->
            material.hasTag(MaterialTags.BRITTLE) || material.hasTag(MaterialTags.FOOD));
    private static final Predicate<Material> WEAK_OR_WOODEN =
            WEAK.or(GRINDABLE.and(material -> material.hasTag(MaterialTags.WOOD)));

    /** Rods of these fall apart into more dust than they contain. */
    private static final List<String> BLAZES = List.of("Blaze", "Blizz", "Basalz", "Blitz", "Breeze");

    private static final FixedRecipes FIXED = createFixedRecipes();

    private static final Grinding GRINDING = new Grinding.Builder(DURATION_PER_UNIT)
            .add(material -> true, "rockGt")
            .add(GRINDABLE, "crushedPurified", "crushedPurifiedTiny", "crushedCentrifuged", "crushedCentrifugedTiny",
                    "cleanGravel", "dirtyGravel", "crystalline", "reduced", "crystal", "clump",
                    "scrapGt", "billet", "chunkGt", "nugget", "plateTiny", "plateGemTiny", "round", "screw", "bolt",
                    "wireFine", "toolHeadArrow", "toolHeadRawArrow", "gemChipped")
            .add(hasNoItemIn("gemChipped"), "gemFlawed")
            .add(hasNoItemIn("gemFlawed"), "gem")
            .add(hasNoItemIn("gem"), "gemFlawless")
            .add(hasNoItemIn("gemFlawless"), "gemExquisite")
            .add(hasNoItemIn("gemExquisite"), "gemLegendary")
            .add(WEAK_OR_WOODEN, "stick", "stickLong", "ingot", "plate", "plateGem")
            .build();

    /** The original asks the fixed recipes first. Those from the export are what becomes remains of plants, and anything that did not exist before. Bees come first, because their genes do not matter. */
    public static final RecipeMap MORTAR = RecipeMap.of("gt.recipe.mortar",
            List.of(FIXED, new BeeGrinding(), new WoodGrinding(true), ExportedRecipes.of("gt.recipe.mortar"), GRINDING));

    private MortarRecipes() {}

    /** Creates all recipes, so that a mistake in them stops the game right away and not when somebody uses a mortar. */
    public static void loadAtStartup(FMLCommonSetupEvent event) {
        GregTech.LOGGER.debug("Mortar recipes for {} items that follow no rule", FIXED.size());
    }

    /** Hard gems have to be broken into the next smaller size first, unless that does not exist. */
    private static Predicate<Material> hasNoItemIn(String smallerForm) {
        return WEAK.or(GRINDABLE.and(material -> MaterialItemLookup.stack(smallerForm, material, 1).isEmpty()));
    }

    private static FixedRecipes createFixedRecipes() {
        FixedRecipes.Builder recipes = new FixedRecipes.Builder(ENERGY_PER_TICK);
        for (String blaze : BLAZES) {
            recipes.add(material("stick", blaze, 1).getItem(), material("dustTiny", blaze, 3), 32);
            recipes.add(material("stickLong", blaze, 1).getItem(), material("dustTiny", blaze, 6), 64);
        }
        grind(recipes, 32, material("dust", "Glass", 9), Items.GLASS);
        grind(recipes, 32, material("dust", "Glass", 1), Items.GLASS_PANE);
        for (DyeColor color : DyeColor.values()) {
            grind(recipes, 32, material("dust", "Glass", 9), dyed(color, "stained_glass"));
            grind(recipes, 32, material("dust", "Glass", 1), dyed(color, "stained_glass_pane"));
        }
        grind(recipes, 32, new ItemStack(Items.FLINT), Items.GRAVEL);
        grind(recipes, 16, material("dust", "Flint", 1), Items.FLINT);
        grind(recipes, 64, material("dust", "Clay", 4), Items.CLAY);
        grind(recipes, 16, material("dust", "Clay", 1), Items.CLAY_BALL);
        GTGround.balls().forEach((ground, ball) -> {
            if (ground.kind() != GTGround.Kind.CLAY) return;
            grind(recipes, 64, material("dust", ball.material(), 4), ground.asItem());
            grind(recipes, 16, material("dust", ball.material(), 1), ball.asItem());
        });

        grind(recipes, 16, material("dust", "Bone", 2), Items.BONE);
        grind(recipes, 16, material("dust", "Bone", 9), Items.SKELETON_SKULL, Items.WITHER_SKELETON_SKULL);
        grind(recipes, 16, material("dust", "MeatRotten", 1), Items.ROTTEN_FLESH);
        grind(recipes, 16, material("dust", "MeatRaw", 2), Items.BEEF, Items.PORKCHOP, Items.CHICKEN);
        grind(recipes, 16, material("dust", "FishRaw", 2), Items.COD, Items.SALMON, Items.TROPICAL_FISH);
        grind(recipes, 16, material("dust", "FishRaw", 1), Items.PUFFERFISH);

        grind(recipes, 16, material("dust", "Paper", 3),
                Items.BOOK, Items.WRITABLE_BOOK, Items.WRITTEN_BOOK, Items.ENCHANTED_BOOK, Items.ENCHANTING_TABLE);
        grind(recipes, 16, material("dust", "Paper", 8), Items.MAP, Items.FILLED_MAP);
        GTPaper.byId().values().forEach(paper -> grind(recipes, 16, material("dust", "Paper", paper.sheets()), paper.asItem()));
        grind(recipes, 16, material("dust", "Paper", 9), Items.BOOKSHELF);

        recipes.add(Items.POTATO, new RecipeOutput(material("dustSmall", "Potato", 4), 4000), 16);
        recipes.add(Items.COCOA_BEANS, new RecipeOutput(material("dustSmall", "Cocoa", 4), 4000), 16);
        recipes.add(material("plantGtBlossom", "Tea", 1).getItem(),
                new RecipeOutput(material("dustTiny", "Tea", 2), 4500), 16);
        IndicatorPlants.addGrinding(recipes);
        return recipes.build();
    }

    private static void grind(FixedRecipes.Builder recipes, long duration, ItemStack result, Item... inputs) {
        for (Item input : inputs) recipes.add(input, result, duration);
    }

    private static Item dyed(DyeColor color, String name) {
        ResourceLocation id = ResourceLocation.withDefaultNamespace(color.getName() + "_" + name);
        return BuiltInRegistries.ITEM.getOptional(id).orElseThrow();
    }

    /** An item that has to exist. */
    private static ItemStack material(String form, String material, int count) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        if (stack.isEmpty()) throw new IllegalStateException("There is no " + form + " of " + material);
        return stack;
    }
}
