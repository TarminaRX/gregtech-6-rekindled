package gregtech.machine.tank;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static gregtech.machine.tank.BarrelTest.fluid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Taps, funnels and measuring pots around a drum. */
@ExtendWith(EphemeralTestServerProvider.class)
class FittingsTest {
    @Test
    void aFunnelEmptiesBuckets(MinecraftServer server) {
        withDrum(server, site -> {
            hang(site, "funnel/ceramic");
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.WATER_BUCKET));
            use(site, player);
            assertTrue(player.getMainHandItem().is(Items.BUCKET));
            assertEquals(1000, tank(site).getFluidInTank(0).getAmount());

            // The other fluid does not fit in, and neither does a bucket if there is only a little space left.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
            use(site, player);
            assertTrue(player.getMainHandItem().is(Items.LAVA_BUCKET));
            tank(site).fill(fluid("water", 62_500), FluidAction.EXECUTE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            use(site, player);
            assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET));

            // Containers with a tank of their own give what still fits.
            ItemStack pot = pot("water", 1000);
            player.setItemInHand(InteractionHand.MAIN_HAND, pot);
            use(site, player);
            assertEquals(64_000, tank(site).getFluidInTank(0).getAmount());
            assertEquals(500, MeasuringPotItem.fluidAccess(player.getMainHandItem()).getFluidInTank(0).getAmount());
        });
    }

    @Test
    void aTapFillsBucketsAndBottles(MinecraftServer server) {
        withDrum(server, site -> {
            hang(site, "tap/ceramic");
            tank(site).fill(fluid("water", 1300), FluidAction.EXECUTE);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.BUCKET, 2));
            use(site, player);
            assertEquals(1, player.getMainHandItem().getCount());
            assertTrue(player.getInventory().contains(new ItemStack(Items.WATER_BUCKET)));
            assertEquals(300, tank(site).getFluidInTank(0).getAmount());
            use(site, player);
            assertEquals(1, player.getMainHandItem().getCount(), "There is not enough for another bucket");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            use(site, player);
            assertTrue(player.getMainHandItem().is(Items.POTION));
            assertEquals(50, tank(site).getFluidInTank(0).getAmount());
        });
    }

    @Test
    void acidNeedsBetterMaterialAndGasNeedsANozzle(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "drum/adamantium", BarrelBlockEntity.class);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(GTTanks.barrels().stream()
                    .filter(barrel -> barrel.getId().getPath().equals("drum/stainless_steel")).findFirst().orElseThrow()));
            tank(site).fill(fluid("sulfuricacid", 1000), FluidAction.EXECUTE);
            hang(site, "tap/ceramic");
            use(site, player);
            assertEquals(1000, tank(site).getFluidInTank(0).getAmount());
            hang(site, "tap/stainless");
            use(site, player);
            assertTrue(tank(site).getFluidInTank(0).isEmpty());

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(player.getMainHandItem().getItem()));
            tank(site).fill(fluid("helium", 1000), FluidAction.EXECUTE);
            use(site, player);
            assertEquals(1000, tank(site).getFluidInTank(0).getAmount());
        });
    }

    @Test
    void anEmptyHandLetsItRunIntoWhatIsBelow(MinecraftServer server) {
        withDrum(server, site -> {
            hang(site, "tap/ceramic");
            BlockPos below = fitting(site).below();
            tank(site).fill(fluid("water", 3000), FluidAction.EXECUTE);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);

            MeasuringPotBlockEntity pot = site.place(below, "measuring_pot/ceramic", MeasuringPotBlockEntity.class);
            for (int click = 0; click < 5; click++) use(site, player);
            assertEquals(1000, pot.fluid().getAmount(), "250 at a time");
            assertEquals(2000, tank(site).getFluidInTank(0).getAmount());

            site.level.setBlockAndUpdate(below, Blocks.CAULDRON.defaultBlockState());
            use(site, player);
            assertEquals(3, site.level.getBlockState(below).getValue(LayeredCauldronBlock.LEVEL));
            assertEquals(1000, tank(site).getFluidInTank(0).getAmount());
            use(site, player);
            assertEquals(1000, tank(site).getFluidInTank(0).getAmount());
        });
    }

    @Test
    void theyFaceWhatWasClickedAndWrenchesTurnThem(MinecraftServer server) {
        withDrum(server, site -> {
            assertEquals(Direction.WEST, placed(site, "tap/ceramic", Direction.EAST).getValue(TapBlock.FACING));
            assertEquals(Direction.EAST, placed(site, "tap/ceramic", Direction.UP).getValue(TapBlock.FACING));
            assertEquals(Direction.DOWN, placed(site, "funnel/ceramic", Direction.UP).getValue(FunnelBlock.FACING));

            hang(site, "funnel/ceramic");
            ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Wood"));
            ServerPlayer player = TestPlayers.holding(site.level, wrench);
            click(site, fitting(site), player, Direction.UP, 0.5, 0.9);
            assertEquals(Direction.SOUTH, site.level.getBlockState(fitting(site)).getValue(FunnelBlock.FACING));
            // A click in a corner means the opposite side, which is down.
            click(site, fitting(site), player, Direction.UP, 0.9, 0.9);
            assertEquals(Direction.DOWN, site.level.getBlockState(fitting(site)).getValue(FunnelBlock.FACING));
        });
    }

    @Test
    void aMeasuringPotFillsUpToItsLimit(MinecraftServer server) {
        TestSite.on(server, site -> {
            MeasuringPotBlockEntity pot = site.place(site.center(), "measuring_pot/ceramic", MeasuringPotBlockEntity.class);
            List<String> messages = new ArrayList<>();
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY, messages::add);
            clickSide(site, player, 1);
            clickSide(site, player, 3);
            clickSide(site, player, 5);
            clickSide(site, player, 7);
            clickSide(site, player, 7);
            assertEquals(List.of("Limit: 950L", "Limit: 940L", "Limit: 950L", "Limit: 1000L", "Limit: 1000L"), messages);
            clickSide(site, player, 1);
            player.setShiftKeyDown(true);
            clickSide(site, player, 1);
            clickSide(site, player, 3);
            assertEquals(944, pot.limit());

            // A bucket is all or nothing. A bottle is small enough.
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            clickSide(site, player, 5);
            assertTrue(pot.fluid().isEmpty());
            assertEquals(944, pot.pourIn(fluid("water", 1000)));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            clickSide(site, player, 5);
            assertTrue(player.getMainHandItem().is(Items.POTION));
            assertEquals(694, pot.fluid().getAmount());

            ItemStack item = site.itemsDroppedBy(() -> TestPlayers.holding(site.level, ItemStack.EMPTY).gameMode.destroyBlock(site.center()))
                    .getFirst().getItem();
            assertEquals(694, MeasuringPotItem.fluidAccess(item).getFluidInTank(0).getAmount());
            assertEquals(944, MeasuringPotItem.fluidAccess(item).getTankCapacity(0));
        });
    }

    @Test
    void aMeasuringPotRefusesWhatItCannotHold(MinecraftServer server) {
        TestSite.on(server, site -> {
            MeasuringPotBlockEntity pot = site.place(site.center(), "measuring_pot/ceramic", MeasuringPotBlockEntity.class);
            assertEquals(0, pot.pourIn(fluid("sulfuricacid", 100)));
            assertEquals(0, pot.pourIn(fluid("helium", 100)));
            assertEquals(0, pot.pourIn(fluid("molten.boron", 100)), "It stands 2000 K, and boron has 2349");
            assertEquals(100, pot.pourIn(fluid("molten.iron", 100)));
        });
    }

    @Test
    void aMeasuringPotInTheHandWatersCauldrons(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.CAULDRON.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, pot("water", 700));
            click(site, site.center(), player, Direction.UP, 0.5, 0.5);
            assertEquals(2, site.level.getBlockState(site.center()).getValue(LayeredCauldronBlock.LEVEL));
            assertEquals(33, MeasuringPotItem.fluidAccess(player.getMainHandItem()).getFluidInTank(0).getAmount());
            // Without sneaking it is not placed.
            BlockPos ground = site.center().east();
            site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            click(site, ground, player, Direction.UP, 0.5, 0.5);
            assertTrue(site.level.getBlockState(ground.above()).isAir());
            player.setShiftKeyDown(true);
            click(site, ground, player, Direction.UP, 0.5, 0.5);
            assertFalse(site.level.getBlockState(ground.above()).isAir());
        });
    }

    private static ItemStack pot(String fluid, int amount) {
        ItemStack pot = new ItemStack(block("measuring_pot/ceramic"));
        MeasuringPotItem.fluidAccess(pot).fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE);
        return pot;
    }

    private static void withDrum(MinecraftServer server, Consumer<TestSite> test) {
        TestSite.on(server, site -> {
            site.place(site.center(), "drum/bronze", BarrelBlockEntity.class);
            test.accept(site);
        });
    }

    private static IFluidHandler tank(TestSite site) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), null);
    }

    /** South of the drum, so that it faces north. */
    private static BlockPos fitting(TestSite site) {
        return site.center().south();
    }

    private static void hang(TestSite site, String fitting) {
        site.level.setBlockAndUpdate(fitting(site), placed(site, fitting, Direction.SOUTH));
    }

    private static BlockState placed(TestSite site, String fitting, Direction clickedSide) {
        ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(block(fitting)));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), clickedSide, site.center(), false);
        return block(fitting).getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit));
    }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(path));
    }

    private static void use(TestSite site, ServerPlayer player) {
        click(site, fitting(site), player, Direction.SOUTH, 0.5, 0.5);
    }

    private static void clickSide(TestSite site, ServerPlayer player, double height) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(site.center()).add(0.5, height / 16, 0.25), Direction.NORTH, site.center(), false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void click(TestSite site, BlockPos pos, ServerPlayer player, Direction side, double x, double z) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x, 0.5, z), side, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
}
