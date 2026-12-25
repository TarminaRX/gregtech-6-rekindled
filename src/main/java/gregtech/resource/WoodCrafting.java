package gregtech.resource;

import gregtech.GregTech;
import gregtech.registry.GTWoods;
import gregtech.registry.GTWoods.Beam;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the recipes that turn wood without a tree of ours into planks and parts. */
final class WoodCrafting {
    /** The trees that existed in 1.7.10, by the name of their material. */
    private static final Map<String, String> VANILLA_TREES = Map.of(
            "Oak", "oak", "Spruce", "spruce", "Birch", "birch",
            "Junglewood", "jungle", "Acacia", "acacia", "DarkOak", "dark_oak");

    private WoodCrafting() {}

    /** Parts that tools and machines are made of, from the wood of vanilla. */
    static void addTo(Map<ResourceLocation, String> files) {
        VANILLA_TREES.forEach((material, tree) -> {
            PlankCrafting planks = planksOf(files, material, tree);
            planks.addParts();
            planks.addStick(material);
            planks.addRollingPins();
            planks.addSticksFrom(vanilla(tree + "_log"), "log", 2);
        });
    }

    /** Everything else from it. What a log gives without a saw is in {@code data/minecraft/recipe}, because it replaces a recipe. */
    private static void addRestOfVanilla(Map<ResourceLocation, String> files) {
        VANILLA_TREES.forEach((material, tree) -> {
            PlankCrafting planks = planksOf(files, material, tree);
            planks.addSlabsAndToolHeads(vanilla(tree + "_stairs"));
            planks.addSawnPlanks(vanilla(tree + "_log"), "log", 4);
            ShapedRecipe.add(files, GregTech.id(tree + "_slab_from_stairs"),
                    new ShapedRecipe("vX").with('X', ShapedRecipe.item(vanilla(tree + "_stairs"))).makes(vanilla(tree + "_slab"), 1));
        });
    }

    private static PlankCrafting planksOf(Map<ResourceLocation, String> files, String material, String tree) {
        return new PlankCrafting(files, tree, vanilla(tree + "_planks"), vanilla(tree + "_slab"), material);
    }

    /** Our own wood, as far as {@link TreeCrafting} does not have it. */
    static void addOwnTo(Map<ResourceLocation, String> files) {
        addRestOfVanilla(files);
        GTWoods.planks().forEach(planks -> PlankCrafting.of(files, planks).addAll(TreeCrafting.OAK_STAIRS, planks.stick()));
        GTWoods.fireproofTrees().forEach(tree -> TreeCrafting.addWood(files, PlankCrafting.of(files, tree.planks()),
                tree.log().getId(), tree.bark().getId(), tree.beam().getId()));
        GTWoods.deadLogs().forEach(log -> GTWoods.planks().stream()
                .filter(planks -> planks.name().equals(log.wood().getSerializedName()) && planks.isFireproof() == log.isFireproof())
                .forEach(planks -> PlankCrafting.of(files, planks).addPlanksFrom(log.block().getId(), "log", 1, 2)));
        GTWoods.beams().stream().filter(beam -> beam.planks() != null).forEach(beam -> addBeam(files, beam));
    }

    private static void addBeam(Map<ResourceLocation, String> files, Beam beam) {
        ResourceLocation id = beam.block().getId();
        String from = id.getPath().replace('/', '_');
        ResourceLocation recipe = GregTech.id(beam.planks().getPath() + "_from_" + from);
        ShapedRecipe.add(files, recipe, ShapedRecipe.shapeless(beam.planks(), beam.planksByHand(), ShapedRecipe.item(id)));
        ShapedRecipe.add(files, recipe.withSuffix("_with_saw"),
                new ShapedRecipe("s", "X").with('X', ShapedRecipe.item(id)).makes(beam.planks(), beam.planksBySaw()));
        PlankCrafting.addSticksFrom(files, id, from, beam.stickMaterial(), beam.sticks());
    }

    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }
}
