package gregtech.machine.rotation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CrankTest {
    /** One click is enough, until the player clicks something else. */
    @Test
    void aPlayerTurnsItUntilTheyDoSomethingElse(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos pos = site.center();
            AxleBlockEntity axle = site.row(pos.east(), Direction.EAST, 1, "small/wood_treated")[0];
            RotationEngineBlockEntity engine = site.machine(pos.east(2), "engine/rotation/wood_treated", Direction.UP, RotationEngineBlockEntity.class);
            site.build("crank", axle.getBlockPos(), Direction.WEST);
            CrankBlockEntity crank = (CrankBlockEntity) site.site().level.getBlockEntity(pos);
            assertEquals(Direction.EAST, crank.getBlockState().getValue(CrankBlock.FACING));
            site.site().tick(20, crank, axle);
            assertFalse(isActive(site));

            ServerPlayer player = site.player(ItemStack.EMPTY);
            click(site, player, pos);
            assertTrue(isActive(site));
            for (int tick = 0; tick < 100; tick++) {
                site.site().tick(1, crank, axle, engine);
                assertTrue(isActive(site));
            }
            assertEquals(16, axle.energyLastTick());
            assertTrue(engine.process().isActive());
            assertTrue(player.getFoodData().getExhaustionLevel() > 2);

            click(site, player, axle.getBlockPos());
            site.site().tick(2, crank, axle);
            assertFalse(isActive(site));
            assertEquals(0, axle.energyLastTick());
        });
    }

    @Test
    void potionsAndDistanceMatter(MinecraftServer server) {
        RotationSite.on(server, site -> {
            AxleBlockEntity axle = site.row(site.center().east(), Direction.EAST, 1, "medium/bronze")[0];
            CrankBlockEntity crank = site.machine(site.center(), "crank", Direction.EAST, CrankBlockEntity.class);
            var end = site.machine(site.center().east(2), "engine/rotation/steel", Direction.UP, RotationEngineBlockEntity.class);
            site.site().tick(1, axle);
            ServerPlayer player = site.player(ItemStack.EMPTY);
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1_000, 1));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1_000, 0));
            click(site, player, site.center());
            for (int tick = 0; tick < 5; tick++) site.site().tick(1, crank, axle, end);
            assertEquals(2 * 32, axle.energyLastTick(), "Strength II doubles the speed, and Haste I the power");

            player.setPos(Vec3.atCenterOf(site.center()).add(6.1, 0, 0));
            site.site().tick(1, crank);
            assertFalse(isActive(site));
        });
    }

    /** Lamps next to the block it hangs on, but not next to the crank itself. */
    @Test
    void itPowersTheBlockItHangsOn(MinecraftServer server) {
        RotationSite.on(server, site -> {
            var level = site.site().level;
            BlockPos pos = site.center();
            level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos.east(2), Blocks.REDSTONE_LAMP.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.REDSTONE_LAMP.defaultBlockState());
            site.machine(pos, "crank", Direction.EAST, CrankBlockEntity.class);
            click(site, site.player(ItemStack.EMPTY), pos);
            assertTrue(level.getBlockState(pos.east(2)).getValue(RedstoneLampBlock.LIT));
            assertFalse(level.getBlockState(pos.above()).getValue(RedstoneLampBlock.LIT));
        });
    }

    @Test
    void aVillagerWhoseHeadIsInItTurnsIt(MinecraftServer server) {
        RotationSite.on(server, site -> {
            CrankBlockEntity crank = site.machine(site.center(), "crank", Direction.EAST, CrankBlockEntity.class);
            Villager villager = new Villager(EntityType.VILLAGER, site.site().level);
            villager.setPos(Vec3.atBottomCenterOf(site.center().below()));
            site.site().level.addFreshEntity(villager);
            site.site().tick(3, crank);
            assertTrue(isActive(site));
            villager.discard();
            site.site().tick(1, crank);
            assertFalse(isActive(site));
        });
    }

    private static boolean isActive(RotationSite site) {
        return site.site().level.getBlockState(site.center()).getValue(CrankBlock.ACTIVE);
    }

    private static void click(RotationSite site, ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, site.site().level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }
}
