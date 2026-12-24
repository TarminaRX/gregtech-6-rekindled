package gregtech.machine.steam;

import net.minecraft.core.registries.BuiltInRegistries;
import gregtech.machine.tank.FunnelBlock;
import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSteamMachines;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SteamBoilerTest {
    @Test
    void everyBoilerHasTheExportedValues(MinecraftServer server) {
        assertEquals(26, GTSteamMachines.boilers().size());
        GTSteamMachines.boilers().forEach(boiler -> {
            var parameters = boiler.get().definition().parameters();
            assertTrue(boiler.get().output() > 0, boiler.getId().toString());
            assertEquals(parameters.getFloat("gt.hardness"), boiler.get().defaultDestroyTime());
            assertEquals(parameters.getFloat("gt.resistance"),
                    boiler.get().defaultBlockState().getExplosionResistance(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, null));
        });
    }

    @Test
    void takesAllKindsOfWaterFromEverySideButTheTop(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            FluidStack water = new FluidStack(GTFluids.get("water"), 100);
            for (Direction side : Direction.values()) {
                assertEquals(side == Direction.UP ? 0 : 100, tanks(site, side).fill(water, FluidAction.EXECUTE), side.getName());
                assertTrue(tanks(site, side).drain(100, FluidAction.EXECUTE).isEmpty());
                assertEquals(2, tanks(site, side).getTanks());
            }
            assertEquals(500, boiler.water().getAmount());
            assertEquals(0, tanks(site, Direction.DOWN).fill(new FluidStack(GTFluids.get("ic2distilledwater"), 100), FluidAction.EXECUTE));
            assertEquals(0, tanks(site, Direction.DOWN).fill(new FluidStack(GTFluids.get("lava"), 100), FluidAction.EXECUTE));
            assertEquals(3_500, tanks(site, Direction.DOWN).fill(water.copyWithAmount(9_000), FluidAction.EXECUTE));

            boiler = boiler(site);
            assertEquals(100, tanks(site, Direction.DOWN).fill(new FluidStack(GTFluids.get("ic2distilledwater"), 100), FluidAction.EXECUTE));
        });
    }

    /** As in the original, a bucket alone does nothing. */
    @Test
    void aFunnelFillsItUntilItIsFull(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.WATER_BUCKET));
            click(player, site.center());
            assertTrue(boiler.water().isEmpty());

            BlockPos back = site.center().south();
            var funnel = BuiltInRegistries.BLOCK.get(GregTech.id("funnel/ceramic")).defaultBlockState();
            site.level.setBlockAndUpdate(back, funnel.setValue(FunnelBlock.FACING, Direction.NORTH));
            for (int bucket = 1; bucket <= 5; bucket++) {
                player = TestPlayers.holding(site.level, new ItemStack(Items.WATER_BUCKET));
                click(player, back);
                assertEquals(Math.min(4, bucket) * 1_000, boiler.water().getAmount());
                assertTrue(player.getMainHandItem().is(bucket <= 4 ? Items.BUCKET : Items.WATER_BUCKET));
            }
        });
    }

    @Test
    void heatBecomesSteamAndTheGaugeRises(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            fill(site, "ic2distilledwater", 1_000);
            heat(site, 800);
            site.tick(1, boiler);
            assertEquals(990, boiler.water().getAmount());
            assertEquals(1_600, boiler.process().steam());
            assertEquals(0, boiler.process().heat());
            assertEquals(1, pressure(site));
            boiler.process().load(0, 32 * 10_000 / 2, 10_000);
            site.tick(1, boiler);
            assertEquals(16, pressure(site));
            assertEquals(boiler, site.level.getBlockEntity(site.center()));

            // Other energy does nothing.
            assertEquals(0, site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.DOWN)
                    .insert(EnergyType.PISTON, 10, 1, false));
        });
    }

    @Test
    void onlyDistilledWaterLeavesNoLimescale(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (String water : new String[] {"water", "ic2distilledwater"}) {
                SteamBoilerBlockEntity boiler = boiler(site);
                fill(site, water, 4_000);
                for (int tick = 0; tick < 1_000; tick++) {
                    heat(site, 80);
                    site.tick(1, boiler);
                }
                assertEquals(3_000, boiler.water().getAmount());
                if (water.equals("water")) assertEquals(9_900, boiler.process().efficiency(), 60);
                else assertEquals(10_000, boiler.process().efficiency());
            }
        });
    }

    @Test
    void steamGoesUpOnceItIsHalfFull(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            BlockPos above = site.center().above();
            SteamEngineBlockEntity engine = site.place(above, "engine/steam/lead", SteamEngineBlockEntity.class);
            boiler.process().load(0, 170_000, 10_000);
            site.tick(1, boiler);
            assertEquals(170_000, boiler.process().steam(), "The engine faces north, so its back is not at the boiler");

            site.level.setBlockAndUpdate(above, engine.getBlockState().setValue(SteamEngineBlock.FACING, Direction.UP));
            site.tick(1, boiler);
            assertEquals(170_000 - 32, boiler.process().steam());
            assertEquals(32, engine.process().steam());
            boiler.process().load(0, 250_000, 10_000);
            site.tick(1, boiler);
            assertEquals(250_000 - 64, boiler.process().steam());
            boiler.process().load(0, 160_000, 10_000);
            site.tick(1, boiler);
            assertEquals(160_000, boiler.process().steam());
        });
    }

    @Test
    void burstsWithoutWaterOrWithTooMuchSteam(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos wool = site.center().east(2);
            SteamBoilerBlockEntity dry = boiler(site);
            heat(site, 320_000);
            site.tick(1, dry);
            assertTrue(isThere(site));
            heat(site, 1);
            site.tick(1, dry);
            assertFalse(isThere(site));

            site.level.setBlockAndUpdate(wool, Blocks.WHITE_WOOL.defaultBlockState());
            SteamBoilerBlockEntity full = boiler(site);
            full.process().load(0, 319_999, 10_000);
            site.tick(1, full);
            assertTrue(isThere(site));
            full.process().load(0, 320_000, 10_000);
            site.tick(1, full);
            assertFalse(isThere(site));
            assertTrue(site.level.getBlockState(wool).isAir(), "It explodes with a strength of 5.6");
        });
    }

    @Test
    void chiselsRemoveLimescaleButNotUnderPressure(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.CHISEL.get().create(ToolMaterials.of("Steel", "Wood")));
            assertEquals(InteractionResult.PASS, useTool(player, site.center()), "There is no limescale yet");

            boiler.process().load(1_000, 2_000, 7_500);
            assertEquals(InteractionResult.SUCCESS, useTool(player, site.center()));
            assertEquals(10_000, boiler.process().efficiency());
            assertEquals(0, boiler.process().steam());
            // A quarter of a normal use, which is 25, rounded up.
            assertEquals(7, ToolWear.current(player.getMainHandItem()));
            assertEquals(20, player.getHealth());

            boiler.process().load(0, 160_000, 7_500);
            useTool(player, site.center());
            assertFalse(isThere(site));
        });
    }

    @Test
    void takingItAwayUnderPressureIsAMistake(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
            SteamBoilerBlockEntity boiler = boiler(site);
            var item = boiler.getBlockState().getBlock().asItem();
            boiler.process().load(0, 32_000, 10_000);
            fill(site, "water", 1_000);
            ServerPlayer player = TestPlayers.holding(site.level, wrench.copy());
            player.gameMode.destroyBlock(site.center());
            assertEquals(1, player.getInventory().countItem(item));
            assertTrue(player.getInventory().items.stream().filter(stack -> stack.is(item)).allMatch(stack -> stack.getComponentsPatch().isEmpty()),
                    "Water and steam are lost");

            boiler(site).process().load(0, 100_000, 10_000);
            site.level.setBlockAndUpdate(site.center().east(), Blocks.WHITE_WOOL.defaultBlockState());
            ServerPlayer unlucky = TestPlayers.holding(site.level, wrench.copy());
            unlucky.gameMode.destroyBlock(site.center());
            assertFalse(isThere(site));
            assertEquals(0, unlucky.getInventory().countItem(item));
            assertTrue(site.level.getBlockState(site.center().east()).isAir());

            boiler(site).process().load(0, 100_000, 10_000);
            site.level.setBlockAndUpdate(site.center().east(), Blocks.WHITE_WOOL.defaultBlockState());
            ServerPlayer creative = TestPlayers.holding(site.level, ItemStack.EMPTY);
            creative.setGameMode(GameType.CREATIVE);
            creative.gameMode.destroyBlock(site.center());
            assertFalse(isThere(site));
            assertFalse(site.level.getBlockState(site.center().east()).isAir());
        });
    }

    @Test
    void explosionsSetEachOtherOff(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity first = boiler(site);
            BlockPos far = site.center().east(2);
            SteamBoilerBlockEntity second = site.place(far, "boiler/steam/lead", SteamBoilerBlockEntity.class);
            second.process().load(0, 300_000, 10_000);
            // Too far away for the first one alone.
            BlockPos wool = far.east(3);
            site.level.setBlockAndUpdate(wool, Blocks.WHITE_WOOL.defaultBlockState());
            first.process().load(0, 319_999, 10_000);
            first.explode();
            assertTrue(site.level.getBlockState(far).isAir());
            assertTrue(site.level.getBlockState(wool).isAir());
        });
    }

    @Test
    void hurtsWhoeverTouchesItWhileHot(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            LivingEntity cow = EntityType.COW.create(site.level);
            boiler.process().load(2_000, 0, 10_000);
            boiler.getBlockState().entityInside(site.level, site.center(), cow);
            assertEquals(10, cow.getHealth());
            boiler.process().load(4_000, 2_000, 10_000);
            boiler.getBlockState().entityInside(site.level, site.center(), cow);
            assertEquals(7.5F, cow.getHealth());
        });
    }

    @Test
    void savesEverything(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = boiler(site);
            fill(site, "riverwater", 1_234);
            boiler.process().load(100, 200, 7_000);
            CompoundTag saved = boiler.saveWithoutMetadata(server.registryAccess());
            SteamBoilerBlockEntity loaded = boiler(site);
            loaded.loadWithComponents(saved, server.registryAccess());
            assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("riverwater"), 1_234), loaded.water()));
            assertEquals(100, loaded.process().heat());
            assertEquals(200, loaded.process().steam());
            assertEquals(7_000, loaded.process().efficiency());
        });
    }

    private static SteamBoilerBlockEntity boiler(TestSite site) {
        site.level.removeBlock(site.center(), false);
        return site.place(site.center(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
    }

    private static boolean isThere(TestSite site) {
        return site.level.getBlockState(site.center()).getBlock() instanceof MachineBlock;
    }

    private static int pressure(TestSite site) {
        return site.level.getBlockState(site.center()).getValue(SteamBoilerBlock.PRESSURE);
    }

    private static IFluidHandler tanks(TestSite site, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), side);
    }

    private static void fill(TestSite site, String fluid, int amount) {
        assertEquals(amount, tanks(site, Direction.NORTH).fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE));
    }

    private static void heat(TestSite site, long amount) {
        assertEquals(amount, site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.DOWN)
                .insert(EnergyType.HEAT, 1, amount, false));
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit(pos));
    }

    private static InteractionResult useTool(ServerPlayer player, BlockPos pos) {
        return player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(pos)));
    }
}
