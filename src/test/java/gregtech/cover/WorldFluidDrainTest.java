package gregtech.cover;

import gregtech.TestPlayers;
import gregtech.fluid.world.FiniteFluidBlock;
import gregtech.fluid.world.WorldFluidBlock;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.machine.tank.MeasuringPotItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drains and measuring pots in the fluids that lie in the world. */
@ExtendWith(EphemeralTestServerProvider.class)
class WorldFluidDrainTest {
    @Test
    void theSeaNeverRunsDry(MinecraftServer server) {
        for (WorldFluidKind kind : new WorldFluidKind[] {WorldFluidKind.SEA, WorldFluidKind.RIVER, WorldFluidKind.SWAMP}) {
            CoverSite.on(server, site -> {
                BlockPos front = site.center().east();
                site.site().level.setBlockAndUpdate(front, kind.block().defaultBlockState());
                Covers.install(site.place(site.center(), "drum/tungsten"), Direction.EAST, CoverSite.item("cover/drain"));
                site.tick(5, 1);
                assertEquals(16_000, site.content(site.center()).getAmount(), kind.toString());
                assertTrue(site.content(site.center()).is(CoverSite.fluid(kind == WorldFluidKind.RIVER ? "water" : kind.fluidName(), 1).getFluid()));
                assertTrue(site.site().level.getBlockState(front).is(kind.block()));
            });
        }
    }

    @Test
    void oilIsTakenToTheLastDrop(MinecraftServer server) {
        CoverSite.on(server, site -> {
            for (Direction side : new Direction[] {Direction.UP, Direction.DOWN}) {
                for (WorldFluidKind kind : new WorldFluidKind[] {WorldFluidKind.LIGHT_OIL, WorldFluidKind.NATURAL_GAS}) {
                    BlockPos front = site.center().relative(side);
                    site.site().level.setBlockAndUpdate(front, ((FiniteFluidBlock) kind.block()).withAmount(11));
                    Covers.install(site.place(site.center(), "drum/stainless_steel"), side, CoverSite.item("cover/drain"));
                    site.tick(5, 1);
                    boolean flowsIn = (side == Direction.UP) != kind.isGas();
                    assertEquals(flowsIn ? 11 * 125 : 0, site.content(site.center()).getAmount(), side + " " + kind);
                    site.site().level.removeBlock(front, false);
                    site.site().level.removeBlock(site.center(), false);
                }
            }
        });
    }

    @Test
    void aMeasuringPotScoops(MinecraftServer server) {
        CoverSite.on(server, site -> {
            for (WorldFluidKind kind : WorldFluidKind.values()) {
                if (kind.isGas()) continue;
                BlockPos pos = site.center();
                var full = (WorldFluidBlock) kind.block();
                site.site().level.setBlockAndUpdate(pos, full instanceof FiniteFluidBlock finite ? finite.withAmount(8) : full.defaultBlockState());
                ServerPlayer player = TestPlayers.holding(site.site().level, CoverSite.item("measuring_pot/ceramic"));
                player.moveTo(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 0, 90);
                player.getMainHandItem().use(site.site().level, player, InteractionHand.MAIN_HAND);
                assertEquals(1000, MeasuringPotItem.fluidAccess(player.getMainHandItem()).getFluidInTank(0).getAmount(), kind.toString());
                assertEquals(full.isEndless(), site.site().level.getBlockState(pos).is(full), kind.toString());
            }
        });
        TestPlayers.dismissAll();
    }
}
