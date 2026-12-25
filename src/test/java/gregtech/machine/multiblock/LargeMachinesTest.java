package gregtech.machine.multiblock;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The first large machines at work, tick by tick, with everything around them that they need. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargeMachinesTest {
    private static final int COKE_OVEN = 17000;
    private static final int TOWER = 17101;
    private static final int COLD_TOWER = 17111;

    /** One batch of oil takes 64 HU for 128 ticks. */
    private static final int OIL_HEAT = 64 * 128;
    private static final int AIR_COLD = 64 * 64;

    @Test
    void heatFromBelowSplitsOilByHeight(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                site.clear();
                BlockPos pos = site.center();
                var tower = site.build(TOWER, pos, front, LargeMachineBlockEntity.class);
                Outside outside = Outside.of(site, pos, front);
                // Below a corner. Any transmitter will do.
                BlockPos boxPos = pos.below(2).relative(front.getClockWise());
                var box = site.site().place(boxPos, "burning_box/solid_dense/steel", SolidBurningBoxBlockEntity.class);
                box.inventory().setStackInSlot(0, new ItemStack(Items.COAL, 64));
                site.level().setBlockAndUpdate(boxPos, site.state(boxPos).setValue(SolidBurningBoxBlock.LIT, true));
                BlockPos bottom = pos.relative(front.getOpposite()).relative(front.getClockWise());
                assertEquals(50, site.fill(bottom, front.getClockWise(), "oil", 50));

                int first = ticksUntil(site, () -> !outside.fluids().isEmpty(), OIL_HEAT / 128 + 10, box, tower);
                assertTrue(first >= OIL_HEAT / 128, "Only after " + first + " ticks");
                assertEquals(Map.of(1, "lubricant 25", 2, "fuel 25", 3, "diesel 15", 4, "kerosine 15", 5, "petrol 15",
                        6, "butane 15", 7, "propane 15"), outside.fluids(), front.toString());

                // Without one of its blocks it stops, and goes on when that is back.
                BlockPos missing = pos.above(7).relative(front.getOpposite());
                site.level().removeBlock(missing, false);
                site.site().tick(100, box, tower);
                assertEquals(MachineActivity.INACTIVE, tower.activity());
                assertEquals("fuel 25", outside.fluids().get(2));
                site.put(missing, 18102);
                ticksUntil(site, () -> "fuel 50".equals(outside.fluids().get(2)), OIL_HEAT / 128 + 10, box, tower);
                site.site().tick(5, box, tower);
                assertTrue(tower.inputs().isEmpty());
            }
        });
    }

    /** Dust is luck, so it takes a few batches. */
    @Test
    void solidsLeaveThroughTheLowestHole(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var tower = site.build(TOWER, pos, Direction.EAST, LargeMachineBlockEntity.class);
            Outside outside = Outside.of(site, pos, Direction.EAST);
            for (int batch = 0; batch < 100 && outside.chest.isEmpty(); batch++) {
                site.fill(pos.west(), Direction.UP, "oil", 25);
                for (int tick = 0; tick < 10; tick++) {
                    site.energy(pos.west().below(), Direction.DOWN).insert(EnergyType.HEAT, 1024, 1, false);
                    site.site().tick(1, tower);
                }
            }
            assertTrue(List.of("WaxParaffin", "Asphalt", "PetroleumCoke").stream().anyMatch(material -> outside.chest.countItem(
                    MaterialItemLookup.stack("dustTiny", MaterialCatalog.get().material(material), 1).getItem()) > 0));
        });
    }

    @Test
    void coldFromAnElectricCoolerSplitsAir(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                site.clear();
                BlockPos pos = site.center();
                var tower = site.build(COLD_TOWER, pos, front, LargeMachineBlockEntity.class);
                Outside outside = Outside.of(site, pos, front);
                BlockPos coolerPos = pos.below(2).relative(front.getOpposite());
                site.level().setBlockAndUpdate(coolerPos, BuiltInRegistries.BLOCK
                        .get(GregTech.id("cooler/electric/hv")).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
                var cooler = (ElectricConverterBlockEntity) site.level().getBlockEntity(coolerPos);
                assertEquals(200, site.fill(pos.relative(front.getOpposite()).relative(front.getClockWise()), front.getClockWise(), "air", 200));
                int ticks = 0;
                while (outside.fluids().isEmpty()) {
                    assertTrue(ticks++ < AIR_COLD / 128 + 10, "No air after " + ticks + " ticks");
                    assertEquals(1, site.energy(coolerPos, Direction.NORTH).insert(EnergyType.ELECTRICITY, 512, 1, false));
                    site.site().tick(1, cooler, tower);
                }
                assertTrue(ticks >= AIR_COLD / 128, "Only after " + ticks + " ticks");
                assertEquals(Map.of(2, "carbondioxide 10", 3, "argon 1", 4, "oxygen 50", 5, "nitrogen 143", 6, "neon 1", 7, "helium 1"),
                        outside.fluids(), front.toString());
            }
        });
    }

    @Test
    void theCokeOvenTakesFireAndTime(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            Direction front = Direction.WEST;
            BlockPos pos = site.center();
            var oven = site.build(COKE_OVEN, pos, front, LargeMachineBlockEntity.class);
            BlockPos middle = pos.relative(front.getOpposite());
            BlockPos drumPos = middle.below(2).north();
            site.site().place(drumPos, "drum/stainless_steel", BarrelBlockEntity.class);
            ItemStack coal = new ItemStack(Items.COAL, 16);
            assertNull(site.items(middle.north(), Direction.NORTH), "Coal only goes in from above, and coke comes out below");
            assertTrue(site.items(middle.above(), Direction.UP).insertItem(0, coal, false).isEmpty());
            site.site().tick(100, oven);
            assertEquals(MachineActivity.RUNNING, oven.activity(), "Nobody has lit it");
            assertEquals(16, oven.inventory().getStackInSlot(0).getCount());

            ServerPlayer player = site.player(new ItemStack(Items.FIRE_CHARGE));
            BlockPos corner = middle.above().relative(front.getOpposite());
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(corner), Direction.UP, corner, false)));
            site.site().tick(1, oven);
            assertEquals(MachineActivity.ACTIVE, oven.activity());
            assertTrue(oven.inventory().getStackInSlot(0).isEmpty(), "All 16 at once");
            site.site().tick(3598, oven);
            assertTrue(oven.inventory().getStackInSlot(oven.inventory().outputSlot(0)).isEmpty());
            site.site().tick(2, oven);
            assertEquals(16, site.items(middle.below(), Direction.DOWN).extractItem(oven.inventory().outputSlot(0), 64, false).getCount());
            FluidStack creosote = site.fluids(drumPos, Direction.UP).getFluidInTank(0);
            assertEquals("creosote", nameOf(creosote));
            assertTrue(creosote.getAmount() >= 1600, "Only " + creosote.getAmount());
        });
    }

    private static int ticksUntil(MultiblockSite site, BooleanSupplier condition, int limit, BlockEntity... machines) {
        int ticks = 0;
        while (!condition.getAsBoolean()) {
            assertTrue(ticks++ < limit, "Nothing after " + limit + " ticks");
            site.site().tick(1, machines);
        }
        return ticks;
    }

    private static String nameOf(FluidStack fluid) {
        return GTFluids.definitionOf(fluid.getFluid()).orElseThrow().name();
    }

    /** A chest and seven drums behind a tower, one at each hole. */
    private record Outside(MultiblockSite site, ChestBlockEntity chest, BlockPos back) {
        static Outside of(MultiblockSite site, BlockPos main, Direction front) {
            BlockPos back = main.relative(front.getOpposite(), 3);
            site.level().setBlockAndUpdate(back, Blocks.CHEST.defaultBlockState());
            for (int up = 1; up <= 7; up++) site.site().place(back.above(up), "drum/stainless_steel", BarrelBlockEntity.class);
            return new Outside(site, (ChestBlockEntity) site.level().getBlockEntity(back), back);
        }

        Map<Integer, String> fluids() {
            Map<Integer, String> found = new HashMap<>();
            for (int up = 1; up <= 7; up++) {
                FluidStack fluid = site.fluids(back.above(up), Direction.UP).getFluidInTank(0);
                if (!fluid.isEmpty()) found.put(up, nameOf(fluid) + " " + fluid.getAmount());
            }
            return found;
        }
    }
}
