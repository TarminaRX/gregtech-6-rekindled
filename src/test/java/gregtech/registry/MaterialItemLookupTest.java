package gregtech.registry;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MaterialItemLookupTest {
    private final Material iron = MaterialCatalog.get().material("Iron");

    @Test
    void usesVanillaItemsWhereTheOriginalDoes(MinecraftServer server) {
        assertTrue(MaterialItemLookup.stack("ingot", iron, 1).is(Items.IRON_INGOT));
        assertEquals(iron, MaterialItemLookup.contentOf(new ItemStack(Items.IRON_INGOT)).orElseThrow().material());
    }

    @Test
    void usesOwnItemsForEverythingElse(MinecraftServer server) {
        ItemStack plate = MaterialItemLookup.stack("plate", iron, 3);
        assertEquals(3, plate.getCount());
        assertEquals("plate", MaterialItemLookup.contentOf(plate).orElseThrow().form().name());
    }

    @Test
    void reportsMissingCombinationsAsEmpty(MinecraftServer server) {
        assertTrue(MaterialItemLookup.stack("ingot", MaterialCatalog.get().material("Diamond"), 1).isEmpty());
        assertTrue(MaterialItemLookup.contentOf(new ItemStack(Items.DIRT)).isEmpty());
    }
}
