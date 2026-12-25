package gregtech.loot;

import gregtech.machine.storage.ChestBlock;
import gregtech.machine.storage.ChestBlockEntity;
import gregtech.machine.storage.StorageSite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class StructureChestsTest {
    @Test
    void aTempleChestBecomesOneOfGoldThatIsTrapped(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            BlockPos pos = site.center();
            level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.EAST));
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(pos)).setLootTable(BuiltInLootTables.DESERT_PYRAMID, 42);

            assertTrue(site.site().itemsDroppedBy(() -> assertTrue(StructureChests.replace(level, pos))).isEmpty());
            ChestBlock chest = (ChestBlock) level.getBlockState(pos).getBlock();
            assertEquals(2, chest.definition().id());
            assertEquals(Direction.EAST, level.getBlockState(pos).getValue(chest.facingProperty()));
            ChestBlockEntity replaced = (ChestBlockEntity) level.getBlockEntity(pos);
            assertTrue(replaced.hasLoot());

            site.click(site.player(), Direction.UP);
            assertFalse(replaced.hasLoot());
            IItemHandler items = site.items(pos, null);
            assertTrue(IntStream.range(0, items.getSlots()).anyMatch(slot -> !items.getStackInSlot(slot).isEmpty()));
        });
    }

    @Test
    void bonusChestsStay(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            level.setBlockAndUpdate(site.center(), Blocks.CHEST.defaultBlockState());
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(site.center())).setLootTable(BuiltInLootTables.SPAWN_BONUS_CHEST, 1);
            assertFalse(StructureChests.replace(level, site.center()));
            assertTrue(level.getBlockState(site.center()).is(Blocks.CHEST));
        });
    }

    @Test
    void everyReplacedKindHasItsChest() {
        OldChests.all().values().stream().filter(kind -> kind.replacedByChest() != null).forEach(kind -> assertTrue(
                StructureChests.replacementFor(gregtech.machine.storage.DungeonLoot.byOldName().get(kind.name()).table()).isPresent(), kind.name()));
    }
}
