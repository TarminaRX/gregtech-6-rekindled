package gregtech.recipe;

import gregtech.material.MaterialForm;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Many {@link FormRecipe}s, of which only those for the form of the input are tried. */
public final class FormRecipes implements RecipeSource {
    private final Map<MaterialForm, List<FormRecipe>> byForm = new HashMap<>();

    public FormRecipes(List<FormRecipe> rules) {
        for (FormRecipe rule : rules) {
            rule.inputs().stream().map(Portion::form).distinct()
                    .forEach(form -> byForm.computeIfAbsent(form, any -> new ArrayList<>()).add(rule));
        }
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return inputs.stream().filter(stack -> !stack.isEmpty()).findFirst()
                .flatMap(first -> rulesFor(first).stream().flatMap(rule -> rule.find(level, inputs).stream()).findFirst());
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return byForm.values().stream().flatMap(List::stream).distinct().flatMap(rule -> rule.examples(level));
    }

    /** Automation may bring the pieces one by one. */
    @Override
    public boolean accepts(Level level, ItemStack input) {
        return rulesFor(input).stream().anyMatch(rule -> rule.accepts(input));
    }

    private List<FormRecipe> rulesFor(ItemStack input) {
        return MaterialItemLookup.contentOf(input).map(Content::form).map(byForm::get).orElse(List.of());
    }
}
