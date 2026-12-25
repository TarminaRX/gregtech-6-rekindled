package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Puts a form of any material into something that holds it, such as an arrow head on a shaft. */
final class PressFilling implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final String EMPTY = "Empty";

    /** What gets filled, such as an empty bullet case. */
    record Holder(String form, String material) {
        private Content content() {
            return new Content(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material));
        }
    }

    /**
     * @param filler  form of what goes in, and how many pieces of it
     * @param result  form of what comes out, of the same material
     * @param holders one of these is used up
     */
    record Rule(String filler, int count, String result, long duration, List<Holder> holders) {}

    private final Map<MaterialForm, List<Rule>> byFiller = new HashMap<>();
    private final Map<Rule, Set<Content>> holders = new HashMap<>();
    private final Set<Content> allHolders = new HashSet<>();

    PressFilling(List<Rule> rules) {
        for (Rule rule : rules) {
            byFiller.computeIfAbsent(MaterialCatalog.get().form(rule.filler), any -> new ArrayList<>()).add(rule);
            holders.put(rule, new HashSet<>(rule.holders.stream().map(Holder::content).toList()));
            allHolders.addAll(holders.get(rule));
        }
    }

    /** Anything else in the third slot does not matter. */
    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        for (ItemStack filler : inputs) {
            Optional<Content> content = MaterialItemLookup.contentOf(filler);
            if (content.isEmpty()) continue;
            for (Rule rule : rulesFor(content.get())) {
                ItemStack result = resultOf(rule, content.get().material());
                if (filler.getCount() < rule.count || result.isEmpty()) continue;
                Optional<ItemStack> holder = inputs.stream().filter(stack ->
                        MaterialItemLookup.contentOf(stack).filter(holders.get(rule)::contains).isPresent()).findFirst();
                if (holder.isEmpty()) continue;
                return Optional.of(new MachineRecipe(
                        List.of(filler.copyWithCount(rule.count), holder.get().copyWithCount(1)),
                        List.of(result), ENERGY_PER_TICK, rule.duration));
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(content -> allHolders.contains(content)
                || rulesFor(content).stream().anyMatch(rule -> !resultOf(rule, content.material()).isEmpty())).isPresent();
    }

    private List<Rule> rulesFor(Content filler) {
        return byFiller.getOrDefault(filler.form(), List.of());
    }

    private static ItemStack resultOf(Rule rule, Material material) {
        boolean isMatter = !material.hasTag(MaterialTags.ANTIMATTER) && !material.hasTag(MaterialTags.INVALID);
        return isMatter && !material.name().equals(EMPTY) ? MaterialItemLookup.stack(rule.result, material, 1) : ItemStack.EMPTY;
    }

    /** Every filler with every holder it fits. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.allItems().flatMap(filler -> MaterialItemLookup.contentOf(filler).stream().flatMap(content ->
                rulesFor(content).stream().flatMap(rule -> {
                    ItemStack result = resultOf(rule, content.material());
                    if (result.isEmpty()) return Stream.empty();
                    return holders.get(rule).stream()
                            .map(holder -> MaterialItemLookup.stack(holder.form().name(), holder.material(), 1))
                            .filter(holder -> !holder.isEmpty())
                            .map(holder -> new MachineRecipe(List.of(filler.copyWithCount(rule.count), holder), List.of(result),
                                    ENERGY_PER_TICK, rule.duration));
                })));
    }
}
