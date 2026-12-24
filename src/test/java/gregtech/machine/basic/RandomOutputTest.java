package gregtech.machine.basic;

import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeOutput;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** No machine of the port has recipes with chances yet, so these tests teach one to an oven. */
@ExtendWith(EphemeralTestServerProvider.class)
class RandomOutputTest {
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;
    private static final long SEED = 7;
    private static final int TICKS_PER_JOB = 16;

    @Test
    void decidesWhatComesOutWhenTheJobStarts(MinecraftServer server) {
        withOven(server, 5000, (site, oven) -> {
            int expected = recipe(5000).roll(RandomSource.create(SEED), 1).getFirst().getCount();
            assertTrue(expected > 0 && expected < 8, "The seed should give a result between nothing and everything");
            site.level.random.setSeed(SEED);
            heat(site, oven, 1);
            // Later luck no longer matters.
            site.level.random.setSeed(SEED + 1);
            heat(site, oven, TICKS_PER_JOB - 1);
            assertEquals(expected, oven.inventory().getStackInSlot(OUTPUT).getCount());
        });
    }

    @Test
    void finishesEvenIfNothingComesOut(MinecraftServer server) {
        withOven(server, 1, (site, oven) -> {
            site.level.random.setSeed(SEED);
            heat(site, oven, TICKS_PER_JOB);
            assertTrue(oven.inventory().getStackInSlot(OUTPUT).isEmpty());
            assertEquals(1, oven.inventory().getStackInSlot(INPUT).getCount());
            assertFalse(oven.process().hasJob());
        });
    }

    @Test
    void needsRoomForEverythingThatCouldComeOut(MinecraftServer server) {
        withOven(server, 1, (site, oven) -> {
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.STONE, 57));
            heat(site, oven, TICKS_PER_JOB);
            assertEquals(2, oven.inventory().getStackInSlot(INPUT).getCount());
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.STONE, 56));
            heat(site, oven, 1);
            assertEquals(1, oven.inventory().getStackInSlot(INPUT).getCount());
        });
    }

    /** An oven with two pieces of dirt, each of which becomes up to 8 stone. */
    private static void withOven(MinecraftServer server, int chance, BiConsumer<TestSite, BasicMachineBlockEntity> test) {
        TestSite.on(server, site -> {
            RecipeSelector before = BasicMachineBlockEntity.recipeSelector();
            BasicMachineBlockEntity.useRecipeSelector((machine, inputs) ->
                    inputs.items().getFirst().is(Items.DIRT) ? Optional.of(recipe(chance)) : Optional.empty());
            try {
                // A wall on the output side keeps the results inside.
                site.level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
                BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
                oven.inventory().setStackInSlot(INPUT, new ItemStack(Items.DIRT, 2));
                test.accept(site, oven);
            } finally {
                BasicMachineBlockEntity.useRecipeSelector(before);
            }
        });
    }

    private static MachineRecipe recipe(int chance) {
        return new MachineRecipe(List.of(new ItemStack(Items.DIRT)),
                List.of(new RecipeOutput(new ItemStack(Items.STONE, 8), chance)), List.of(), 16, TICKS_PER_JOB);
    }

    private static void heat(TestSite site, BasicMachineBlockEntity oven, int ticks) {
        for (int i = 0; i < ticks; i++) {
            site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.DOWN)
                    .insert(EnergyType.HEAT, 1, 16, false);
            site.tick(1, oven);
        }
    }
}
