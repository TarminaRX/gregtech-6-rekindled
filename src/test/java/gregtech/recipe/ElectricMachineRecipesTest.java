package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares slicers and lightning processors with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricMachineRecipesTest {
    private static final int PLENTY = 1_000_000;

    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        if (name.equals("multiitem.food")) return "food";
        return name.equals("multiitem.technological") ? "slicer blades" : name;
    }

    private static List<Item> blades() {
        return IntStream.rangeClosed(10900, 10907).boxed().flatMap(id -> OldItems.find(OldItems.TECHNOLOGICAL, id).stream()).toList();
    }

    /** Blades are registered elsewhere, so this is right with and without them. */
    @Test
    void slicer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(SlicerRecipes.SLICER, ElectricMachineRecipesTest::groupOf);
        int compared = comparison.assertSame();
        assertEquals(33, compared + comparison.missing().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(blades().isEmpty() ? 0 : 6, compared, comparison.missing().toString());
        if (!blades().isEmpty()) assertEquals(Map.of("food", 27), comparison.missing());
        comparison.assertNothingElse();
        blades().forEach(blade -> comparison.assertNothingElse(new ItemStack(blade)));
    }

    @Test
    void lightningProcessor(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(LightningRecipes.LIGHTNING, ElectricMachineRecipesTest::groupOf);
        assertEquals(Map.of(), comparison.missing());
        assertEquals(12, comparison.assertSame());

        // Every item it accepts and every number of a selector tag, with all fluids at once and with none.
        List<FluidStack> fluids = BuiltInRegistries.FLUID.stream()
                .filter(fluid -> GTFluids.definitionOf(fluid).isPresent() && fluid.defaultFluidState().isSource())
                .map(fluid -> new FluidStack(fluid, PLENTY)).filter(fluid -> LightningRecipes.LIGHTNING.accepts(null, fluid)).toList();
        List<ItemStack> items = BuiltInRegistries.ITEM.stream().map(item -> new ItemStack(item, 64))
                .filter(stack -> !stack.isEmpty() && LightningRecipes.LIGHTNING.accepts(null, stack)).toList();
        assertTrue(items.size() >= 8 && fluids.size() >= 7, items + " " + fluids);
        for (List<FluidStack> tanks : List.of(fluids, List.<FluidStack>of())) {
            comparison.assertKnown(new MachineInputs(List.of(), tanks));
            for (ItemStack item : items) {
                comparison.assertKnown(new MachineInputs(List.of(item), tanks));
                GTSelectorTags.all().forEach(tag -> comparison.assertKnown(new MachineInputs(List.of(item, tag.toStack()), tanks)));
            }
        }
    }
}
