package gregtech.recipe;

import gregtech.registry.GTFluids;
import gregtech.registry.GTWoods;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What {@code RecipeMapBath} adds while it runs, which no export has. */
@ExtendWith(EphemeralTestServerProvider.class)
class BathPlanksTest {
    @Test
    void anyOilTreatsAnyPlanks(MinecraftServer server) {
        for (GTWoods.Planks planks : GTWoods.allPlanks()) {
            boolean isTreated = planks.material().equals("WoodTreated");
            for (String oil : List.of("seedoil", "linoil", "hempoil", "nutoil", "binnie.juiceolive", "sunfloweroil", "creosote")) {
                Optional<MachineRecipe> whole = soak(new ItemStack(planks.planks()), oil);
                Optional<MachineRecipe> half = soak(planks.slab().toStack(), oil);
                assertEquals(isTreated, whole.isEmpty(), planks + " in " + oil);
                assertEquals(isTreated, half.isEmpty(), planks + " in " + oil);
                if (isTreated) continue;
                assertEquals("1 gregtech:planks/treated", whole.get().outputs().getFirst().item().toString());
                assertEquals(100, whole.get().fluidInputs().getFirst().getAmount());
                assertEquals(144, whole.get().duration());
                assertEquals("1 gregtech:slab/treated", half.get().outputs().getFirst().item().toString());
                assertEquals(50, half.get().fluidInputs().getFirst().getAmount());
                assertEquals(72, half.get().duration());
            }
            assertTrue(soak(new ItemStack(planks.planks()), "water").isEmpty());
        }
    }

    private static Optional<MachineRecipe> soak(ItemStack wood, String fluid) {
        return BathRecipes.BATH.find(null, new MachineInputs(List.of(wood), List.of(new FluidStack(GTFluids.get(fluid), 1000))));
    }
}
