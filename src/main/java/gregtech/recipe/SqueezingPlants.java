package gregtech.recipe;

import gregtech.fluid.MaterialFluids;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;

/** Crops that grow a material: squeezing gives it back, as dust or as a fluid if that is what it is at room temperature. */
final class SqueezingPlants implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_UNIT = 256;
    /** In Kelvin, as in the original. */
    private static final long ROOM_TEMPERATURE = 293;

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack plant = inputs.getFirst();
        return MaterialItemLookup.contentOf(plant)
                .filter(content -> content.form().name().startsWith(SqueezerRecipes.PLANT_FORMS))
                .filter(content -> !content.material().hasTag(MaterialTags.ANTIMATTER))
                .flatMap(content -> squeeze(plant, content.form(), content.material()));
    }

    private static Optional<MachineRecipe> squeeze(ItemStack plant, MaterialForm form, Material material) {
        FluidStack fluid = MaterialFluids.stack(material, stateOf(material), form.amount(), Rounding.DOWN);
        ItemStack dust = fluid.isEmpty() ? DustAmounts.dust(material, form.amount()) : ItemStack.EMPTY;
        if (fluid.isEmpty() && dust.isEmpty()) return Optional.empty();
        long duration = MaterialUnits.convert(form.amount(), MaterialUnits.UNIT,
                DURATION_PER_UNIT * (1 + material.toolQuality()), Rounding.UP);
        return Optional.of(new MachineRecipe(List.of(plant.copyWithCount(1)),
                dust.isEmpty() ? List.of() : List.of(RecipeOutput.certain(dust)),
                fluid.isEmpty() ? List.of() : List.of(fluid), ENERGY_PER_TICK, duration));
    }

    private static MatterState stateOf(Material material) {
        if (ROOM_TEMPERATURE >= material.plasmaPoint()) return MatterState.PLASMA;
        if (ROOM_TEMPERATURE >= material.boilingPoint()) return MatterState.GAS;
        return ROOM_TEMPERATURE >= material.meltingPoint() ? MatterState.LIQUID : MatterState.SOLID;
    }
}
