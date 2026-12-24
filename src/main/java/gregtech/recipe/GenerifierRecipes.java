package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Turns special kinds of things into the usual one, such as annealed copper into copper. */
public final class GenerifierRecipes {
    private static final String MAP = "gt.recipe.generifier";
    private static final String SIMPLIFIABLE_FORM = "PREFIX.SIMPLIFIABLE";
    private static final String HOT_INGOT = "ingotHot";

    public static final RecipeMap GENERIFIER = RecipeMap.of(MAP, List.<RecipeSource>of(ExportedRecipes.of(MAP), GenerifierRecipes::simplify));

    private GenerifierRecipes() {}

    /** The same form of the usual material. One unit takes a tick, and everything takes at least that. */
    private static Optional<MachineRecipe> simplify(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.stream().filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
        return MaterialItemLookup.contentOf(input).filter(content -> isSimplifiable(content.form())).flatMap(content -> {
            Material usual = MaterialCatalog.get().material(content.material().resultOf(ProcessingStep.GENERIFYING).material());
            ItemStack output = usual.equals(content.material()) ? ItemStack.EMPTY : MaterialItemLookup.stack(content.form().name(), usual, 1);
            if (output.isEmpty()) return Optional.empty();
            long duration = Math.max(1, MaterialUnits.convert(content.form().amount(), MaterialUnits.UNIT, 1, Rounding.UP));
            return Optional.of(new MachineRecipe(List.of(input.copyWithCount(1)), List.of(output), 0, duration));
        });
    }

    private static boolean isSimplifiable(MaterialForm form) {
        return form.hasTag(SIMPLIFIABLE_FORM) && form.amount() > 0 && !form.name().equals(HOT_INGOT);
    }
}
