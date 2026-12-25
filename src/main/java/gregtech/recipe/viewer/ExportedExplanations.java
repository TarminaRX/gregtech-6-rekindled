package gregtech.recipe.viewer;

import gregtech.material.ReferenceDataLoader;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeOutput;
import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recipes that NEI showed only to explain something, such as what a tree is made of or what a scanner writes on a stick.
 * They come from the export as they are, names included, because the original wrote them by hand.
 *
 * <p>An entry with an item that the port does not have is left out and counted, by the old name of that item. Items of
 * other mods never come, since the export ran without them.
 */
public final class ExportedExplanations {
    private static final Pattern NAME = Pattern.compile("display:\\{Name:\"([^\"]+)\"");

    /** @param skipped how many entries were left out, by the old name of the first missing item */
    public record Loaded(List<MachineRecipe> recipes, Map<String, Integer> skipped) {}

    private ExportedExplanations() {}

    /** @param map full name in the original, whose file has to be in the jar */
    public static Loaded of(String map) {
        List<MachineRecipe> recipes = new ArrayList<>();
        Map<String, Integer> skipped = new TreeMap<>();
        ReferenceDataLoader.readEach("recipes/" + map + ".json.gz", "recipes", ExportedRecipe.class, exported -> {
            if (!exported.fake()) return;
            Optional<String> missing = firstMissing(exported);
            if (missing.isPresent()) skipped.merge(missing.get(), 1, Integer::sum);
            else recipes.add(convert(exported));
        });
        return new Loaded(List.copyOf(recipes), Map.copyOf(skipped));
    }

    private static Optional<String> firstMissing(ExportedRecipe recipe) {
        for (List<ExportedRecipe.Stack> stacks : List.of(recipe.inputs(), recipe.outputs())) {
            for (ExportedRecipe.Stack stack : stacks) if (stack != null && ExportedRecipes.itemsFor(stack).isEmpty()) return Optional.of(stack.item() + ":" + stack.meta());
        }
        return Optional.empty();
    }

    /** Empty places are left out, as NEI left them empty. A stack of none stays in the machine. */
    private static MachineRecipe convert(ExportedRecipe recipe) {
        List<RecipeInput> inputs = new ArrayList<>();
        for (ExportedRecipe.Stack input : recipe.inputs()) {
            if (input == null) continue;
            ItemStack stack = stackOf(input, Math.max(1, input.count()));
            inputs.add(input.count() == 0 ? RecipeInput.kept(stack) : RecipeInput.used(stack));
        }
        List<RecipeOutput> outputs = new ArrayList<>();
        for (int i = 0; i < recipe.outputs().size(); i++) {
            ExportedRecipe.Stack output = recipe.outputs().get(i);
            if (output != null) outputs.add(new RecipeOutput(stackOf(output, Math.max(1, output.count())), chance(recipe, i)));
        }
        return new MachineRecipe(inputs, outputs, fluids(recipe.fluidInputs()), fluids(recipe.fluidOutputs()), recipe.eut(), recipe.duration());
    }

    private static int chance(ExportedRecipe recipe, int output) {
        return output < recipe.chances().size() && recipe.chances().get(output) > 0 ? recipe.chances().get(output) : RecipeOutput.CERTAIN;
    }

    private static ItemStack stackOf(ExportedRecipe.Stack exported, int count) {
        Collection<Item> items = ExportedRecipes.itemsFor(exported);
        ItemStack stack = new ItemStack(items.iterator().next(), count);
        if (exported.nbt() != null) {
            Matcher name = NAME.matcher(exported.nbt());
            if (name.find()) stack.set(DataComponents.CUSTOM_NAME, Component.literal(name.group(1)));
        }
        return stack;
    }

    private static List<FluidStack> fluids(List<ExportedRecipe.Fluid> fluids) {
        return fluids.stream().map(fluid -> new FluidStack(GTFluids.get(fluid.fluid()), fluid.amount())).toList();
    }
}
