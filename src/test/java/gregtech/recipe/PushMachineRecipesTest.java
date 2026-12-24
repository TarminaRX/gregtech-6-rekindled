package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares the recipes of the five machines that run on a steam engine with the export, in both directions. The numbers
 * are also in docs/PARITY.md.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class PushMachineRecipesTest {
    @Test
    void compressorsMatchTheOriginal(MinecraftServer server) {
        PushRecipeComparison compared = compare(CompressorRecipes.COMPRESSOR, ReferenceRecipes.all("compressor"));
        assertEquals(Map.of("storage blocks", 321, "food, crops and balls of clay", 25, "soil and bales", 2, "small items", 1),
                compared.missing);
        assertEquals(1123, compared.matching);
    }

    @Test
    void crushersMatchTheOriginal(MinecraftServer server) {
        PushRecipeComparison compared = compare(CrusherRecipes.CRUSHER, ReferenceRecipes.all("crusher"));
        assertEquals(Map.of("ores in other grounds", 2 * 493, "storage blocks", 493, "other shapes of rocks", 227, "energy crystals", 12,
                "crystal ores", 12, "small items", 3), compared.missing);
        assertEquals(11208, compared.matching);
    }

    @Test
    void siftersMatchTheOriginal(MinecraftServer server) {
        PushRecipeComparison compared = compare(SifterRecipes.SIFTER, ReferenceRecipes.fixed("sifter"));
        assertEquals(Map.of("ores in other grounds", 617, "soil and bales", 5, "energy crystals", 4,
                "food, crops and balls of clay", 3), compared.missing);
        assertEquals(2248, compared.matching);
    }

    @Test
    void squeezersMatchTheOriginal(MinecraftServer server) {
        PushRecipeComparison compared = compare(SqueezerRecipes.SQUEEZER, ReferenceRecipes.fixed("squeezer"));
        assertEquals(Map.of("plants", 17, "food, crops and balls of clay", 53), compared.missing);
        assertEquals(5252, compared.matching);
    }

    @Test
    void pressesMatchTheOriginal(MinecraftServer server) {
        PushRecipeComparison compared = compare(PressRecipes.PRESS, ReferenceRecipes.all("press"));
        assertEquals(Map.of("storage blocks", 77, "explosives", 48, "food, crops and balls of clay", 7), compared.missing);
        assertEquals(8028, compared.matching);
    }

    /** A press always needs two things, so every material item has to meet everything that can hold one. */
    @Test
    void pressesAddNothingTheOriginalLacks(MinecraftServer server) {
        record Pair(Item filler, Item holder) {}
        Set<Pair> known = new HashSet<>();
        Set<Item> holders = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.fromRules("press")) {
            Item filler = OriginalItems.itemsFor(recipe.getAsJsonArray("inputs").get(0).getAsJsonObject()).getFirst();
            Item holder = OriginalItems.itemsFor(recipe.getAsJsonArray("inputs").get(1).getAsJsonObject()).getFirst();
            known.add(new Pair(filler, holder));
            holders.add(holder);
        }
        assertEquals(3 + 2 + 23, holders.size());
        for (String form : Set.of("gemFlawed", "gem", "toolHeadArrow", "toolHeadRawArrow", "round", "bolt", "nugget")) {
            for (Material material : MaterialCatalog.get().materials()) {
                ItemStack filler = MaterialItemLookup.stack(form, material, 64);
                if (filler.isEmpty()) continue;
                for (Item holder : holders) {
                    Pair pair = new Pair(filler.getItem(), holder);
                    boolean found = find(PressRecipes.PRESS, new ItemStack(holder), filler, ItemStack.EMPTY).isPresent();
                    assertEquals(known.contains(pair), found, pair.toString());
                }
            }
        }
    }

    @Test
    void orderAndOtherThingsInAPressDoNotMatter(MinecraftServer server) {
        ItemStack tip = stack("toolHeadArrow", "Steel", 5);
        ItemStack shaft = stack("arrowGtWood", "Empty", 1);
        MachineRecipe recipe = find(PressRecipes.PRESS, shaft, new ItemStack(Items.DIRT), tip).orElseThrow();
        assertTrue(ItemStack.matches(stack("arrowGtWood", "Steel", 1), recipe.outputs().getFirst().item()));
        assertTrue(find(PressRecipes.PRESS, tip, ItemStack.EMPTY, ItemStack.EMPTY).isEmpty());
    }

    /** Recipe choosers show all of them, so rules must not add to what the original has in its list. */
    @Test
    void rulesDoNotCompeteWithFixedRecipes(MinecraftServer server) {
        MachineInputs quartz = new MachineInputs(List.of(stack("crushedPurified", "CertusQuartz", 1)), List.of());
        assertEquals(1, SifterRecipes.SIFTER.findAll(null, quartz).size());
        MachineInputs lapis = new MachineInputs(List.of(stack("dust", "Lapis", 1)), List.of());
        assertEquals(1, CompressorRecipes.COMPRESSOR.findAll(null, lapis).size());
    }

    @Test
    void automationBringsPiecesOneByOne(MinecraftServer server) {
        assertTrue(CompressorRecipes.COMPRESSOR.accepts(null, stack("plate", "Copper", 1)));
        assertTrue(PressRecipes.PRESS.accepts(null, stack("bolt", "Copper", 1)));
        assertTrue(PressRecipes.PRESS.accepts(null, stack("bulletGtLarge", "Empty", 1)));
        assertFalse(PressRecipes.PRESS.accepts(null, new ItemStack(Items.DIRT)));
        assertFalse(SqueezerRecipes.SQUEEZER.accepts(null, new FluidStack(GTFluids.get("water"), 1)));
    }

    /** Compares both directions for a machine whose recipes have one input, and only the first for a press. */
    private static PushRecipeComparison compare(RecipeMap map, List<JsonObject> exported) {
        assertEquals(List.of(), ReferenceRecipes.stream(ReferenceRecipes.read("order-dependent.json").getAsJsonArray())
                .map(entry -> entry.getAsJsonObject().getAsJsonObject("record"))
                .filter(record -> exported.contains(record) && !record.toString().contains("gt.multiitem.food")).toList());
        PushRecipeComparison comparison = PushRecipeComparison.of(map, exported);
        assertEquals(List.of(), comparison.unknownInputs());
        return comparison;
    }

    private static Optional<MachineRecipe> find(RecipeMap map, ItemStack... slots) {
        return map.find(null, new MachineInputs(List.of(slots), List.of()));
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
