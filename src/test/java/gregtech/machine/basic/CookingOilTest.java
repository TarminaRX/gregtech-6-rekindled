package gregtech.machine.basic;

import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cooking oil in an oven makes one more piece of meat for 50 litres, as in the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class CookingOilTest {
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;

    @Test
    void ovensFryMoreMeatWithOil(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            assertEquals(1000, oven.tanks().inputs().getFirst().fill(new FluidStack(GTFluids.get("seedoil"), 1000), FluidAction.EXECUTE));
            oven.inventory().setStackInSlot(INPUT, new ItemStack(Items.BEEF));
            heat(site, oven, 100);
            assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(Items.COOKED_BEEF), oven.inventory().getStackInSlot(OUTPUT)));
            assertEquals(2, oven.inventory().getStackInSlot(OUTPUT).getCount());
            assertEquals(950, oven.tanks().inputs().getFirst().getFluidAmount());

            // Anything else is smelted as usual, and the oil stays.
            oven.inventory().setStackInSlot(OUTPUT, ItemStack.EMPTY);
            oven.inventory().setStackInSlot(INPUT, new ItemStack(Items.SAND));
            heat(site, oven, 100);
            assertEquals(1, oven.inventory().getStackInSlot(OUTPUT).getCount());
            assertEquals(950, oven.tanks().inputs().getFirst().getFluidAmount());
        });
    }

    private static void heat(TestSite site, BasicMachineBlockEntity oven, int ticks) {
        for (int i = 0; i < ticks; i++) {
            site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.DOWN).insert(EnergyType.HEAT, 1, 16, false);
            site.tick(1, oven);
        }
    }
}
