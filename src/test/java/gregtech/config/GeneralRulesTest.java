package gregtech.config;

import gregtech.TestPlayers;
import gregtech.config.GTConfig.Server;
import gregtech.machine.Lighters;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerDestroyItemEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The general settings that change how the world behaves, each with a value other than its default. */
@ExtendWith(EphemeralTestServerProvider.class)
class GeneralRulesTest {
    @Test
    void miningCanTakeLonger(MinecraftServer server) {
        var ore = GTOreBlocks.all().values().iterator().next().get(MaterialCatalog.get().material("Copper")).get().defaultBlockState();
        assertEquals(1, GeneralRules.slowdown(Blocks.STONE.defaultBlockState()));
        assertEquals(1, GeneralRules.slowdown(ore));
        assertEquals(100, GeneralRules.slowdown(Blocks.SPAWNER.defaultBlockState()));
        try (Setting.Restore sand = Server.HARDNESS_SAND.set(4); Setting.Restore rock = Server.HARDNESS_ROCK.set(2);
             Setting.Restore ores = Server.HARDNESS_ORES.set(3); Setting.Restore spawners = Server.HARDER_SPAWNERS.set(false)) {
            assertEquals(2, GeneralRules.slowdown(Blocks.STONE.defaultBlockState()));
            assertEquals(2, GeneralRules.slowdown(Blocks.NETHERRACK.defaultBlockState()));
            assertEquals(4, GeneralRules.slowdown(Blocks.SAND.defaultBlockState()));
            assertEquals(4, GeneralRules.slowdown(Blocks.GRAVEL.defaultBlockState()));
            assertEquals(3, GeneralRules.slowdown(ore));
            assertEquals(3, GeneralRules.slowdown(Blocks.IRON_ORE.defaultBlockState()));
            assertEquals(1, GeneralRules.slowdown(Blocks.OAK_PLANKS.defaultBlockState()));
            assertEquals(1, GeneralRules.slowdown(Blocks.SPAWNER.defaultBlockState()));
        }
    }

    @Test
    void spawnersStandExplosionsByDefault(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, Blocks.SPAWNER.defaultBlockState());
            site.level.explode(null, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 4, Level.ExplosionInteraction.BLOCK);
            assertTrue(site.level.getBlockState(pos).is(Blocks.SPAWNER));
            try (Setting.Restore off = Server.BLAST_RESISTANT_SPAWNERS.set(false)) {
                site.level.explode(null, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 4, Level.ExplosionInteraction.BLOCK);
            }
            assertTrue(site.level.getBlockState(pos).isAir());
        });
    }

    @Test
    void gravelCanKeepItsFlint(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<ItemEntity> drops = new ArrayList<>(List.of(new ItemEntity(site.level, 0, 0, 0, new ItemStack(Items.FLINT))));
            GeneralRules.replaceFlint(Blocks.GRAVEL.defaultBlockState(), drops);
            assertTrue(drops.getFirst().getItem().is(Items.FLINT));
            try (Setting.Restore on = Server.GRAVEL_WITHOUT_FLINT.set(true)) {
                GeneralRules.replaceFlint(Blocks.GRAVEL.defaultBlockState(), drops);
            }
            assertTrue(drops.getFirst().getItem().is(Items.GRAVEL));
        });
    }

    @Test
    void itemsCanLieLonger(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemEntity normal = new ItemEntity(site.level, 8, 200, 8, new ItemStack(Items.DIRT));
            site.level.addFreshEntity(normal);
            assertEquals(6000, normal.lifespan);
            try (Setting.Restore longer = Server.ITEM_DESPAWN_TIME.set(24000)) {
                ItemEntity item = new ItemEntity(site.level, 8, 200, 8, new ItemStack(Items.DIRT));
                site.level.addFreshEntity(item);
                assertEquals(24000, item.lifespan);
            }
        });
    }

    @Test
    void brokenToolsTireThePlayer(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            player.setGameMode(GameType.SURVIVAL);
            NeoForge.EVENT_BUS.post(new PlayerDestroyItemEvent(player, new ItemStack(Items.IRON_PICKAXE), null));
            assertTrue(player.hasEffect(MobEffects.DIG_SLOWDOWN));
            assertEquals(2, player.getEffect(MobEffects.WEAKNESS).getAmplifier());
            player.removeAllEffects();
            try (Setting.Restore off = Server.TOOL_BREAK_FATIGUE.set(false)) {
                NeoForge.EVENT_BUS.post(new PlayerDestroyItemEvent(player, new ItemStack(Items.IRON_PICKAXE), null));
            }
            assertFalse(player.hasEffect(MobEffects.DIG_SLOWDOWN));
        });
    }

    @Test
    void toolsOfThisModTireAsWell(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (boolean on : new boolean[] {true, false}) {
                ItemStack hammer = GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Steel", "Wood"));
                ServerPlayer player = TestPlayers.holding(site.level, hammer);
                try (Setting.Restore restore = Server.TOOL_BREAK_FATIGUE.set(on)) {
                    ToolWear.addAndBreak(hammer, ToolWear.maximum(hammer), player);
                }
                assertTrue(hammer.isEmpty());
                assertEquals(on, player.hasEffect(MobEffects.DIG_SLOWDOWN));
            }
        });
    }

    @Test
    void aFullInventoryMakesHungry(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            assertEquals(1, GeneralRules.inventoryWeight(player));
            for (int slot = 0; slot < 36; slot++) player.getInventory().items.set(slot, new ItemStack(Items.COBBLESTONE, 64));
            assertEquals((64 + 36 * 64) / 666F, GeneralRules.inventoryWeight(player), 1e-4);
            player.setGameMode(GameType.SURVIVAL);
            float before = player.getFoodData().getExhaustionLevel();
            player.tickCount = GeneralRules.HUNGER_OFFSET;
            try (Setting.Restore off = Server.AFK_HUNGER.set(false)) {
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            }
            assertEquals(before, player.getFoodData().getExhaustionLevel());
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            assertTrue(player.getFoodData().getExhaustionLevel() > before);
        });
    }

    @Test
    void crowdsHurtThemselves(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<Cow> cows = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                Cow cow = EntityType.COW.create(site.level);
                cow.moveTo(8.5, 201, 8.5);
                site.level.addFreshEntity(cow);
                cows.add(cow);
            }
            try (Setting.Restore more = Server.ENTITY_CRAMMING.set(10)) {
                GeneralRules.cram(cows.getFirst(), Server.ENTITY_CRAMMING.get());
            }
            assertEquals(cows.getFirst().getMaxHealth(), cows.getFirst().getHealth());
            GeneralRules.cram(cows.getFirst(), Server.ENTITY_CRAMMING.get());
            assertEquals(cows.getFirst().getMaxHealth() - 2, cows.getFirst().getHealth());
        });
    }

    @Test
    void spawningIsLimited(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos spawn = site.level.getSharedSpawnPos();
            BlockPos near = new BlockPos(spawn.getX() + 10, site.level.getSeaLevel(), spawn.getZ());
            BlockPos bottom = near.atY(site.level.getMinBuildHeight());
            BlockState before = site.level.getBlockState(bottom);
            site.level.setBlockAndUpdate(bottom, Blocks.BEDROCK.defaultBlockState());
            assertTrue(GeneralRules.denies(site.level, EntityType.COW, near));
            site.level.setBlockAndUpdate(bottom, Blocks.AIR.defaultBlockState());
            assertFalse(GeneralRules.denies(site.level, EntityType.COW, near), "Not above nothing but air");
            site.level.setBlockAndUpdate(bottom, Blocks.BEDROCK.defaultBlockState());
            assertTrue(GeneralRules.denies(site.level, EntityType.BAT, site.center()));
            try (Setting.Restore zone = Server.SPAWN_ZONE_PROTECTION.set(false); Setting.Restore bats = Server.SPAWN_NO_BATS.set(false)) {
                assertFalse(GeneralRules.denies(site.level, EntityType.COW, near));
                site.level.setBlockAndUpdate(bottom, before);
                assertFalse(GeneralRules.denies(site.level, EntityType.BAT, site.center()));
                assertFalse(GeneralRules.denies(site.level, EntityType.ZOMBIE, site.center(), 0));
                assertTrue(GeneralRules.denies(site.level, EntityType.ZOMBIE, site.center(), 3));
                assertFalse(GeneralRules.denies(site.level, EntityType.COW, site.center(), 3));
                try (Setting.Restore dark = Server.SPAWN_HOSTILES_ONLY_IN_DARKNESS.set(false)) {
                    assertFalse(GeneralRules.denies(site.level, EntityType.ZOMBIE, site.center(), 3));
                }
            }
        });
    }

    @Test
    void flintAndSteelCanAlwaysWork(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.FLINT_AND_STEEL));
            player.setGameMode(GameType.SURVIVAL);
            int failures = 0;
            for (int i = 0; i < 200; i++) {
                if (Lighters.failsToSpark(new ItemStack(Items.FLINT_AND_STEEL), site.level, player, InteractionHand.MAIN_HAND)) failures++;
            }
            assertEquals(0.7, failures / 200.0, 0.12);
            try (Setting.Restore always = Server.FLINT_AND_STEEL_CHANCE.set(100)) {
                for (int i = 0; i < 200; i++) assertFalse(Lighters.failsToSpark(new ItemStack(Items.FLINT_AND_STEEL), site.level, player, InteractionHand.MAIN_HAND));
            }
        });
    }

    @Test
    void playersCanBeForcedIntoAdventure(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            player.setGameMode(GameType.SURVIVAL);
            player.tickCount = GeneralRules.ADVENTURE_INTERVAL;
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            assertEquals(GameType.SURVIVAL, player.gameMode.getGameModeForPlayer());
            try (Setting.Restore on = Server.FORCE_ADVENTURE_MODE.set(true); Setting.Restore kit = Server.ADVENTURE_MODE_KIT.set(true)) {
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            }
            assertEquals(GameType.ADVENTURE, player.gameMode.getGameModeForPlayer());
            assertEquals(12, player.getInventory().countItem(Items.FLINT));
            assertEquals(8, AdventureMode.kit(0).size());
        });
    }
}
