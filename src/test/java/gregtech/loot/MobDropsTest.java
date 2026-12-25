package gregtech.loot;

import gregtech.TestLevels;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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

@ExtendWith(EphemeralTestServerProvider.class)
class MobDropsTest {
    private static final int KILLS = 20_000;

    @Test
    void zombiesKilledByPlayersDropBagsAndJunk(MinecraftServer server) {
        LivingEntity zombie = mob(server, EntityType.ZOMBIE);
        Item saplings = OldItems.find(OldItems.SMALL_THINGS, 13_000).iterator().next();
        RandomSource random = RandomSource.create(1);
        double bags = 0;
        double flint = 0;
        double raisins = 0;
        Item pomeraisins = OldItems.find("gregtech:gt.multiitem.food", 101).iterator().next();
        for (int kill = 0; kill < KILLS; kill++) {
            List<ItemStack> drops = MobDrops.drops(zombie, List.of(), 0, true, random);
            bags += drops.stream().filter(stack -> stack.is(saplings)).count();
            flint += drops.stream().filter(stack -> stack.is(Items.FLINT)).count();
            raisins += drops.stream().filter(stack -> stack.is(pomeraisins)).count();
        }
        assertEquals(1 / 50.0, bags / KILLS, 0.004);
        // One in 144 kills has something rare, and a third of that is pomeraisins.
        assertEquals(1 / 432.0, raisins / KILLS, 0.0015);
        assertEquals(1 / 4.0, flint / KILLS, 0.015);
        assertTrue(MobDrops.drops(zombie, List.of(), 0, false, random).isEmpty());
    }

    @Test
    void zombiesLeaveLeadInsteadOfIron(MinecraftServer server) {
        List<ItemStack> drops = MobDrops.drops(mob(server, EntityType.ZOMBIE), List.of(new ItemStack(Items.IRON_INGOT)), 0, false, RandomSource.create(1));
        assertTrue(ItemStack.isSameItem(MaterialItemLookup.stack("ingot", MaterialCatalog.get().material("Lead"), 1), drops.getFirst()), drops.toString());
        List<ItemStack> golem = MobDrops.drops(mob(server, EntityType.IRON_GOLEM), List.of(new ItemStack(Items.IRON_INGOT)), 0, false, RandomSource.create(1));
        assertTrue(golem.getFirst().is(Items.IRON_INGOT));
    }

    @Test
    void farmsGetSticksInsteadOfToolsAndArrowsLoseTheirHeads(MinecraftServer server) {
        LivingEntity skeleton = mob(server, EntityType.SKELETON);
        assertTrue(MobDrops.drops(skeleton, List.of(new ItemStack(Items.WOODEN_SWORD)), 0, false, RandomSource.create(1)).getFirst().is(Items.STICK));
        assertEquals(2, MobDrops.drops(skeleton, List.of(new ItemStack(Items.STONE_AXE)), 0, false, RandomSource.create(1)).getFirst().getCount());
        assertTrue(MobDrops.drops(skeleton, List.of(new ItemStack(Items.WOODEN_SWORD)), 0, true, RandomSource.create(1)).getFirst().is(Items.WOODEN_SWORD));
        RandomSource random = RandomSource.create(2);
        double headless = 0;
        for (int kill = 0; kill < KILLS; kill++) {
            if (!MobDrops.drops(skeleton, List.of(new ItemStack(Items.ARROW, 2)), 0, false, random).getFirst().is(Items.ARROW)) headless++;
        }
        assertEquals(3 / 4.0, headless / KILLS, 0.015);
    }

    @Test
    void witchesLeaveCloudedBottles(MinecraftServer server) {
        Item clouded = OldItems.find("gregtech:gt.multiitem.bottles", 32_761).iterator().next();
        List<ItemStack> drops = MobDrops.drops(mob(server, EntityType.WITCH), List.of(), 3, true, RandomSource.create(5));
        assertTrue(drops.getFirst().is(clouded));
        assertTrue(drops.getFirst().getCount() >= 1 && drops.getFirst().getCount() <= 4);
    }

    @Test
    void namedMobsLeaveTheirNameTag(MinecraftServer server) {
        Mob cow = mob(server, EntityType.COW);
        cow.setCustomName(Component.literal("Bessie"));
        cow.setPersistenceRequired();
        ItemStack tag = MobDrops.drops(cow, List.of(), 0, true, RandomSource.create(1)).getLast();
        assertTrue(tag.is(Items.NAME_TAG));
        assertEquals("Bessie", tag.get(DataComponents.CUSTOM_NAME).getString());
    }

    private static <T extends Mob> T mob(MinecraftServer server, EntityType<T> type) {
        ServerLevel level = TestLevels.overworld(server);
        return type.create(level);
    }
}
