package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTBooks;
import gregtech.registry.GTFluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Prints what is on a USB stick. All but one of the exported recipes are examples for the recipe viewer. The one that is
 * real prints the manual of printers into a book of Minecraft, which the export cannot say, so it is written here.
 */
public final class PrinterRecipes {
    private static final String MAP = "gt.recipe.printer";
    private static final String MANUAL = "Manual_Printer";
    /** The brown book. */
    private static final int MANUAL_BOOK = 8;
    public static final RecipeMap PRINTER = RecipeMap.of(MAP, List.of(
            ExportedRecipes.of(MAP, recipe -> recipe.outputs().stream().noneMatch(output -> output != null && output.item().equals(GTBooks.ORIGINAL_ID))),
            new LazyRecipes(PrinterRecipes::manual), new PrinterSource()));

    private PrinterRecipes() {}

    /** As in the original's tips: an empty book and black dye give the manual of the printer. */
    private static List<MachineRecipe> manual() {
        return List.of(new MachineRecipe(List.of(RecipeInput.used(new ItemStack(Items.BOOK))), List.of(RecipeOutput.certain(GTBooks.manual(MANUAL, MANUAL_BOOK))),
                List.of(new FluidStack(GTFluids.get("dye.chemical.black"), 144)), List.of(), 16, 256));
    }
}
