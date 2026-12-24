package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.block.tree.TreeTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** From a rubber tree to a rubber plate, with the real recipes of every machine on the way. */
@ExtendWith(EphemeralTestServerProvider.class)
class RubberRouteTest {
    private static final int LATEX_FOR_NUGGET = 16;

    @Test
    void everyPartOfTheTreeGivesLatex(MinecraftServer server) {
        TreeBlocks tree = GTTrees.get(TreeTypes.RUBBER);
        assertEquals(2, latexFrom(tree.leaves()));
        assertEquals(36, latexFrom(tree.sapling()));
        assertEquals(144, latexFrom(GTTrees.RUBBER_RESIN));
        // Wood has to be dust first, which a lathe leaves over from logs.
        MachineRecipe turning = LatheRecipes.LATHE.find(null, List.of(new ItemStack(tree.log()))).orElseThrow();
        ItemStack dust = turning.outputs().getLast().item();
        assertTrue(ItemStack.matches(rubberWood("dust", 1), dust), dust.toString());
        assertEquals(16, latexFrom(dust.getItem()));
    }

    /** Four saplings, 72 leaves or a single lump of resin are enough. */
    @Test
    void latexBecomesAPlate(MinecraftServer server) {
        MachineRecipe setting = CoagulatorRecipes.COAGULATOR
                .find(null, new MachineInputs(List.of(), List.of(new FluidStack(GTFluids.get("latex"), LATEX_FOR_NUGGET)))).orElseThrow();
        assertEquals(LATEX_FOR_NUGGET, setting.fluidInputs().getFirst().getAmount());
        ItemStack nugget = setting.outputs().getFirst().item();
        assertTrue(ItemStack.matches(rubber("nugget", 1), nugget));

        ItemStack ingot = Crafting.craft(server, 3, 3, Collections.nCopies(9, nugget).toArray(ItemStack[]::new));
        assertTrue(ItemStack.matches(rubber("ingot", 1), ingot), ingot.toString());
        ItemStack shape = GTExtruderShapes.all().get(ExtruderShape.Heat.LOW).get(ExtruderShape.PLATE).toStack();
        for (ItemStack input : List.of(ingot, nugget.copyWithCount(9))) {
            MachineRecipe pressing = ExtruderRecipes.EXTRUDER.find(null, new MachineInputs(List.of(input, shape), List.of())).orElseThrow();
            assertTrue(ItemStack.matches(rubber("plate", 1), pressing.outputs().getFirst().item()));
        }
    }

    private static int latexFrom(ItemLike plant) {
        MachineRecipe squeezing = SqueezerRecipes.SQUEEZER.find(null, List.of(new ItemStack(plant))).orElseThrow();
        assertTrue(squeezing.fluidOutputs().getFirst().is(GTFluids.get("latex")));
        return squeezing.fluidOutputs().getFirst().getAmount();
    }

    private static ItemStack rubber(String form, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("Rubber"), count);
    }

    private static ItemStack rubberWood(String form, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("WoodRubber"), count);
    }
}
