package gregtech.loot;

import gregtech.TestLevels;
import gregtech.config.GTConfig.Server;
import gregtech.config.Setting;
import gregtech.registry.OldItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The settings mobs_drop_* with the value that turns them off. */
@ExtendWith(EphemeralTestServerProvider.class)
class MobDropSettingsTest {
    private static final int KILLS = 2000;

    @Test
    void withoutJunkZombiesOnlyDropBags(MinecraftServer server) {
        Mob zombie = EntityType.ZOMBIE.create(TestLevels.overworld(server));
        Item saplings = OldItems.find(OldItems.SMALL_THINGS, 13_000).iterator().next();
        Item seeds = OldItems.find(OldItems.SMALL_THINGS, 13_001).iterator().next();
        RandomSource random = RandomSource.create(1);
        try (Setting.Restore off = Server.MOBS_DROP_JUNK.set(false)) {
            for (int kill = 0; kill < KILLS; kill++) {
                for (ItemStack drop : MobDrops.drops(zombie, List.of(), 0, true, random)) assertTrue(drop.is(saplings) || drop.is(seeds), drop.toString());
            }
            Mob skeleton = EntityType.SKELETON.create(TestLevels.overworld(server));
            for (int kill = 0; kill < 200; kill++) {
                assertTrue(MobDrops.drops(skeleton, List.of(new ItemStack(Items.ARROW)), 0, false, random).getFirst().is(Items.ARROW));
            }
        }
    }

    @Test
    void withoutBooksZombieVillagersKeepTheirs(MinecraftServer server) {
        Mob villager = EntityType.ZOMBIE_VILLAGER.create(TestLevels.overworld(server));
        try (Setting.Restore junk = Server.MOBS_DROP_JUNK.set(false); Setting.Restore books = Server.MOBS_DROP_BOOK.set(false)) {
            assertTrue(MobDrops.drops(villager, List.of(), 0, true, RandomSource.create(3)).stream()
                    .allMatch(drop -> OldItems.find(OldItems.SMALL_THINGS, 13_000).contains(drop.getItem())
                            || OldItems.find(OldItems.SMALL_THINGS, 13_001).contains(drop.getItem())));
        }
        assertTrue(MobDrops.drops(villager, List.of(), 0, true, RandomSource.create(3)).size() >= 2);
    }

    @Test
    void withoutLeadIronStaysIron(MinecraftServer server) {
        Mob zombie = EntityType.ZOMBIE.create(TestLevels.overworld(server));
        try (Setting.Restore off = Server.MOBS_DROP_LEAD.set(false)) {
            assertTrue(MobDrops.drops(zombie, List.of(new ItemStack(Items.IRON_INGOT)), 0, false, RandomSource.create(1)).getFirst().is(Items.IRON_INGOT));
        }
    }

    @Test
    void withoutNameTagsNamedMobsKeepThem(MinecraftServer server) {
        Mob cow = EntityType.COW.create(TestLevels.overworld(server));
        cow.setCustomName(Component.literal("Bessie"));
        cow.setPersistenceRequired();
        try (Setting.Restore off = Server.MOBS_DROP_NAME.set(false)) {
            assertEquals(List.of(), MobDrops.drops(cow, List.of(), 0, true, RandomSource.create(1)));
        }
    }
}
