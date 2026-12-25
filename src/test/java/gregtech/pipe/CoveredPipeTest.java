package gregtech.pipe;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.cover.Covers;
import gregtech.registry.GTCovers;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What covers change about the flow in pipes. */
@ExtendWith(EphemeralTestServerProvider.class)
class CoveredPipeTest {
    private static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(GregTech.id(path)).orElseThrow());
    }

    /** The original only stops what a cover keeps back. A plate lets pipes flow as before. */
    @Test
    void platesDoNotDisturbTheFlow(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(2, "medium/bronze");
            assertTrue(Covers.install(row[0], Direction.EAST, item("plate/bronze")));
            PipeSite.fill(row[0], "steam", 900);
            site.tick(1);
            assertEquals(450, row[1].amountIn(0));
        });
    }

    @Test
    void aFilterBetweenPipesKeepsBackWhatItShould(MinecraftServer server) {
        for (int covered = 0; covered < 2; covered++) {
            int end = covered;
            PipeSite.on(server, site -> {
                FluidPipeBlockEntity[] row = site.row(2, "medium/bronze");
                Direction side = end == 0 ? Direction.EAST : Direction.WEST;
                assertTrue(Covers.install(row[end], side, item("cover/fluid_filter")));
                PipeSite.fill(row[0], "water", 900);
                site.tick(3);
                assertEquals(0, row[1].amountIn(0), "Nothing passes an empty one");
                Covers.of(row[end]).at(side).stack().set(GTCovers.FILTERED_FLUID, GTFluids.get("water"));
                site.tick(1);
                assertEquals(450, row[1].amountIn(0), "The same as without it");
            });
        }
    }

    /** A pump on a pipe only pulls in, so the pipe must not push it all back. */
    @Test
    void aPumpFillsAPipeForGood(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/bronze", Direction.EAST);
            BlockPos drum = site.center().east();
            site.site().level.setBlockAndUpdate(drum, BuiltInRegistries.BLOCK.get(GregTech.id("drum/bronze")).defaultBlockState());
            assertTrue(Covers.install(pipe, Direction.EAST, item("component/pump/ulv")));
            PipeSite.fill(pipe, "water", 500);
            site.tick(5);
            assertEquals(500, pipe.amountIn(0));
        });
    }

    @Test
    void whoeverHoldsACoverReachesAllSides(MinecraftServer server) {
        PipeSite.on(server, site -> {
            site.place(site.center(), "medium/bronze");
            CollisionContext plate = CollisionContext.of(TestPlayers.holding(site.site().level, item("plate/bronze")));
            CollisionContext stick = CollisionContext.of(TestPlayers.holding(site.site().level, new ItemStack(Items.STICK)));
            assertTrue(Block.isShapeFullBlock(site.state(site.center()).getShape(site.site().level, site.center(), plate)));
            assertFalse(Block.isShapeFullBlock(site.state(site.center()).getShape(site.site().level, site.center(), stick)));
        });
    }
}
