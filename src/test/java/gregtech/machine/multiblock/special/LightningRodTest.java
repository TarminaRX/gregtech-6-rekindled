package gregtech.machine.multiblock.special;

import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.multiblock.MultiblockSite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lightning rods of different heights in all kinds of weather. */
@ExtendWith(EphemeralTestServerProvider.class)
class LightningRodTest {
    private static final int ROD = 17998;
    private static final int ROD_PART = 18104;
    private static final int SITE_HEIGHT = 200;

    /** Always the smallest number, so that everything that can happen does. */
    private static final RandomSource LUCKY = new LegacyRandomSource(0) {
        @Override
        public int nextInt(int bound) {
            return 0;
        }
    };

    private static void test(MinecraftServer server, int lowest, int highest, Consumer<MultiblockSite> test) {
        SpecialSite.on(server, new BlockPos(-4, lowest - SITE_HEIGHT, -4), new BlockPos(4, highest - SITE_HEIGHT, 4), site -> {
            try {
                test.accept(site);
            } finally {
                setWeather(site.level(), 0, 0);
            }
        });
    }

    private static void setWeather(ServerLevel level, float rain, float thunder) {
        level.setRainLevel(rain);
        level.setThunderLevel(thunder);
    }

    private static LightningRodBlockEntity build(MultiblockSite site, BlockPos pos, int rods) {
        for (int i = 0; i < rods; i++) site.put(pos.above(5 + i), ROD_PART);
        var rod = site.build(ROD, pos, Direction.DOWN, LightningRodBlockEntity.class);
        assertTrue(rod.formation().isFormed());
        assertEquals(rods, rod.rods());
        return rod;
    }

    private static List<BlockPos> strikesDuring(MultiblockSite site, Runnable action) {
        List<BlockPos> strikes = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> listener = event -> {
            if (event.getLevel() != site.level() || !(event.getEntity() instanceof LightningBolt bolt)) return;
            strikes.add(bolt.blockPosition());
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        try {
            action.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        return strikes;
    }

    @Test
    void theRodCanHaveAnyLength(MinecraftServer server) {
        test(server, 100, 319, site -> {
            BlockPos pos = site.center().atY(100);
            var rod = build(site, pos, 0);
            site.put(pos.above(5), ROD_PART);
            assertTrue(rod.formation().isFormed());
            assertEquals(1, rod.rods(), "It touches the machine");
            for (int i = 6; i <= 219; i++) site.put(pos.above(i), ROD_PART);
            rod.formation().check();
            assertEquals(215, rod.rods(), "Up to the top of the world");
            BlockPos tip = pos.above(219);
            assertEquals(pos, site.part(tip).target());

            // A gap ends it, and what is above is free.
            site.level().removeBlock(pos.above(50), false);
            assertTrue(rod.formation().isFormed());
            assertEquals(45, rod.rods());
            assertNull(site.part(tip).target());
            assertNull(site.part(pos.above(51)).target());
            assertEquals(pos, site.part(pos.above(49)).target());

            // A rod part that is loaded and used before its machine has ticked stays with it.
            rod = (LightningRodBlockEntity) site.reload(pos);
            site.reload(pos.above(49));
            assertEquals(rod, site.part(pos.above(49)).main());

            site.level().removeBlock(pos.above(2).north(), false);
            assertFalse(rod.formation().isFormed());
        });
    }

    @Test
    void lightningHitsTheTipInBadWeather(MinecraftServer server) {
        test(server, 90, 319, site -> {
            BlockPos pos = site.center().atY(95);
            var rod = build(site, pos, 4);
            rod.useRandom(LUCKY);
            setWeather(site.level(), 1, 1);
            assertEquals(List.of(), strikesDuring(site, () -> site.site().tick(20, rod)), "95 and 4 are not enough");
            site.put(pos.above(9), ROD_PART);
            setWeather(site.level(), 0, 0);
            assertEquals(List.of(), strikesDuring(site, () -> site.site().tick(20, rod)), "Fine weather");
            site.level().setBlockAndUpdate(pos.atY(319), Blocks.GLASS.defaultBlockState());
            setWeather(site.level(), 1, 0);
            assertEquals(List.of(), strikesDuring(site, () -> site.site().tick(20, rod)), "Something is above");
            site.level().removeBlock(pos.atY(319), false);
            assertEquals(List.of(pos.above(9)), strikesDuring(site, () -> site.site().tick(1, rod)));
            assertEquals(589_824_000, rod.process().energy());

            // Nobody takes anything, so one packet in every tick is lost, and no other lightning comes before it is empty.
            assertEquals(List.of(), strikesDuring(site, () -> site.site().tick(10, rod)));
            assertEquals(589_824_000 - 10 * 32_768, rod.process().energy());
            var again = (LightningRodBlockEntity) site.reload(pos);
            assertEquals(589_824_000 - 10 * 32_768, again.process().energy());
            // Without one of its walls it loses everything.
            site.level().removeBlock(pos.east(), false);
            site.site().tick(1, again);
            assertEquals(0, again.process().energy());
        });
    }

    @Test
    void whateverIsBelowGetsUpToSixteenPackets(MinecraftServer server) {
        test(server, 90, 319, site -> {
            BlockPos pos = site.center().atY(100);
            var rod = build(site, pos, 3);
            rod.useRandom(LUCKY);
            setWeather(site.level(), 1, 1);
            // A generator takes whatever it gets, no matter how much.
            var taker = site.main(17996, pos.below(), Direction.DOWN, VonDaGraaggBlockEntity.class);
            strikesDuring(site, () -> site.site().tick(1, rod));
            setWeather(site.level(), 0, 0);
            for (int tick = 1; tick <= 1_125; tick++) {
                site.site().tick(1, rod);
                assertEquals(589_824_000L - tick * 16L * 32_768, rod.process().energy());
                assertEquals(tick * 16L * 32_768, taker.process().energy());
            }
            assertEquals(0, rod.process().energy());
        });
    }

    @Test
    void newRodsAreFoundWhenItRains(MinecraftServer server) {
        test(server, 90, 319, site -> {
            var rod = build(site, site.center().atY(100), 1);
            // The first tick always looks.
            site.site().tick(1, rod);
            // Like this, the part does not tell anybody that it is there.
            site.level().captureBlockSnapshots = true;
            site.put(rod.getBlockPos().above(6), ROD_PART);
            site.level().captureBlockSnapshots = false;
            site.level().capturedBlockSnapshots.clear();
            site.site().tick(1_198, rod);
            assertEquals(1, rod.rods());
            setWeather(site.level(), 1, 0);
            site.site().tick(300, rod);
            assertEquals(1, rod.rods());
            site.site().tick(1, rod);
            assertEquals(2, rod.rods());
        });
    }

    @Test
    void neighboursShareTheLightning(MinecraftServer server) {
        test(server, 90, 319, site -> {
            var rod = build(site, site.center().atY(100), 1);
            // Only one that has a rod, or had one, counts.
            var other = site.main(ROD, site.center().atY(150).east(3), Direction.DOWN, LightningRodBlockEntity.class);
            site.site().tick(1, rod, other);
            assertEquals(0, rod.rivals());
            assertEquals(1, other.rivals());
            site.level().removeBlock(rod.getBlockPos(), false);
            assertEquals(0, other.rivals());
        });
    }

    @Test
    void wiresDoNotReachIt(MinecraftServer server) {
        test(server, 90, 319, site -> {
            var rod = build(site, site.center().atY(100), 1);
            assertNull(site.energy(rod.getBlockPos(), Direction.DOWN));
            var heater = site.site().place(rod.getBlockPos().below(), "heater/electric/lv", ElectricConverterBlockEntity.class);
            site.site().tick(5, rod);
            assertEquals(0, heater.process().energy());
        });
    }
}
