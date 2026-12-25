package gregtech.machine.crucible;

import gregtech.block.tree.DeadWood;
import gregtech.fluid.FluidContainers;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class WoodContentsTest {
    @Test
    void allWoodIsMadeOfSomething(MinecraftServer server) {
        GTWoods.blocks().forEach(block -> assertTrue(ItemContents.of(block.toStack()).isPresent(), block.getId().toString()));
        GTTrees.all().forEach(tree -> assertTrue(ItemContents.of(tree.log().toStack()).isPresent()));
        GTWoods.deadLogs().stream().filter(log -> log.wood() == DeadWood.ROTTEN)
                .forEach(log -> assertEquals(1, ItemContents.of(log.block().toStack()).orElseThrow().size()));
    }

    @Test
    void glueComesInBottles(MinecraftServer server) {
        FluidStack glue = new FluidStack(GTFluids.get("glue"), 1000);
        ItemStack bottle = FluidContainers.fill(new ItemStack(Items.GLASS_BOTTLE), glue).orElseThrow().container();
        assertTrue(bottle.is(GTWoods.GLUE_BOTTLE.get()));
        assertEquals(250, FluidContainers.contentsOf(bottle).getAmount());
    }
}
