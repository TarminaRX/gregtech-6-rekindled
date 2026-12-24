package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.ReferenceRecipes.Entry;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static gregtech.material.MaterialUnits.UNIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Expected values are worked out by hand from the original's OM.dust. */
@ExtendWith(EphemeralTestServerProvider.class)
class DustAmountsTest {
    private final Material copper = MaterialCatalog.get().material("Copper");

    @Test
    void picksTheKindThatFits(MinecraftServer server) {
        assertDust(3 * UNIT, "dust", 3);
        assertDust(UNIT / 4, "dustSmall", 1);
        assertDust(UNIT * 5 / 4, "dustSmall", 5);
        assertDust(UNIT / 9, "dustTiny", 1);
        assertDust(UNIT * 10 / 9, "dustTiny", 10);
        assertDust(UNIT / 72, "dustDiv72", 1);
        assertDust(UNIT * 10 / 72, "dustDiv72", 10);
    }

    @Test
    void largeAmountsLoseTheRemainder(MinecraftServer server) {
        assertDust(8 * UNIT + UNIT / 9, "dustSmall", 32);
        assertDust(16 * UNIT + UNIT / 9, "dust", 16);
    }

    @Test
    void tooLittleGivesNothing(MinecraftServer server) {
        assertTrue(DustAmounts.dust(copper, UNIT / 72 - 1).isEmpty());
    }

    @Test
    void grindingCanChangeTheMaterial(MinecraftServer server) {
        // The group of all steels grinds to plain steel.
        Material anySteel = MaterialCatalog.get().material("AnyIronSteel");
        assertEquals(new Entry("dust", "Steel", 2), Entry.of(DustAmounts.pulverize(anySteel, 2 * UNIT)));
    }

    private void assertDust(long amount, String form, int count) {
        assertEquals(new Entry(form, "Copper", count), Entry.of(DustAmounts.dust(copper, amount)));
    }
}
