package gregtech.integration.polymorph;

import gregtech.energy.EnergyType;
import gregtech.item.FluidDisplayItem;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Two kinds of mixers share their recipes, but not what a player chose. */
@ExtendWith(EphemeralTestServerProvider.class)
class SharedRecipeChoiceTest {
    @Test
    void aChoiceIsForOneMachine(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity turned = fill(site.place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class));
            BasicMachineBlockEntity electric = fill(site.place(site.center().above(2), "electric_mixer/lv", BasicMachineBlockEntity.class));
            ItemStack concrete = FluidDisplayItem.of(new FluidStack(GTFluids.get("concrete"), 144));
            ItemStack foam = FluidDisplayItem.of(new FluidStack(GTFluids.get("ic2constructionfoam"), 1000));
            MachineRecipeChoice.of(electric).choose(concrete);
            assertEquals(2, MachineRecipeChoice.of(electric).getRecipesList().size());
            assertTrue(ItemStack.matches(concrete, MachineRecipeChoice.of(electric).select(electric.inputs()).orElseThrow().icon()));
            assertTrue(ItemStack.matches(foam, MachineRecipeChoice.of(turned).select(turned.inputs()).orElseThrow().icon()));

            for (int i = 0; i < 100; i++) {
                electric.energyReceiver(Direction.DOWN).insert(EnergyType.ELECTRICITY, 32, 1, false);
                site.tick(1, electric);
            }
            assertTrue(electric.fluidAccess(Direction.SOUTH).getFluidInTank(0).is(GTFluids.get("concrete")));
        });
    }

    private static BasicMachineBlockEntity fill(BasicMachineBlockEntity mixer) {
        mixer.fluidAccess(Direction.UP).fill(new FluidStack(GTFluids.get("water"), 1000), FluidAction.EXECUTE);
        mixer.inventory().setStackInSlot(0, stack("dust", "Concrete", 8));
        mixer.inventory().setStackInSlot(1, stack("dust", "Sand", 2));
        mixer.inventory().setStackInSlot(2, stack("dustSmall", "Clay", 1));
        return mixer;
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
