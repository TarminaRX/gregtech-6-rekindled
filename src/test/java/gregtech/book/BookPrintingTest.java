package gregtech.book;

import gregtech.TestLevels;
import gregtech.item.UsbData;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.PrinterRecipes;
import gregtech.recipe.VisualScannerRecipes;
import gregtech.registry.GTBooks;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTechnology;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Scanning books onto sticks and printing them again, as the original's scanner and printer do. */
@ExtendWith(EphemeralTestServerProvider.class)
class BookPrintingTest {
    private static ItemStack stick() {
        return GTTechnology.get(32001).toStack();
    }

    private static Optional<MachineRecipe> print(ServerLevel level, ItemStack... items) {
        List<FluidStack> inks = List.of(new FluidStack(GTFluids.get("dye.chemical.black"), 1000));
        return PrinterRecipes.PRINTER.find(level, new MachineInputs(List.of(items), inks));
    }

    private static ItemStack scanned(ServerLevel level, ItemStack book) {
        MachineRecipe scan = VisualScannerRecipes.VISUAL_SCANNER.find(level, new MachineInputs(List.of(book, stick()), List.of())).orElseThrow();
        assertEquals(512, scan.duration());
        return scan.outputs().getFirst().item();
    }

    @Test
    void manualsAreCopiedOverAStick(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        ItemStack stick = scanned(level, GTBooks.manual("Manual_Steam"));
        MachineRecipe printing = print(level, new ItemStack(Items.PAPER, 3), stick).orElseThrow();
        ItemStack pages = printing.outputs().getFirst().item();
        assertTrue(pages.is(GTPaper.PRINTED_PAGES.asItem()));
        assertEquals("Manual_Steam", pages.get(GTBooks.BOOK.get()));
        assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("dye.chemical.black"), 72), printing.fluidInputs().getFirst()));
        assertEquals(512, printing.duration());

        // More than 50 pages need many.
        ItemStack reactors = print(level, new ItemStack(Items.PAPER, 6), scanned(level, GTBooks.manual("Manual_Reactors"))).orElseThrow().outputs().getFirst().item();
        assertTrue(reactors.is(GTPaper.MANY_PRINTED_PAGES.asItem()));

        // Scanned pages are as good as the book.
        ItemStack again = print(level, new ItemStack(Items.PAPER, 3), scanned(level, pages)).orElseThrow().outputs().getFirst().item();
        assertTrue(ItemStack.isSameItemSameComponents(pages, again));
        assertTrue(VisualScannerRecipes.VISUAL_SCANNER.find(level, new MachineInputs(List.of(new ItemStack(GTBooks.get(5)), stick()), List.of())).isEmpty(),
                "An empty book has nothing to scan");
    }

    @Test
    void moleculesGiveTheDictionaryOfTheirMaterial(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        CompoundTag content = new CompoundTag();
        content.putString("material", "Bronze");
        ItemStack stick = new UsbData(1, UsbData.MATERIAL, content).writeTo(stick());
        MachineRecipe printing = print(level, new ItemStack(Items.PAPER, 3), stick).orElseThrow();
        assertEquals("Material_Dictionary_Bronze", printing.outputs().getFirst().item().get(GTBooks.BOOK.get()));
        content.putString("material", "Advanced");
        assertTrue(print(level, new ItemStack(Items.PAPER, 3), new UsbData(1, UsbData.MATERIAL, content).writeTo(stick())).isEmpty());
    }

    @Test
    void anEmptyBookAndBlackDyeMakeTheManualOfPrinters(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        MachineRecipe printing = print(level, new ItemStack(Items.BOOK)).orElseThrow();
        ItemStack manual = printing.outputs().getFirst().item();
        assertTrue(manual.is(GTBooks.get(8)));
        assertEquals("Manual_Printer", manual.get(GTBooks.BOOK.get()));
        assertEquals(256, printing.duration());
        assertEquals(144, printing.fluidInputs().getFirst().getAmount());
    }
}
