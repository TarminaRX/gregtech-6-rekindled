package gregtech.recipe;

import gregtech.fluid.MaterialFluids;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Glass tubes hold a ninth of any material, as a tiny pile of dust or as a fluid. */
final class CannerTubes {
    static final String FORM = "chemtube";
    private static final String EMPTY = "Empty";
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;
    /** In Kelvin, as in the original. */
    private static final long ROOM_TEMPERATURE = 293;

    private CannerTubes() {}

    static List<MachineRecipe> recipes() {
        MaterialForm form = MaterialCatalog.get().form(FORM);
        ItemStack empty = MaterialItemLookup.stack(FORM, MaterialCatalog.get().material(EMPTY), 1);
        List<MachineRecipe> recipes = new ArrayList<>();
        for (Material material : MaterialCatalog.get().materialsWithItem(form).toList()) {
            if (material.name().equals(EMPTY) || material.hasTag(MaterialTags.ANTIMATTER)) continue;
            add(recipes, material, form.amount(), empty, MaterialItemLookup.stack(FORM, material, 1));
        }
        return recipes;
    }

    /** Both ways in are possible, but only one way out: as a fluid if it is one at room temperature, or if there is no dust. */
    private static void add(List<MachineRecipe> recipes, Material material, long amount, ItemStack empty, ItemStack full) {
        ItemStack dust = DustAmounts.dust(material, amount);
        MatterState state = fluidState(material, amount);
        boolean isSolid = material.meltingPoint() > ROOM_TEMPERATURE;
        if (!dust.isEmpty()) {
            recipes.add(recipe(List.of(dust, empty), List.of(full), FluidStack.EMPTY, FluidStack.EMPTY));
            if (isSolid || state == MatterState.SOLID) recipes.add(recipe(List.of(full), List.of(empty, dust), FluidStack.EMPTY, FluidStack.EMPTY));
        }
        if (state != MatterState.SOLID) {
            recipes.add(recipe(List.of(empty), List.of(full), MaterialFluids.stack(material, state, amount, Rounding.UP), FluidStack.EMPTY));
            if (!isSolid || dust.isEmpty()) {
                recipes.add(recipe(List.of(full), List.of(empty), FluidStack.EMPTY, MaterialFluids.stack(material, state, amount, Rounding.DOWN)));
            }
        }
    }

    /** What it is at room temperature, or else the first fluid it has at all. Solid stands for none. */
    private static MatterState fluidState(Material material, long amount) {
        return Stream.of(stateAtRoomTemperature(material), MatterState.LIQUID, MatterState.GAS, MatterState.PLASMA)
                .filter(state -> !MaterialFluids.stack(material, state, amount, Rounding.DOWN).isEmpty()).findFirst().orElse(MatterState.SOLID);
    }

    private static MatterState stateAtRoomTemperature(Material material) {
        if (ROOM_TEMPERATURE >= material.plasmaPoint()) return MatterState.PLASMA;
        if (ROOM_TEMPERATURE >= material.boilingPoint()) return MatterState.GAS;
        return ROOM_TEMPERATURE >= material.meltingPoint() ? MatterState.LIQUID : MatterState.SOLID;
    }

    private static MachineRecipe recipe(List<ItemStack> inputs, List<ItemStack> outputs, FluidStack needed, FluidStack result) {
        return new MachineRecipe(inputs.stream().map(RecipeInput::used).toList(), outputs.stream().map(RecipeOutput::certain).toList(),
                needed.isEmpty() ? List.of() : List.of(needed), result.isEmpty() ? List.of() : List.of(result), ENERGY_PER_TICK, DURATION);
    }
}
