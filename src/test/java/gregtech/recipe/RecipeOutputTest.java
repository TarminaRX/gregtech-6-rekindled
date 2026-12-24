package gregtech.recipe;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules are those of Recipe.getOutputs in the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class RecipeOutputTest {
    private final RandomSource random = RandomSource.create(42);

    @Test
    void everyPieceOfEveryRunHasItsOwnLuck(MinecraftServer server) {
        RecipeOutput output = new RecipeOutput(new ItemStack(Items.STONE, 4), 7000);
        RandomSource sameRandom = RandomSource.create(42);
        int expected = 0;
        for (int piece = 0; piece < 4 * 5; piece++) {
            if (sameRandom.nextInt(10_000) < 7000) expected++;
        }
        assertEquals(expected, output.roll(random, 5).getCount());
        // Neither more nor fewer random numbers were used.
        assertEquals(sameRandom.nextLong(), random.nextLong());
    }

    @Test
    void theAverageMatchesTheChance(MinecraftServer server) {
        // 160,000 pieces: the standard deviation is 0.075 percentage points at 90% and less than 0.13 at any chance.
        for (int chance : new int[] {1, 2500, 7000, 9000, 9999}) {
            RecipeOutput output = new RecipeOutput(new ItemStack(Items.STONE, 16), chance);
            long pieces = 0;
            for (int i = 0; i < 10_000; i++) pieces += output.roll(random, 1).getCount();
            assertEquals(chance / 10_000.0, pieces / 160_000.0, 0.0065, "chance " + chance);
        }
    }

    @Test
    void moreThanCertainGivesNothingExtra(MinecraftServer server) {
        long nextNumber = RandomSource.create(42).nextLong();
        assertEquals(6, new RecipeOutput(new ItemStack(Items.STONE, 2), 25_000).roll(random, 3).getCount());
        assertEquals(6, RecipeOutput.certain(new ItemStack(Items.STONE, 2)).roll(random, 3).getCount());
        assertEquals(nextNumber, random.nextLong(), "Certain outputs need no luck");
    }

    @Test
    void unluckyOutputsKeepTheirPlace(MinecraftServer server) {
        MachineRecipe recipe = new MachineRecipe(List.of(new ItemStack(Items.DIRT)), List.of(
                new RecipeOutput(new ItemStack(Items.STONE), 1), RecipeOutput.certain(new ItemStack(Items.SAND))),
                List.of(), 16, 16);
        List<ItemStack> results = recipe.roll(random, 1);
        assertTrue(results.get(0).isEmpty());
        assertTrue(results.get(1).is(Items.SAND));
        assertTrue(recipe.icon().is(Items.STONE));

        results.get(1).setCount(5);
        assertEquals(1, recipe.outputs().get(1).item().getCount(), "Results must be copies");
    }

    @Test
    void refusesOutputsThatNeverCome(MinecraftServer server) {
        assertThrows(IllegalArgumentException.class, () -> new RecipeOutput(new ItemStack(Items.STONE), 0));
        assertThrows(IllegalArgumentException.class, () -> RecipeOutput.certain(ItemStack.EMPTY));
    }
}
