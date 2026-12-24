package gregtech.resource;

import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class BathCraftingTest {
    @Test
    void theBathIsMadeOfStainlessSteel(MinecraftServer server) {
        ItemStack casing = part("casingSmall", "StainlessSteel");
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Wood"));
        ItemStack plate = part("plate", "StainlessSteel");
        ItemStack machine = part("casingMachine", "StainlessSteel");
        ItemStack bath = Crafting.craft(server, 3, 3, casing, wrench, casing, plate, machine, plate, plate, plate, plate);
        assertTrue(bath.is(GTMachines.basicMachines("bath").getFirst().asItem()), bath.toString());
        ItemStack steel = part("plate", "Steel");
        assertTrue(Crafting.craft(server, 3, 3, casing, wrench, casing, steel, machine, plate, plate, plate, plate).isEmpty());
    }

    private static ItemStack part(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }
}
