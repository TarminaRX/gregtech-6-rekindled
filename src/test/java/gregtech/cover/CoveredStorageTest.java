package gregtech.cover;

import gregtech.machine.storage.mass.MassStorageBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CoveredStorageTest {
    private static final String COVER = "plate/bronze";

    @Test
    void theFrontOfMassStorageTakesPlatesAsItems(MinecraftServer server) {
        CoverSite.on(server, site -> {
            MassStorageBlockEntity storage = (MassStorageBlockEntity) site.place(site.center(), "mass_storage/bronze");
            assertTrue(site.click(site.center(), Direction.NORTH, new ItemStack(CoverSite.item(COVER).getItem(), 3)).isEmpty());
            assertEquals(3, storage.amount());
            assertEquals(2, site.click(site.center(), Direction.EAST, new ItemStack(CoverSite.item(COVER).getItem(), 3)).getCount());
            assertEquals(3, storage.amount());
            assertTrue(Covers.at(storage, Direction.EAST) != null);
        });
    }

    @Test
    void shelvesOnlyTakeCoversOnTheirBoards(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity shelf = site.place(site.center(), "bookshelf/oak");
            assertFalse(Covers.canInstall(shelf, Direction.NORTH, CoverSite.item(COVER)));
            assertFalse(Covers.canInstall(shelf, Direction.SOUTH, CoverSite.item(COVER)));
            assertTrue(Covers.canInstall(shelf, Direction.EAST, CoverSite.item(COVER)));
            assertTrue(Covers.canInstall(shelf, Direction.UP, CoverSite.item(COVER)));
            BlockEntity crate = site.place(site.center(), "bottle_crate/oak");
            for (Direction side : Direction.values()) assertFalse(Covers.canInstall(crate, side, CoverSite.item(COVER)));
        });
    }
}
