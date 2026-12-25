package gregtech.loot;

import gregtech.config.GTConfig;
import gregtech.config.Setting;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** IncreaseDungeonLoot: off, vanilla's chests hold as many stacks as in 1.7.10 without the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class DungeonLootSettingTest {
    @Test
    void withoutTheIncreaseChestsHoldWhatVanillaGave(MinecraftServer server) {
        OldChests.Kind dungeon = OldChests.named("dungeonChest").orElseThrow();
        OldChests.Kind own = OldChests.all().values().stream().filter(OldChests.Kind::isOwn).findFirst().orElseThrow();
        assertEquals(List.of(14, 20), List.of(dungeon.min(), dungeon.max()));
        try (Setting.Restore off = GTConfig.Startup.INCREASE_DUNGEON_LOOT.set(false)) {
            OldChests.Kind vanilla = OldChests.withSettings(dungeon);
            assertEquals(List.of(8, 8), List.of(vanilla.min(), vanilla.max()));
            OldChests.Kind dispenser = OldChests.withSettings(OldChests.named("pyramidJungleDispenser").orElseThrow());
            assertEquals(List.of(2, 2), List.of(dispenser.min(), dispenser.max()));
            assertSame(own, OldChests.withSettings(own));
        }
    }
}
