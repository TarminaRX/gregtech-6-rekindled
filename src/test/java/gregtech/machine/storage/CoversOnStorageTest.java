package gregtech.machine.storage;

import gregtech.cover.Covers;
import gregtech.registry.GTTools;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CoversOnStorageTest {
    private static Set<Direction> freeSides(StorageSite site, String block) {
        BlockEntity entity = site.place(site.center(), block, BlockEntity.class);
        ItemStack plate = StorageSite.item("plate/bronze");
        Set<Direction> sides = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) if (Covers.canInstall(entity, side, plate)) sides.add(side);
        return sides;
    }

    @Test
    void onlyWhereTheOriginalAllowsThem(MinecraftServer server) {
        StorageSite.on(server, site -> {
            for (String block : List.of("chest/bronze", "ender_garbage_bin")) assertEquals(Set.of(), freeSides(site, block));
            Set<Direction> allButFront = EnumSet.complementOf(EnumSet.of(Direction.NORTH));
            for (String block : List.of("safe/bronze", "locked_safe/bronze", "drawer/bronze")) assertEquals(allButFront, freeSides(site, block));
            for (String block : List.of("locker/bronze", "charging_locker/bronze", "ender_garbage_dump")) {
                assertEquals(EnumSet.allOf(Direction.class), freeSides(site, block));
            }
            for (String block : List.of("advanced_crafting_table/bronze", "charging_crafting_table/bronze")) {
                assertEquals(EnumSet.of(Direction.DOWN, Direction.EAST, Direction.WEST), freeSides(site, block));
            }
        });
    }

    @Test
    void turningThrowsOffWhatIsInTheWay(MinecraftServer server) {
        StorageSite.on(server, site -> {
            DrawerBlockEntity drawers = site.place(site.center(), "drawer/bronze", DrawerBlockEntity.class);
            assertTrue(Covers.install(drawers, Direction.EAST, StorageSite.item("plate/bronze")));
            assertTrue(Covers.install(drawers, Direction.WEST, StorageSite.item("plate/bronze")));
            // An edge stands for the side next to it, so the cover itself need not be hit.
            var wrench = site.player(StorageSite.tool(GTTools.WRENCH.get()));
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() ->
                    site.click(wrench, site.center(), Direction.NORTH, new Vec3(0.95, 0.5, 0)));
            assertEquals(1, dropped.size());
            assertEquals(null, Covers.at(drawers, Direction.EAST));
            assertTrue(Covers.at(drawers, Direction.WEST) != null);
        });
    }
}
