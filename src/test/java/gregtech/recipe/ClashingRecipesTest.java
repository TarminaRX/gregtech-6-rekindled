package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dust of concrete becomes wet concrete with water, and construction foam with sand and clay as well. */
@ExtendWith(EphemeralTestServerProvider.class)
class ClashingRecipesTest {
    private static final String FOAM = "ic2constructionfoam";
    private static final String CONCRETE = "concrete";
    private static final RecipeMap MIXER = MixerRecipes.MIXER;

    @Test
    void theFirstSlotDecides(MinecraftServer server) {
        ItemStack concrete = dust("Concrete", 6);
        ItemStack sand = dust("Sand", 2);
        ItemStack clay = stack("dustSmall", "Clay", 1);
        assertEquals(CONCRETE, make(new RecipeMemory(), concrete));
        // The original has two recipes for the first slot here, and takes one or the other depending on the launch.
        assertEquals(FOAM, make(new RecipeMemory(), concrete, sand, clay));
        assertEquals(FOAM, make(new RecipeMemory(), sand, clay, concrete));
        assertEquals(List.of(FOAM, CONCRETE), MIXER.findAll(null, inputs(concrete, sand, clay)).stream()
                .map(ClashingRecipesTest::fluidOf).toList());
        // Something for a recipe of its own in the first slot goes before both.
        assertEquals("lubricant", fluidOf(MIXER.find(null, new MachineInputs(List.of(new ItemStack(Items.REDSTONE), concrete, sand, clay),
                List.of(water(), new FluidStack(GTFluids.get("seedoil"), 1000)))).orElseThrow()));
    }

    /** Things usually arrive one by one. */
    @Test
    void aMachineStaysWithItsLastRecipe(MinecraftServer server) {
        ItemStack concrete = dust("Concrete", 6);
        ItemStack sand = dust("Sand", 2);
        ItemStack clay = stack("dustSmall", "Clay", 1);
        RecipeMemory mixer = new RecipeMemory();
        assertEquals(CONCRETE, make(mixer, concrete, ItemStack.EMPTY, ItemStack.EMPTY));
        assertEquals(CONCRETE, make(mixer, concrete, sand, clay));

        assertEquals("nothing", make(mixer, sand, clay));
        assertEquals(CONCRETE, make(mixer, sand, clay, concrete), "It remembers it for as long as it finds nothing else");
        mixer = new RecipeMemory();
        assertEquals(FOAM, make(mixer, sand, clay, concrete));
        assertEquals(FOAM, make(mixer, concrete, clay, sand));
    }

    @Test
    void itWaitsForMoreOfWhatItHasChosen(MinecraftServer server) {
        ItemStack sand = dust("Sand", 2);
        ItemStack clay = stack("dustSmall", "Clay", 1);
        RecipeMemory mixer = new RecipeMemory();
        assertEquals("nothing", make(mixer, sand, clay, dust("Concrete", 5)), "Five are not enough for foam, but would do for concrete");
        assertEquals(FOAM, make(mixer, sand, clay, dust("Concrete", 6)));
    }

    /** Quartzite is a rock and sand at the same time. */
    @Test
    void sameDustsNeedTwoSlots(MinecraftServer server) {
        ItemStack clay = stack("dustSmall", "Clay", 1);
        assertEquals("nothing", make(new RecipeMemory(), dust("Quartzite", 64), clay));
        assertEquals("cfoam.pink", make(new RecipeMemory(), dust("Quartzite", 2), dust("Quartzite", 6), clay));
        assertEquals(1, MIXER.findAll(null, inputs(dust("Quartzite", 64), dust("Quartzite", 64), clay)).size());
    }

    /** Items go before fluids. */
    @Test
    void aCentrifugeEmptiesItsSlotFirst(MinecraftServer server) {
        MachineInputs both = new MachineInputs(List.of(stack("crushedPurified", "Copper", 1)), List.of(new FluidStack(GTFluids.get("lava"), 1000)));
        List<MachineRecipe> found = CentrifugeRecipes.CENTRIFUGE.findAll(null, both);
        assertEquals(2, found.size());
        assertFalse(found.getFirst().inputs().isEmpty());
        assertTrue(found.getLast().inputs().isEmpty());
    }

    @Test
    void shreddingTearsThingsApart(MinecraftServer server) {
        assertShredded(new ItemStack(Items.IRON_DOOR), 6 * 256 * 3, dust("Iron", 6));
        // Redstone is brittle and hardly takes any time.
        assertShredded(new ItemStack(Items.COMPASS), 4 * 256 * 3 + 2, dust("Iron", 4), new ItemStack(Items.REDSTONE));
        assertShredded(new ItemStack(Items.BUCKET), 3 * 256 * 3, dust("Iron", 3));
        assertShredded(GTMachines.basicMachines("mixer").getFirst().toStack(), 8576 * 3 / 2,
                stack("dustSmall", "Bronze", 34), stack("dustSmall", "StainlessSteel", 33));
        ItemStack worn = new ItemStack(Items.GOLDEN_CHESTPLATE);
        worn.setDamageValue(worn.getMaxDamage() / 2);
        assertShredded(worn, 4 * 256 * 3, dust("Gold", 4));
        for (var item : List.of(Items.WATER_BUCKET, Items.REDSTONE, Items.IRON_ORE, Items.RAW_COPPER)) {
            assertTrue(ShredderRecipes.SHREDDER.find(null, inputs(new ItemStack(item))).isEmpty(), item.toString());
        }
    }

    private static void assertShredded(ItemStack input, long duration, ItemStack... dusts) {
        MachineRecipe recipe = ShredderRecipes.SHREDDER.find(null, inputs(input)).orElseThrow();
        assertEquals(List.of(dusts).toString(), recipe.outputs().stream().map(RecipeOutput::item).toList().toString());
        assertEquals(duration, recipe.duration());
    }

    /** The original name of the fluid that comes out. */
    private static String make(RecipeMemory memory, ItemStack... items) {
        Optional<MachineRecipe> recipe = MIXER.find(null, inputs(items), memory);
        return recipe.map(ClashingRecipesTest::fluidOf).orElse("nothing");
    }

    private static String fluidOf(MachineRecipe recipe) {
        return GTFluids.definitionOf(recipe.fluidOutputs().getFirst().getFluid()).orElseThrow().name();
    }

    private static MachineInputs inputs(ItemStack... items) {
        return new MachineInputs(List.of(items), List.of(water()));
    }

    private static FluidStack water() {
        return new FluidStack(GTFluids.get("water"), 4000);
    }

    private static ItemStack dust(String material, int count) {
        return stack("dust", material, count);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
