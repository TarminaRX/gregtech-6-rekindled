package gregtech.recipe;

import com.google.common.base.Suppliers;
import gregtech.registry.GTFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Dyes the blocks of vanilla that come in all colours, and bleaches them with chlorine. */
final class BathDyeing implements CandidateSource {
    private static final long DURATION = 16;

    /**
     * @param plain       the one without a colour
     * @param numerator   how much dye it takes,
     * @param denominator as a part of what one piece of dye is
     * @param chlorine    how much of it takes the colour away
     */
    private record Family(String plain, String dyed, int numerator, int denominator, int chlorine) {
        /** White wool is not dyed white. */
        boolean isPlain(DyeColor color) {
            return plain.equals(color.getName() + "_" + dyed);
        }

        Item dyed(DyeColor color) {
            return item(color.getName() + "_" + dyed);
        }
    }

    private static final List<Family> FAMILIES = List.of(
            new Family("white_wool", "wool", 1, 16, 50),
            new Family("white_carpet", "carpet", 1, 32, 25),
            new Family("terracotta", "terracotta", 1, 16, 50),
            new Family("glass", "stained_glass", 1, 16, 50),
            new Family("glass_pane", "stained_glass_pane", 3, 128, 20));

    private final Supplier<IndexedRecipes> recipes = Suppliers.memoize(() -> new IndexedRecipes(createAll()));

    private static List<MachineRecipe> createAll() {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (Family family : FAMILIES) {
            Item plain = item(family.plain);
            for (BathDyes dye : BathDyes.ALL) {
                if (!family.isPlain(dye.color())) recipes.add(recipe(plain, dye.part(family.numerator, family.denominator), family.dyed(dye.color())));
            }
            for (DyeColor color : DyeColor.values()) {
                if (!family.isPlain(color)) recipes.add(recipe(family.dyed(color), new FluidStack(GTFluids.get("chlorine"), family.chlorine), plain));
            }
        }
        return recipes;
    }

    private static MachineRecipe recipe(Item input, FluidStack fluid, Item output) {
        return new MachineRecipe(List.of(RecipeInput.used(new ItemStack(input))), List.of(RecipeOutput.certain(new ItemStack(output))),
                List.of(fluid), List.of(), 0, DURATION);
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.withDefaultNamespace(name)).orElseThrow();
    }

    @Override
    public void prepare() {
        recipes.get();
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        return recipes.get().candidates(inputs);
    }

    @Override
    public boolean accepts(ItemStack input) {
        return recipes.get().accepts(input);
    }

    @Override
    public boolean accepts(FluidStack input) {
        return recipes.get().accepts(input);
    }
}
