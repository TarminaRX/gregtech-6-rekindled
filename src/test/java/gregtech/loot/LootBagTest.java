package gregtech.loot;

import gregtech.TestLevels;
import gregtech.item.MaterialItem;
import gregtech.item.gadget.LootBagItem;
import gregtech.machine.storage.DungeonLoot;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class LootBagTest {
    private static final int BAGS = 4000;

    @Test
    void aGemPouchHasOneFlawlessGemAndTwoOthers(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        LootBagItem pouch = (LootBagItem) OldItems.find(OldItems.SMALL_THINGS, 13_002).iterator().next();
        double diamonds = 0;
        for (int bag = 0; bag < BAGS; bag++) {
            List<ItemStack> loot = pouch.roll(level);
            assertEquals(3, loot.size());
            MaterialItem first = (MaterialItem) loot.getFirst().getItem();
            assertEquals("gemFlawless", first.form().name());
            if (first.material().name().equals("Diamond")) diamonds++;
        }
        // As often as its weight among the flawless ones.
        assertEquals(2160 / 9216.0, diamonds / BAGS, 0.02);
    }

    @Test
    void safesAndCratesGetOneStackOfAKind(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (int round = 0; round < 50; round++) {
            assertTrue(!DungeonLoot.rollOne(level, BlockPos.ZERO, DungeonLoot.byOldName().get("gt.seeds").table()).isEmpty());
            assertTrue(!DungeonLoot.rollAny(level, BlockPos.ZERO).isEmpty());
        }
    }
}
