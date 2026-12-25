package gregtech.recipe;

import com.google.common.base.Suppliers;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Grinds the three planks that count as plates of their wood, and in a mortar what grows on trees. */
final class WoodGrinding implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;

    private final boolean isMortar;
    private final Supplier<Map<Item, RecipeOutput>> results = Suppliers.memoize(this::findAll);

    WoodGrinding(boolean isMortar) {
        this.isMortar = isMortar;
    }

    private Map<Item, RecipeOutput> findAll() {
        Map<Item, RecipeOutput> results = new HashMap<>();
        MolecularScannerRecipes.PLANKS.forEach((kind, wood) -> OldItems.find(MolecularScannerRecipes.ORIGINAL_PLANKS, kind).forEach(planks ->
                results.put(planks, RecipeOutput.certain(DustAmounts.pulverize(MaterialCatalog.get().material(wood), MaterialUnits.UNIT)))));
        if (!isMortar) return results;
        results.put(GTWoods.HAZELNUT.get(), new RecipeOutput(smallDust("Hazelnut"), 4000));
        results.put(GTWoods.CINNAMON_BARK.get(), new RecipeOutput(smallDust("Cinnamon"), 4500));
        results.put(GTWoods.COCONUT.get(), new RecipeOutput(GTWoods.NUT_REMAINS.toStack(), 3500));
        return results;
    }

    private static ItemStack smallDust(String material) {
        return MaterialItemLookup.stack("dustSmall", MaterialCatalog.get().material(material), 4);
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.getFirst();
        return Optional.ofNullable(results.get().get(input.getItem())).map(result -> new MachineRecipe(
                List.of(RecipeInput.used(input.copyWithCount(1))), List.of(result), List.of(), List.of(), ENERGY_PER_TICK, DURATION));
    }
}
