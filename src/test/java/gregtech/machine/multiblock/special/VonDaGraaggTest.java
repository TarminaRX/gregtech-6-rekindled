package gregtech.machine.multiblock.special;

import gregtech.block.RockShape;
import gregtech.block.RockTypes;
import gregtech.config.GTConfig;
import gregtech.config.Setting;
import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class VonDaGraaggTest {
    private static final int GENERATOR = 17996;

    private static VonDaGraaggBlockEntity build(MultiblockSite site) {
        var generator = site.build(GENERATOR, site.center(), Direction.DOWN, VonDaGraaggBlockEntity.class);
        assertTrue(generator.formation().isFormed());
        return generator;
    }

    /** Asks the way the game does before a creature appears. */
    private static boolean canSpawn(MultiblockSite site, BlockPos pos, MobSpawnType reason) {
        Mob creature = EntityType.ZOMBIE.create(site.level());
        creature.moveTo(Vec3.atBottomCenterOf(pos));
        var event = new MobSpawnEvent.PositionCheck(creature, site.level(), reason, null);
        // The site lies close to the world spawn, where nothing spawns by itself with the original's settings.
        try (Setting.Restore everywhere = GTConfig.Server.SPAWN_ZONE_PROTECTION.set(false)) {
            return NeoForge.EVENT_BUS.post(event).getResult() != MobSpawnEvent.PositionCheck.Result.FAIL;
        }
    }

    private static boolean canSpawn(MultiblockSite site, BlockPos pos) {
        return canSpawn(site, pos, MobSpawnType.NATURAL);
    }

    @Test
    void itsReachFollowsThePowerInEachTick(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var generator = build(site);
            BlockPos base = site.center().offset(2, 1, 1);
            assertNull(site.energy(site.center().above(6), Direction.UP), "Only the base takes electricity");
            assertTrue(site.energy(site.center(), Direction.DOWN).takes(EnergyType.ELECTRICITY));
            assertTrue(canSpawn(site, site.center().east(3)), "It has not run yet");
            for (long[] powerAndReach : new long[][] {{1_600, 100}, {255, 0}, {256, 16}, {4_096, 255}, {0, 0}}) {
                site.energy(base, Direction.EAST).insert(EnergyType.ELECTRICITY, powerAndReach[0], 1, false);
                site.site().tick(1, generator);
                int reach = (int) powerAndReach[1];
                assertEquals(reach, generator.process().range());
                assertEquals(reach == 0, canSpawn(site, site.center().offset(reach, -50, -reach)));
                assertTrue(canSpawn(site, site.center().offset(reach + 1, 0, 0)));
            }
            // What is too much for one tick is there in the next.
            site.energy(base, Direction.EAST).insert(EnergyType.ELECTRICITY, 32_768, 1, false);
            for (int tick = 0; tick < 8; tick++) {
                site.site().tick(1, generator);
                assertEquals(255, generator.process().range());
            }
            site.site().tick(1, generator);
            assertEquals(0, generator.process().range());
        });
    }

    @Test
    void someCreaturesComeAllTheSame(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var generator = build(site);
            site.energy(site.center().east(), Direction.EAST).insert(EnergyType.ELECTRICITY, 4_096, 1, false);
            site.site().tick(1, generator);
            BlockPos pos = site.center().offset(5, 0, 5);
            assertFalse(canSpawn(site, pos));
            assertTrue(canSpawn(site, pos, MobSpawnType.SPAWNER));
            assertTrue(canSpawn(site, pos, MobSpawnType.CHUNK_GENERATION));
            for (var mossy : List.of(Blocks.MOSSY_COBBLESTONE, GTRocks.rocks().get(RockTypes.get("Basalt")).get(RockShape.MOSSY_COBBLESTONE).get())) {
                for (int up : new int[] {-5, 5}) {
                    site.level().setBlockAndUpdate(pos.above(up), mossy.defaultBlockState());
                    assertTrue(canSpawn(site, pos));
                    site.level().removeBlock(pos.above(up), false);
                    assertFalse(canSpawn(site, pos));
                }
            }

            ServerPlayer player = site.player(GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Steel", "Steel")));
            BlockPos part = site.center().above(7);
            player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(part), Direction.UP, part, false)));
            assertEquals(List.of("Square Radius: 255m of 256m"), site.messages());

            site.level().removeBlock(site.center().above(6).east(), false);
            site.site().tick(1, generator);
            assertTrue(canSpawn(site, pos), "It is not complete");
            site.level().removeBlock(site.center(), false);
            assertTrue(canSpawn(site, pos));
        });
    }
}
