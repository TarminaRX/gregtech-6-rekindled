package gregtech.machine.storage.shelf;

import gregtech.registry.GTBooks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** As in the original, every book of it helps enchanting, and the Aspectonomicon as much as an enchanted book. */
@ExtendWith(EphemeralTestServerProvider.class)
class BookPointsTest {
    @Test
    void booksOfTheOriginalHelpEnchanting(MinecraftServer server) {
        GTBooks.byId().forEach((id, item) -> assertEquals(id == GTBooks.ASPECTONOMICON ? 2 : 1, BookLook.enchantingPoints(item.toStack()), id.toString()));
    }
}
