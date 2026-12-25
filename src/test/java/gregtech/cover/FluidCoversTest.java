package gregtech.cover;

import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pumps, drains and fluid filters. */
@ExtendWith(EphemeralTestServerProvider.class)
class FluidCoversTest {
    private static final String DRUM = "drum/stainless_steel";
    private static final int FULL = 50_000;

    private static BlockEntity fullDrum(CoverSite site, BlockPos pos, String fluid) {
        BlockEntity drum = site.place(pos, DRUM);
        assertEquals(FULL, site.tank(pos, null).fill(CoverSite.fluid(fluid, FULL), FluidAction.EXECUTE));
        return drum;
    }

    @Test
    void pumpsMoveTheirAmountOnceASecond(MinecraftServer server) {
        int[] amounts = {250, 1000, 4000, 16_000};
        List<String> tiers = List.of("ulv", "lv", "mv", "hv");
        for (int tier = 0; tier < tiers.size(); tier++) {
            int number = tier;
            CoverSite.on(server, site -> {
                BlockPos east = site.center().east();
                fullDrum(site, site.center(), "water");
                site.place(east, DRUM);
                site.click(site.center(), Direction.EAST, CoverSite.item("component/pump/" + tiers.get(number)));
                site.tick(0, 5);
                assertEquals(0, site.content(east).getAmount());
                site.tick(5, 1);
                assertEquals(amounts[number], site.content(east).getAmount());
                site.tick(6, 19);
                assertEquals(amounts[number], site.content(east).getAmount());
                site.tick(25, 1);
                assertEquals(2 * amounts[number], site.content(east).getAmount());
                assertEquals(FULL, site.content(east).getAmount() + site.content(site.center()).getAmount());
            });
        }
    }

    @Test
    void aScrewdriverTurnsAPumpAround(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockPos east = site.center().east();
            BlockEntity drum = site.place(site.center(), DRUM);
            fullDrum(site, east, "water");
            site.click(site.center(), Direction.EAST, CoverSite.item("component/pump/lv"));
            site.tick(0, 20);
            assertEquals(0, site.content(site.center()).getAmount());

            // While it pushes out, nothing else gets in there. The other sides stay as they are.
            IFluidHandler side = site.tank(site.center(), Direction.EAST);
            assertEquals(0, side.fill(CoverSite.fluid("water", 100), FluidAction.SIMULATE));
            assertEquals(100, site.tank(site.center(), Direction.WEST).fill(CoverSite.fluid("water", 100), FluidAction.SIMULATE));

            // Somebody has to be able to reach it, so the other drum goes away for a moment.
            site.click(site.center(), Direction.EAST, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertEquals(1, Covers.at(drum, Direction.EAST).design());
            site.tick(0, 20);
            assertEquals(1000, site.content(site.center()).getAmount());
            assertEquals(100, side.fill(CoverSite.fluid("water", 100), FluidAction.SIMULATE));
            assertTrue(side.drain(100, FluidAction.SIMULATE).isEmpty());
            assertTrue(side.drain(CoverSite.fluid("water", 100), FluidAction.SIMULATE).isEmpty());
        });
    }

    @Test
    void onPipesAPumpOnlyPullsIn(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity pipe = site.place(site.center(), "fluid_pipe/medium/bronze");
            assertTrue(Covers.install(pipe, Direction.EAST, CoverSite.item("component/pump/lv")));
            assertEquals(1, Covers.at(pipe, Direction.EAST).design());
            site.click(site.center(), Direction.EAST, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertEquals(1, Covers.at(pipe, Direction.EAST).design());
        });
    }

    @Test
    void aFilterLetsOneFluidPass(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), DRUM);
            site.click(site.center(), Direction.UP, CoverSite.item("cover/fluid_filter"));
            IFluidHandler side = site.tank(site.center(), Direction.UP);
            assertEquals(0, side.fill(CoverSite.fluid("water", 100), FluidAction.SIMULATE), "Nothing passes an empty one");

            ItemStack bucket = site.click(site.center(), Direction.UP, new ItemStack(Items.WATER_BUCKET));
            assertTrue(bucket.is(Items.WATER_BUCKET));
            assertEquals(100, side.fill(CoverSite.fluid("water", 100), FluidAction.EXECUTE));
            assertEquals(0, side.fill(CoverSite.fluid("lava", 100), FluidAction.SIMULATE));
            assertEquals(100, side.drain(100, FluidAction.SIMULATE).getAmount());

            site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertTrue(side.drain(100, FluidAction.SIMULATE).isEmpty(), "Now everything but water passes");
            site.click(site.center(), Direction.UP, new ItemStack(Items.LAVA_BUCKET));
            assertTrue(side.drain(100, FluidAction.SIMULATE).isEmpty(), "It is set already");

            // It keeps its setting when it is taken off, but not how it was turned.
            ItemStack taken = Covers.of(drum).remove(Direction.UP);
            assertTrue(Covers.install(drum, Direction.DOWN, taken));
            assertEquals(100, site.tank(site.center(), Direction.DOWN).drain(100, FluidAction.SIMULATE).getAmount());
            site.click(site.center(), Direction.DOWN, CoverSite.tool(GTTools.SOFT_HAMMER.get()));
            assertTrue(site.tank(site.center(), Direction.DOWN).drain(100, FluidAction.SIMULATE).isEmpty());
        });
    }

    @Test
    void aDrainTakesWholeBlocksButNotAgainstGravity(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), DRUM);
            for (Direction side : new Direction[] {Direction.EAST, Direction.UP}) {
                Covers.install(drum, side, CoverSite.item("cover/drain"));
                site.site().level.setBlockAndUpdate(site.center().relative(side), Blocks.LAVA.defaultBlockState());
            }
            site.tick(0, 6);
            assertEquals(2000, site.content(site.center()).getAmount());
            assertTrue(site.content(site.center()).is(GTFluids.get("lava")));
            assertTrue(site.site().level.getBlockState(site.center().east()).isAir());

            Covers.install(drum, Direction.DOWN, CoverSite.item("cover/drain"));
            site.site().level.setBlockAndUpdate(site.center().below(), Blocks.LAVA.defaultBlockState());
            site.tick(0, 20);
            assertEquals(2000, site.content(site.center()).getAmount());
            // Water does not go into a tank with lava, and then it has to stay.
            site.site().level.setBlockAndUpdate(site.center().east(), Blocks.WATER.defaultBlockState());
            site.tick(0, 20);
            assertFalse(site.site().level.getBlockState(site.center().east()).isAir());
        });
    }

    /** In the original it notices a new block at once, and otherwise looks once a second. */
    @Test
    void aDrainReactsToNewBlocks(MinecraftServer server) {
        CoverSite.on(server, site -> {
            Covers.install(site.place(site.center(), DRUM), Direction.EAST, CoverSite.item("cover/drain"));
            site.tick(6, 2);
            site.site().level.setBlockAndUpdate(site.center().east(), Blocks.WATER.defaultBlockState());
            assertEquals(0, site.content(site.center()).getAmount());
            site.tick(8, 1);
            assertEquals(1000, site.content(site.center()).getAmount());
        });
    }

    @Test
    void aDrainCatchesRain(MinecraftServer server) {
        CoverSite.on(server, site -> {
            Covers.install(site.place(site.center(), DRUM), Direction.UP, CoverSite.item("cover/drain"));
            site.tick(0, 100);
            assertEquals(0, site.content(site.center()).getAmount(), "The sun shines");
            site.site().level.setWeatherParameters(0, 6000, true, false);
            site.site().level.setRainLevel(1);
            try {
                site.tick(0, 100);
                float downfall = site.site().level.getBiome(site.center()).value().getModifiedClimateSettings().downfall();
                boolean rains = site.site().level.isRainingAt(site.center().above());
                assertEquals(rains ? (int) (downfall * 10_000) : 0, site.content(site.center()).getAmount());
                assertTrue(rains, "Otherwise this proves nothing");
                site.site().level.setBlockAndUpdate(site.center().above(3), Blocks.STONE.defaultBlockState());
                int before = site.content(site.center()).getAmount();
                site.tick(0, 100);
                assertEquals(before, site.content(site.center()).getAmount(), "There is a roof now");
            } finally {
                site.site().level.setWeatherParameters(6000, 0, false, false);
                site.site().level.setRainLevel(0);
            }
        });
    }
}
