package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** What a shredder does. It tears nearly everything apart, and gets more out of crushed ore than a mortar. */
public final class ShredderRecipes {
    private static final String MAP = "gt.recipe.shredder";
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_UNIT = 256;
    private static final long DURATION_PER_SOFT_UNIT = 16;
    private static final Predicate<Material> SOFT = material -> material.hasTag(MaterialTags.GRINDABLE);

    /** The original asks the fixed recipes first, and what an item is made of last. */
    public static final RecipeMap SHREDDER = RecipeMap.of(MAP, List.of(
            ExportedRecipes.of(MAP), new WoodGrinding(false), crushedOre(), leftovers(SOFT.negate(), DURATION_PER_UNIT),
            leftovers(SOFT, DURATION_PER_SOFT_UNIT), new ItemShredding()));

    private ShredderRecipes() {}

    /** The cleaner the ore, the more dust. */
    private static FormRecipes crushedOre() {
        return new FormRecipes(Stream.of(
                shredding("crushed", "dust", "dustTiny", "dustDiv72"),
                shredding("crushedPurified", "dust", "dustSmall"),
                shredding("crushedCentrifuged", "dust", "dustSmall", "dustTiny", "dustDiv72"),
                shredding("crushedTiny", "dustTiny", "dustDiv72"),
                shredding("crushedPurifiedTiny", "dustTiny", "dustDiv72", "dustDiv72"),
                shredding("crushedCentrifugedTiny", "dustTiny", "dustDiv72", "dustDiv72", "dustDiv72")).flatMap(List::stream).toList());
    }

    private static List<FormRecipe> shredding(String ore, String... dusts) {
        return List.of(shredding(ore, SOFT.negate(), DURATION_PER_UNIT, dusts), shredding(ore, SOFT, DURATION_PER_SOFT_UNIT, dusts));
    }

    private static FormRecipe shredding(String ore, Predicate<Material> condition, long durationPerUnit, String... dusts) {
        return new FormRecipe(List.of(Portion.of(ore, 1)), Stream.of(dusts).map(dust -> Portion.of(dust, 1).certain()).toList(),
                OutputMaterial.GROUND, ENERGY_PER_TICK, durationPerUnit,
                material -> condition.test(material) && !material.hasTag(MaterialTags.ANTIMATTER));
    }

    /** Everything made of a single material becomes as much dust as is in it. */
    private static Grinding leftovers(Predicate<Material> condition, long durationPerUnit) {
        return new Grinding.Builder(durationPerUnit).add(condition, MaterialCatalog.get().forms().stream()
                .filter(ShredderRecipes::isOfOneMaterial).map(MaterialForm::name).toArray(String[]::new)).build();
    }

    /** The original leaves wires, cables and pipes to {@link ItemShredding}. */
    private static boolean isOfOneMaterial(MaterialForm form) {
        return form.byproducts().isEmpty() && form.hasTag(MaterialTags.RECYCLABLE_FORM) && !ItemShredding.isUnsuitable(form)
                && Stream.of("cableGt", "wireGt", "pipe").noneMatch(form.name()::startsWith);
    }
}
