package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTTools;
import gregtech.tool.fight.Blocking;
import gregtech.tool.fight.DeathMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fights with tools, and what tools do around the blocks they harvest. */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolFightsTest {
    @Test
    void killsHaveTheMessageOfTheTool(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.HARD_HAMMER.get()));
            Zombie zombie = EntityType.ZOMBIE.create(site.level);
            Component message = player.damageSources().playerAttack(player).getLocalizedDeathMessage(zombie);
            assertEquals(DeathMessages.key(12), ((TranslatableContents) message.getContents()).getKey());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            assertEquals("death.attack.player", ((TranslatableContents) player.damageSources().playerAttack(player).getLocalizedDeathMessage(zombie).getContents()).getKey());
        });
        // Every tool the original had has its message, and the sword the one that asks for one.
        for (var stats : OriginalToolStats.all().values()) assertTrue(stats.deathMessage != null && !stats.deathMessage.isEmpty(), stats.stats);
        assertEquals("Why is there no custom Death Message for this Tool?", OriginalToolStats.all().get(0).deathMessage);
    }

    @Test
    void blockingHalvesDamage(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.SWORD.get()));
            assertTrue(GTTools.SWORD.get().canBlock());
            assertFalse(GTTools.PICKAXE.get().canBlock());
            ServerPlayer enemy = TestPlayers.holding(site.level, ItemStack.EMPTY);
            player.gameMode.useItem(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            assertTrue(player.isUsingItem());
            // (1 + 9) / 2, before armour. Test players cannot be hurt, so this asks what the hit would do.
            assertEquals(5, Blocking.afterBlocking(player, player.damageSources().playerAttack(enemy), 9), 0.001);
            assertEquals(9, Blocking.afterBlocking(player, player.damageSources().magic(), 9), 0.001);
            player.stopUsingItem();
            assertEquals(9, Blocking.afterBlocking(player, player.damageSources().playerAttack(enemy), 9), 0.001);
        });
    }

    @Test
    void fireAspectThreeSmelts(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.PICKAXE.get().create(ToolMaterials.of("FierySteel", "Wood")));
            List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
            assertEquals(1, drops.size());
            assertTrue(drops.getFirst().getItem().is(Items.STONE), drops.getFirst().getItem().toString());
        });
    }

    @Test
    void axesGetSticksFromDeadBushes(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center().below(), Blocks.SAND.defaultBlockState());
            site.level.setBlockAndUpdate(site.center(), Blocks.DEAD_BUSH.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.AXE.get()));
            List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
            assertTrue(drops.stream().anyMatch(drop -> drop.getItem().getItem().toString().contains("dead")), drops.toString());
        });
    }

    @Test
    void leavesDecaySoonAfterTheLog(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos leaf = site.center().above(2);
            site.level.setBlock(leaf, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 7), Block.UPDATE_CLIENTS);
            site.level.setBlockAndUpdate(site.center(), Blocks.OAK_LOG.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.AXE.get()));
            player.setShiftKeyDown(true);
            player.gameMode.destroyBlock(site.center());
            PrimaryLevelData data = (PrimaryLevelData) site.level.getLevelData();
            long start = data.getGameTime();
            data.setGameTime(start + 101);
            NeoForge.EVENT_BUS.post(new LevelTickEvent.Post(() -> true, site.level));
            data.setGameTime(start);
            assertTrue(site.level.getBlockState(leaf).isAir(), site.level.getBlockState(leaf).toString());
        });
    }

    @Test
    void hammersProspect(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<String> messages = new ArrayList<>();
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.HARD_HAMMER.get()), messages::add);
            Block ironOre = GTOreBlocks.all().entrySet().stream().filter(type -> type.getKey().path().equals("ore/stone")).findFirst().orElseThrow()
                    .getValue().get(MaterialCatalog.get().material("Iron")).get();
            site.level.setBlockAndUpdate(site.center(), ironOre.defaultBlockState());
            assertEquals(InteractionResult.SUCCESS, hit(site, player, site.center()));
            assertEquals(List.of("Iron Ore!"), messages);

            messages.clear();
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            assertEquals(InteractionResult.SUCCESS, hit(site, player, site.center()));
            // What lies behind is told instead of "No traces of Ore found".
            assertEquals(List.of("There is an Air Pocket behind this Rock"), messages);

            messages.clear();
            for (int i = 1; i <= 5; i++) site.level.setBlockAndUpdate(site.center().below(i), Blocks.STONE.defaultBlockState());
            site.level.setBlockAndUpdate(site.center().below(2), Blocks.GRANITE.defaultBlockState());
            hit(site, player, site.center());
            assertEquals("Material is changing behind this Rock", messages.getFirst());
            assertTrue(ToolWear.current(player.getMainHandItem()) > 0);
        });
    }

    @Test
    void weakEndermenStay(MinecraftServer server) {
        TestSite.on(server, site -> {
            EnderMan enderman = EntityType.ENDERMAN.create(site.level);
            enderman.setPos(Vec3.atBottomCenterOf(site.center()));
            assertFalse(EventHooks.onEnderTeleport(enderman, 0, 0, 0).isCanceled());
            enderman.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
            assertTrue(EventHooks.onEnderTeleport(enderman, 0, 0, 0).isCanceled());
        });
    }

    private static InteractionResult hit(TestSite site, ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        return player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static ItemStack steel(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }
}
