package gregtech.fluid;

import gregtech.material.MaterialUnits;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class FluidContainersTest {
    /** The numbers are those of the original's canning machine. */
    @Test
    void vanillaContainersWorkBothWays(MinecraftServer server) {
        assertFillsAndEmpties("water", 1000, new ItemStack(Items.BUCKET), new ItemStack(Items.WATER_BUCKET));
        assertFillsAndEmpties("lava", 1000, new ItemStack(Items.BUCKET), new ItemStack(Items.LAVA_BUCKET));
        assertFillsAndEmpties("milk", 1000, new ItemStack(Items.BUCKET), new ItemStack(Items.MILK_BUCKET));
        assertFillsAndEmpties("mushroomsoup", 1000, new ItemStack(Items.BOWL), new ItemStack(Items.MUSHROOM_STEW));
        assertFillsAndEmpties("mercury", 144, new ItemStack(Items.GLASS_BOTTLE), GTTanks.MERCURY_BOTTLE.toStack());
        assertFillsAndEmpties("water", 250, new ItemStack(Items.GLASS_BOTTLE), PotionContents.createItemStack(Items.POTION, Potions.WATER));
        assertFillsAndEmpties("potion.speed.long", 250, new ItemStack(Items.GLASS_BOTTLE), PotionContents.createItemStack(Items.POTION, Potions.LONG_SWIFTNESS));
        assertFillsAndEmpties("potion.damage.strong.splash", 250, new ItemStack(Items.GLASS_BOTTLE), PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HARMING));
    }

    @Test
    void fluidsWithoutABucketStayWhereTheyAre(MinecraftServer server) {
        assertTrue(FluidContainers.fill(new ItemStack(Items.BUCKET), new FluidStack(GTFluids.get("honey"), 5000)).isEmpty());
        assertTrue(FluidContainers.contentsOf(new ItemStack(Items.DIRT)).isEmpty());
        assertTrue(FluidContainers.contentsOf(ItemStack.EMPTY).isEmpty());
    }

    @Test
    void materialsAndFluidsConvertBothWays(MinecraftServer server) {
        var iron = MaterialFluids.contentsOf(GTFluids.get("molten.iron"), 72).orElseThrow();
        assertEquals("Iron", iron.material());
        assertEquals(MaterialUnits.UNIT / 2, iron.amount());
        assertEquals(72, MaterialFluids.amountHolding(GTFluids.get("molten.iron"), iron.amount()));
    }

    private static void assertFillsAndEmpties(String name, int amount, ItemStack empty, ItemStack full) {
        assertTrue(FluidContainers.fill(empty, new FluidStack(GTFluids.get(name), amount - 1)).isEmpty(), "Too little " + name);
        FluidContainers.Filled filled = FluidContainers.fill(empty, new FluidStack(GTFluids.get(name), 5000)).orElseThrow();
        assertTrue(ItemStack.matches(full, filled.container()), filled + " with " + name);
        assertEquals(amount, filled.amount());

        FluidStack contents = FluidContainers.contentsOf(full);
        assertTrue(FluidStack.matches(new FluidStack(GTFluids.get(name), amount), contents), contents + " instead of " + name);
        assertTrue(FluidContainers.drain(full, amount - 1).isEmpty(), "All or nothing");
        assertTrue(ItemStack.matches(empty, FluidContainers.drain(full, amount).orElseThrow()));
    }
}
