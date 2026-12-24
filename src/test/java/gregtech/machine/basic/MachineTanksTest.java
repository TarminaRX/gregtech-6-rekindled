package gregtech.machine.basic;

import gregtech.item.FluidDisplayItem;
import gregtech.machine.basic.SlotLayout.Position;
import gregtech.recipe.RecipeMap;
import gregtech.registry.GTFluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uses the dryer, which has one tank for its input and three for its outputs. */
@ExtendWith(EphemeralTestServerProvider.class)
class MachineTanksTest {
    private static final int PARALLEL_RUNS = 8;

    private static MachineTanks tanks() {
        return new MachineTanks(RecipeMap.of("gt.recipe.drying", List.of()).settings(), 0, PARALLEL_RUNS, () -> {});
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    @Test
    void holdsTwoBatchesOfTheLargestRecipe(MinecraftServer server) {
        long largest = RecipeMap.of("gt.recipe.drying", List.of()).settings().fluidInputSizes().get("concrete");
        assertEquals(144, largest);
        assertEquals(2 * PARALLEL_RUNS * 144, tanks().fill(fluid("concrete", 100_000), any -> true, FluidAction.EXECUTE));
        assertEquals(1000, tanks().fill(fluid("cactuswater", 100_000), any -> true, FluidAction.EXECUTE), "Never less than a bucket");
    }

    @Test
    void takesOnlyWhatRecipesNeedUntilItIsThere(MinecraftServer server) {
        MachineTanks tanks = tanks();
        assertEquals(0, tanks.fill(fluid("concrete", 100), any -> false, FluidAction.EXECUTE));
        assertEquals(100, tanks.fill(fluid("concrete", 100), any -> true, FluidAction.EXECUTE));
        assertEquals(50, tanks.fill(fluid("concrete", 50), any -> false, FluidAction.EXECUTE));
        assertEquals(0, tanks.fill(fluid("water", 50), any -> true, FluidAction.EXECUTE), "There is no other tank");

        assertTrue(tanks.hasInput(fluid("concrete", 150)));
        assertFalse(tanks.hasInput(fluid("concrete", 151)));
        tanks.use(fluid("concrete", 150));
        assertTrue(tanks.inputContents().getFirst().isEmpty());
    }

    @Test
    void everyResultNeedsATankThatIsNotFull(MinecraftServer server) {
        MachineTanks tanks = tanks();
        List<FluidStack> results = List.of(fluid("water", 10), fluid("lava", 10));
        assertTrue(tanks.hasRoomFor(results, PARALLEL_RUNS));
        assertTrue(tanks.deliver(fluid("water", 15_999)));
        assertTrue(tanks.deliver(fluid("steam", 1)));
        assertTrue(tanks.hasRoomFor(results, PARALLEL_RUNS));
        assertTrue(tanks.deliver(fluid("water", 1)));
        assertFalse(tanks.hasRoomFor(results, PARALLEL_RUNS), "16 buckets are enough");

        assertTrue(tanks.deliver(fluid("concrete", 1)));
        assertFalse(tanks.hasRoomFor(List.of(fluid("lava", 1)), PARALLEL_RUNS));
        assertFalse(tanks.deliver(fluid("lava", 1)));
        assertEquals(16, FluidDisplayItem.fluidIn(tanks.display().get(1)).getAmount() / 1000);
        assertEquals(16, tanks.display().get(1).getCount());
        assertTrue(tanks.display().getFirst().isEmpty());
    }

    @Test
    void staysTheSameAfterSaving(MinecraftServer server) {
        MachineTanks tanks = tanks();
        tanks.fill(fluid("concrete", 200), any -> true, FluidAction.EXECUTE);
        tanks.deliver(fluid("steam", 300));
        CompoundTag tag = new CompoundTag();
        tanks.save(tag, server.registryAccess());
        MachineTanks loaded = tanks();
        loaded.load(tag, server.registryAccess());
        assertTrue(loaded.hasInput(fluid("concrete", 200)));
        assertEquals(300, loaded.outputs().getFirst().getFluidAmount());
    }

    @Test
    void theOvenKeepsItsLayout() {
        assertEquals(List.of(new Position(53, 25)), SlotLayout.inputs(1, 0));
        assertEquals(List.of(new Position(107, 25)), SlotLayout.outputs(1, 0));
    }
}
