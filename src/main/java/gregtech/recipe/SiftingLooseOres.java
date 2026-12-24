package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ProcessingStep;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static gregtech.material.MaterialUnits.UNIT;

/** Ores in sand and gravel need no crushing. Sifting purifies them right away, with some luck for what else is in them. */
final class SiftingLooseOres implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 256;
    private static final int MAXIMUM_COUNT = 64;
    private static final int[] BYPRODUCT_CHANCES = {1500, 1000, 500};
    /** It is centrifuged for its oil instead. */
    private static final String OIL_SAND = "OilSand";

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack ore = inputs.getFirst();
        return MaterialItemLookup.contentOf(ore)
                .filter(content -> content.form().hasTag(MaterialTags.DUST_ORE_FORM))
                .filter(content -> !content.material().name().equals(OIL_SAND))
                .flatMap(content -> sift(ore, content));
    }

    private static Optional<MachineRecipe> sift(ItemStack ore, Content content) {
        Material material = MaterialCatalog.get().material(
                content.material().resultOf(ProcessingStep.CRUSHING).material());
        int richness = content.form().hasTag(MaterialTags.DENSE_ORE_FORM) ? 2 : 1;
        int count = Math.clamp((long) material.oreMultiplier() * content.material().oreProcessingMultiplier() * richness,
                1, MAXIMUM_COUNT);
        ItemStack purified = MaterialItemLookup.stack("crushedPurified", material, count);
        List<RecipeOutput> outputs = new ArrayList<>();
        // Silicon has none. As in the original, only the rest comes out.
        if (!purified.isEmpty()) outputs.addAll(List.of(RecipeOutput.certain(purified), RecipeOutput.certain(purified)));
        List<ItemStack> byproducts = byproductsOf(material);
        for (int i = 0; i < BYPRODUCT_CHANCES.length && !byproducts.isEmpty(); i++) {
            // If there are fewer, the last one comes several times.
            ItemStack byproduct = byproducts.get(Math.min(i, byproducts.size() - 1));
            outputs.add(new RecipeOutput(byproduct.copyWithCount(count), BYPRODUCT_CHANCES[i]));
        }
        if (outputs.isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(ore.copyWithCount(1)), outputs, List.of(), ENERGY_PER_TICK, DURATION));
    }

    /** A ninth of a unit of everything else in the ore, or of the ore itself if it is pure. */
    private static List<ItemStack> byproductsOf(Material material) {
        List<ItemStack> byproducts = material.byproducts().stream()
                .map(name -> tinyPileOf(MaterialCatalog.get().material(name)))
                .filter(stack -> !stack.isEmpty()).toList();
        if (!byproducts.isEmpty()) return byproducts;
        ItemStack itself = tinyPileOf(material);
        return itself.isEmpty() ? List.of() : List.of(itself);
    }

    private static ItemStack tinyPileOf(Material material) {
        ItemStack dust = DustAmounts.dust(material, UNIT / 9);
        return dust.isEmpty() ? MaterialItemLookup.stack("nugget", material, 1) : dust;
    }
}
