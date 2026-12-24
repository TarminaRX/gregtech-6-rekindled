package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Rules that turn one material into another and leave its form alone: an iron rod becomes a magnetic iron rod, and an iron
 * plate a magnetic iron plate. The original calls this "RecipeMapHandlerMaterial".
 */
public final class MaterialSwapRecipes implements RecipeSource {
    /** Dust, ores and containers stay what they are. */
    private static final Set<String> EXCLUDED_FORMS = Set.of("PREFIX.PREFIX_UNUSED", "PREFIX.PLANT_DROP", MaterialTags.CONTAINER_FORM,
            MaterialTags.DUST_BASED_FORM, MaterialTags.ORE_FORM, MaterialTags.ORE_PROCESSING_FORM);
    /**
     * The original does not know what a hot ingot is made of, so a machine never finds a recipe for one. Its list for the
     * recipe viewer has them all the same. It also tries to leave out scrap, but the way it does that has no effect.
     */
    private static final String HOT_INGOT = "ingotHot";

    /** @param duration ticks for one unit of the material */
    private record Swap(Material result, long energyPerTick, long duration) {}

    private final Map<Material, Swap> swaps = new HashMap<>();

    /**
     * @param materials what can be used, each of them in one rule only
     * @param duration  ticks for one unit of a material, such as an ingot
     */
    MaterialSwapRecipes add(Collection<Material> materials, Material result, long energyPerTick, long duration) {
        for (Material material : materials) {
            if (swaps.put(material, new Swap(result, energyPerTick, duration)) != null) {
                throw new IllegalArgumentException("Two rules for " + material.name());
            }
        }
        return this;
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return inputs.stream().filter(stack -> !stack.isEmpty()).findFirst().flatMap(this::swap);
    }

    private Optional<MachineRecipe> swap(ItemStack input) {
        Optional<Content> content = MaterialItemLookup.contentOf(input);
        Swap swap = content.map(Content::material).map(swaps::get).orElse(null);
        if (swap == null || !canKeep(content.get().form())) return Optional.empty();
        MaterialForm form = content.get().form();
        return MaterialItemLookup.find(form, swap.result).map(result -> new MachineRecipe(
                List.of(input.copyWithCount(1)), List.of(new ItemStack(result)), swap.energyPerTick,
                Math.max(1, MaterialUnits.convert(form.amount(), MaterialUnits.UNIT, swap.duration, Rounding.UP))));
    }

    /** Whether an item in this form stays in it when its material changes. The bath has the same rule. */
    static boolean canKeep(MaterialForm form) {
        return form.amount() > 0 && !form.name().equals(HOT_INGOT) && EXCLUDED_FORMS.stream().noneMatch(form::hasTag);
    }
}
