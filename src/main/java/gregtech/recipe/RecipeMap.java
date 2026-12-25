package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * All recipes of one kind of machine. Sources are asked in order and the first match wins.
 *
 * @param settings the number of slots and tanks, and what the screen looks like
 */
public record RecipeMap(RecipeMapSettings settings, List<RecipeSource> sources) {
    /** By the original's name. The first one made with that name counts. */
    private static final Map<String, RecipeMap> ALL = new ConcurrentHashMap<>();

    public RecipeMap {
        sources = List.copyOf(sources);
    }

    /** @param name full name in the original, such as {@code gt.recipe.anvil} */
    public static RecipeMap of(String name, List<? extends RecipeSource> sources) {
        RecipeMap map = new RecipeMap(RecipeMapSettings.of(name), List.copyOf(sources));
        ALL.putIfAbsent(name, map);
        return map;
    }

    /** Every map made so far, which is all of them once the blocks that use them are registered. */
    public static Collection<RecipeMap> all() {
        return ALL.values();
    }

    /** @param name full name in the original */
    public static Optional<RecipeMap> named(String name) {
        return Optional.ofNullable(ALL.get(name));
    }

    /** Has to be called once at startup, so that mistakes stop the game right away and not when somebody uses a machine. */
    public void prepare() {
        sources.forEach(RecipeSource::prepare);
    }

    /** The last part of the original's name, such as {@code anvil}. */
    public String name() {
        return settings.name().substring(settings.name().indexOf(".recipe.") + ".recipe.".length());
    }

    /**
     * For blocks that are used by hand. They count empty slots as well, because the original has an item that stands for
     * an empty slot on an anvil.
     */
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return search(level, new MachineInputs(inputs, List.of()));
    }

    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return settings.areTooFew(inputs) ? Optional.empty() : search(level, inputs);
    }

    /** What a machine does with these inputs. It can depend on what it did before. */
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs, RecipeMemory memory) {
        if (settings.areTooFew(inputs)) return Optional.empty();
        return sources.stream().flatMap(source -> source.find(level, inputs, memory).stream()).findFirst();
    }

    private Optional<MachineRecipe> search(Level level, MachineInputs inputs) {
        return sources.stream().flatMap(source -> source.find(level, inputs).stream()).findFirst();
    }

    /**
     * All recipes that these inputs are enough for, starting with the one {@link #find} returns. They come from a single
     * source: in the original, a rule is only asked if nothing before it had an answer.
     */
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        if (settings.areTooFew(inputs)) return List.of();
        return sources.stream().map(source -> source.findAll(level, inputs)).filter(found -> !found.isEmpty())
                .findFirst().orElse(List.of());
    }

    /** Whether an item is part of any recipe. */
    public boolean accepts(Level level, ItemStack input) {
        return sources.stream().anyMatch(source -> source.accepts(level, input));
    }

    /** Whether automation may insert an item into a machine with these things in it. */
    public boolean accepts(Level level, ItemStack input, MachineInputs present) {
        return sources.stream().anyMatch(source -> source.accepts(level, input, present));
    }

    /** See {@link RecipeSource#needsPlan}. */
    public boolean needsPlan() {
        return sources.stream().anyMatch(RecipeSource::needsPlan);
    }

    public boolean isPlan(ItemStack stack) {
        return sources.stream().anyMatch(source -> source.isPlan(stack));
    }

    /** Whether a fluid is part of any recipe. */
    public boolean accepts(Level level, FluidStack input) {
        return sources.stream().anyMatch(source -> source.accepts(level, input));
    }

    /**
     * What a recipe viewer shows, source by source. See {@link RecipeSource#examples}.
     *
     * <p>A recipe that an earlier source would answer for with the same ingredients never happens, and is left out.
     */
    public Stream<MachineRecipe> examples(Level level) {
        return IntStream.range(0, sources.size()).boxed().flatMap(number -> {
            Stream<MachineRecipe> own = sources.get(number).examples(level);
            List<RecipeSource> earlier = sources.subList(0, number);
            return earlier.isEmpty() ? own : own.filter(recipe -> isFirst(level, earlier, RecipeExamples.inputsOf(recipe)));
        });
    }

    private static boolean isFirst(Level level, List<RecipeSource> earlier, MachineInputs inputs) {
        for (RecipeSource source : earlier) {
            try {
                if (source.find(level, inputs).isPresent()) return false;
            } catch (RuntimeException e) {
                // A source that cannot handle these inputs has no answer for them either.
            }
        }
        return true;
    }
}
