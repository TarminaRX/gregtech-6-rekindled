package gregtech.machine.burningbox;

import gregtech.GregTech;
import gregtech.cover.Switchable;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.FluidizedBedFuels;
import gregtech.registry.GTBurners;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Burning boxes for liquids, gas and fluidized beds in the world. */
@ExtendWith(EphemeralTestServerProvider.class)
class FluidBurningBoxesTest {
    private static final String LIQUID = "burning_box/liquid/invar";
    private static final String GAS = "burning_box/gas/steel";
    private static final String BED = "burning_box/fluidized_bed/invar";

    @Test
    void everyBoxHasTheExportedValues(MinecraftServer server) {
        assertEquals(22, GTBurners.liquidBoxes().size());
        assertEquals(22, GTBurners.gasBoxes().size());
        assertEquals(26, GTBurners.fluidizedBeds().size());
        GTBurners.all().filter(block -> block.get() instanceof BurningBoxBlock).forEach(block -> {
            BurningBoxBlock box = (BurningBoxBlock) block.get();
            assertEquals(box.definition().parameters().getLong("gt.output"), box.rate());
            assertEquals(box.definition().parameters().getInt("gt.eff"), box.efficiency());
            assertEquals("ENERGY.HEAT", box.definition().parameters().getString("gt.energy.emitted"));
            assertEquals(box instanceof FluidizedBedBlock ? "gt.recipe.fuels.fluidbed" : "gt.recipe.fuels.burn",
                    box.definition().parameters().getString("gt.fuelmap"));
        });
        assertEquals(16, box(LIQUID).rate());
        assertEquals(1_024, box("burning_box/gas_dense/tantalum_hafnium_carbide").rate());
        assertEquals(4_096, box("burning_box/fluidized_bed_dense/tantalum_hafnium_carbide").rate());
    }

    /** A gas flame below an oven cooks a meal. */
    @Test
    void gasCooksAMeal(MinecraftServer server) {
        TestSite.on(server, site -> {
            var box = site.place(site.center(), GAS, FluidBurningBoxBlockEntity.class);
            var oven = site.place(site.center().above(), "oven/steel", BasicMachineBlockEntity.class);
            // Without this, it would throw out what is done.
            site.level.setBlockAndUpdate(oven.getBlockPos().west(), Blocks.STONE.defaultBlockState());
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 2));
            assertEquals(320, fill(site, Direction.EAST, "methane", 1_000));
            light(site);
            int ticks = 0;
            while (oven.inventory().getStackInSlot(1).getCount() < 2) {
                site.tick(1, box, oven);
                assertTrue(ticks++ < 5_000, "Still raw");
            }
            GregTech.LOGGER.info("Two steaks on gas took {} ticks", ticks);
        });
    }

    @Test
    void oilMakesSteam(MinecraftServer server) {
        TestSite.on(server, site -> {
            var box = site.place(site.center(), "burning_box/liquid_dense/invar", FluidBurningBoxBlockEntity.class);
            var boiler = site.place(site.center().above(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            boiler.fluidAccess(Direction.NORTH).fill(fluid("water", 4_000), FluidAction.EXECUTE);
            assertEquals(640, fill(site, Direction.DOWN, "kerosine", 1_000));
            light(site);
            site.tick(200, box, boiler);
            assertTrue(boiler.process().steam() > 0);
            // A litre is 320 HU. It always keeps enough for one more tick.
            assertEquals(640 * 320L, fuelLeft(box) * 320 + box.storedEnergy() + 199 * 64);
        });
    }

    private static long fuelLeft(FluidBurningBoxBlockEntity box) {
        return box.fuel().getAmount();
    }

    @Test
    void eachBoxOnlyTakesItsKindOfFuel(MinecraftServer server) {
        TestSite.on(server, site -> {
            var liquid = site.place(site.center(), LIQUID, FluidBurningBoxBlockEntity.class);
            assertEquals(0, fill(site, Direction.UP, "methane", 100));
            assertEquals(0, fill(site, Direction.UP, "water", 100));
            assertEquals(0, fill(site, Direction.UP, "hotcarbondioxide", 100));
            for (Direction side : Direction.values()) assertEquals(10, fill(site, side, "diesel", 10));
            assertEquals(100, fill(site, Direction.UP, "diesel", 1_000));
            // Fuel comes out again while it is cold, but only through a tap while it burns.
            assertEquals(1, tank(site, Direction.UP).drain(1, FluidAction.EXECUTE).getAmount());
            light(site);
            site.tick(1, liquid);
            assertTrue(tank(site, Direction.UP).drain(1, FluidAction.EXECUTE).isEmpty());
            assertEquals(1, liquid.fittingFluids(Direction.UP).drain(1, FluidAction.EXECUTE).getAmount());
            assertEquals(0, liquid.fittingFluids(Direction.UP).fill(fluid("diesel", 1), FluidAction.EXECUTE));

            site.place(site.center(), GAS, FluidBurningBoxBlockEntity.class);
            assertEquals(0, fill(site, Direction.UP, "diesel", 100));
            assertEquals(100, fill(site, Direction.UP, "methane", 100));
        });
    }

    @Test
    void itLightsItselfAgainForFiveSeconds(MinecraftServer server) {
        TestSite.on(server, site -> {
            var box = site.place(site.center(), LIQUID, FluidBurningBoxBlockEntity.class);
            light(site);
            assertTrue(isLit(site));
            site.tick(50, box);
            assertFalse(isLit(site));
            LivingEntity cow = EntityType.COW.create(site.level);
            box.getBlockState().entityInside(site.level, site.center(), cow);
            assertEquals(8.4F, cow.getHealth(), 1e-5F, "It is still hot");
            fill(site, Direction.UP, "diesel", 1);
            site.tick(1, box);
            assertTrue(isLit(site));
            site.tick(200, box);
            assertFalse(isLit(site));
            fill(site, Direction.UP, "diesel", 1);
            site.tick(10, box);
            assertFalse(isLit(site), "It is cold by now");
            assertEquals(1, box.fuel().getAmount());
        });
    }

    @Test
    void itNeedsAirAndAnExtinguisherOrAWallPutsItOut(MinecraftServer server) {
        TestSite.on(server, site -> {
            var box = site.place(site.center(), LIQUID, FluidBurningBoxBlockEntity.class);
            fill(site, Direction.UP, "diesel", 100);
            light(site);
            site.tick(1, box);
            assertTrue(isLit(site));
            site.level.setBlockAndUpdate(site.center().north(), Blocks.STONE.defaultBlockState());
            site.tick(100, box);
            assertFalse(isLit(site));
            assertTrue(box.fuel().getAmount() > 90);
            site.level.setBlockAndUpdate(site.center().north(), Blocks.AIR.defaultBlockState());
            site.tick(100, box);
            assertFalse(isLit(site));
            light(site);
            site.tick(1, box);
            site.level.setBlockAndUpdate(site.center(), box.getBlockState().setValue(BurningBoxBlock.LIT, false));
            site.tick(10, box);
            assertFalse(isLit(site));
        });
    }

    @Test
    void onlyAGasFlameCanBeSwitchedOff(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertFalse(site.place(site.center(), LIQUID, FluidBurningBoxBlockEntity.class) instanceof Switchable);
            var box = site.place(site.center(), GAS, FluidBurningBoxBlockEntity.class);
            Switchable flame = assertInstanceOf(Switchable.class, box);
            fill(site, Direction.UP, "methane", 100);
            assertTrue(box.couldWork());
            assertFalse(box.isWorking());
            light(site);
            site.tick(1, box);
            assertTrue(flame.isSwitchedOn());
            flame.switchOn(false);
            assertFalse(isLit(site));
            flame.switchOn(true);
            site.tick(10, box);
            assertFalse(isLit(site));
        });
    }

    @Test
    void toolsLookInsideAndEmptyThem(MinecraftServer server) {
        ElectricSite.on(server, electric -> {
            TestSite site = electric.site();
            for (String id : new String[] {LIQUID, BED}) {
                site.level.removeBlock(site.center(), false);
                site.level.setBlockAndUpdate(site.center(), box(id).defaultBlockState());
                electric.use(GTTools.MAGNIFYING_GLASS.get(), site.center(), Direction.UP);
                assertEquals(List.of("message.gregtech.fuel.empty"), electric.messages());
                fill(site, Direction.UP, id.equals(BED) ? "molten.calcite" : "diesel", 77);
                electric.use(GTTools.MAGNIFYING_GLASS.get(), site.center(), Direction.UP);
                assertEquals(List.of("message.gregtech.fuel.contents"), electric.messages());
                assertEquals(InteractionResult.SUCCESS, electric.use(GTTools.PLUNGER.get(), site.center(), Direction.UP));
                assertTrue(tank(site, Direction.UP).getFluidInTank(0).isEmpty());
                // A wrench only turns it around, and not while it burns.
                assertEquals(InteractionResult.PASS, electric.use(GTTools.WRENCH.get(), site.center(), Direction.UP));
                assertEquals(InteractionResult.SUCCESS, electric.use(GTTools.WRENCH.get(), site.center(), Direction.EAST));
                site.level.setBlockAndUpdate(site.center(), site.level.getBlockState(site.center()).setValue(BurningBoxBlock.LIT, true));
                assertEquals(InteractionResult.PASS, electric.use(GTTools.WRENCH.get(), site.center(), Direction.SOUTH));
            }
        });
    }

    @Test
    void fluidsAndFireAreSaved(MinecraftServer server) {
        TestSite.on(server, site -> {
            var box = site.place(site.center(), LIQUID, FluidBurningBoxBlockEntity.class);
            fill(site, Direction.UP, "diesel", 100);
            light(site);
            site.tick(3, box);
            var saved = box.saveWithoutMetadata(server.registryAccess());
            var loaded = site.place(site.center().above(3), LIQUID, FluidBurningBoxBlockEntity.class);
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(box.storedEnergy(), loaded.storedEnergy());
            assertEquals(box.fuel().getAmount(), loaded.fuel().getAmount());
            assertTrue(loaded.process().isBurning());
            assertEquals(box.process().glowing(), loaded.process().glowing());

            var bed = site.place(site.center().above(), BED, FluidizedBedBlockEntity.class);
            bed.inventory().setStackInSlot(0, dust("dust", "Coal", 5));
            tank(site, Direction.UP); // The box, which stays as it is.
            site.level.getCapability(Capabilities.FluidHandler.BLOCK, bed.getBlockPos(), Direction.UP).fill(fluid("molten.calcite", 500), FluidAction.EXECUTE);
            site.level.setBlockAndUpdate(bed.getBlockPos(), bed.getBlockState().setValue(BurningBoxBlock.LIT, true));
            site.tick(1, bed);
            var savedBed = bed.saveWithoutMetadata(server.registryAccess());
            var loadedBed = site.place(site.center().above(4), BED, FluidizedBedBlockEntity.class);
            loadedBed.loadWithComponents(savedBed, server.registryAccess());
            assertEquals(120_000, loadedBed.storedEnergy());
            assertEquals(savedBed, loadedBed.saveWithoutMetadata(server.registryAccess()));
        });
    }

    /** Coal dust burns three times as long as in a fire, and leaves half the ashes. */
    @Test
    void aBedBurnsCoalDust(MinecraftServer server) {
        TestSite.on(server, site -> {
            var bed = site.place(site.center(), BED, FluidizedBedBlockEntity.class);
            IItemHandler side = site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), Direction.EAST);
            assertNull(site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), Direction.NORTH));
            assertEquals(1, side.insertItem(0, new ItemStack(Items.COAL), false).getCount());
            assertTrue(side.insertItem(0, dust("dust", "Coal", 2), false).isEmpty());
            assertEquals(0, fill(site, Direction.UP, "lava", 1_000));
            assertEquals(1_000, fill(site, Direction.UP, "molten.calcite", 2_000));
            light(site);
            int ticks = 0;
            while (isLit(site)) {
                site.tick(1, bed);
                assertTrue(ticks++ < 10_000);
            }
            // The first tick only gets it going.
            assertEquals(2 * 120_000 / 64 + 1, ticks);
            assertEquals(0, bed.storedEnergy());
            assertEquals(1_000 - 2 * 72, bed.tank().amount());
            assertTrue(side.extractItem(0, 1, false).isEmpty());
            ItemStack ashes = side.extractItem(1, 64, false);
            assertTrue(ItemStack.matches(dust("dustDiv72", "DarkAshes", 18), ashes), ashes.toString());
        });
    }

    @Test
    void playersUseTheFrontOfABedWhileItIsCold(MinecraftServer server) {
        TestSite.on(server, site -> {
            var bed = site.place(site.center(), BED, FluidizedBedBlockEntity.class);
            Player player = FakePlayerFactory.getMinecraft(site.level);
            hold(player, dust("dust", "Coal", 10));
            click(site, player, Direction.EAST);
            assertEquals(10, player.getMainHandItem().getCount());
            click(site, player, Direction.NORTH);
            assertTrue(player.getMainHandItem().isEmpty());
            hold(player, dust("dust", "Coal", 60));
            click(site, player, Direction.NORTH);
            assertEquals(64, bed.inventory().getStackInSlot(0).getCount());
            assertEquals(6, player.getMainHandItem().getCount());
            hold(player, ItemStack.EMPTY);
            bed.inventory().setStackInSlot(1, dust("dustDiv72", "DarkAshes", 3));
            site.level.setBlockAndUpdate(site.center(), bed.getBlockState().setValue(BurningBoxBlock.LIT, true));
            click(site, player, Direction.NORTH);
            assertTrue(player.getMainHandItem().isEmpty());
            site.level.setBlockAndUpdate(site.center(), bed.getBlockState().setValue(BurningBoxBlock.LIT, false));
            click(site, player, Direction.NORTH);
            assertEquals(3, player.getMainHandItem().getCount());
            bed.inventory().setStackInSlot(1, dust("dustDiv72", "DarkAshes", 63));
            click(site, player, Direction.NORTH);
            assertEquals(64, player.getMainHandItem().getCount());
            assertEquals(2, bed.inventory().getStackInSlot(1).getCount());
            hold(player, ItemStack.EMPTY);
            click(site, player, Direction.NORTH);
            hold(player, ItemStack.EMPTY);
            click(site, player, Direction.NORTH);
            assertEquals(64, player.getMainHandItem().getCount());
            hold(player, ItemStack.EMPTY);
            assertTrue(bed.inventory().getStackInSlot(0).isEmpty());

            // What is inside drops when it breaks.
            bed.inventory().setStackInSlot(0, dust("dust", "Coal", 7));
            var dropped = site.itemsDroppedBy(() -> site.level.removeBlock(site.center(), false));
            assertEquals(7, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
        });
    }

    @Test
    void burningOnesAreHardToPickUpButBedsAreNot(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = FakePlayerFactory.getMinecraft(site.level);
            for (String id : new String[] {LIQUID, GAS, BED}) {
                var state = box(id).defaultBlockState();
                float cold = state.getDestroyProgress(player, site.level, site.center());
                float hot = state.setValue(BurningBoxBlock.LIT, true).getDestroyProgress(player, site.level, site.center());
                assertEquals(id.equals(BED) ? cold : cold / 16, hot, 1e-9);
            }
        });
    }

    @Test
    void theFuelOfABedIsNeverLost(MinecraftServer server) {
        TestSite.on(server, site -> {
            var bed = site.place(site.center(), BED, FluidizedBedBlockEntity.class);
            bed.inventory().setStackInSlot(0, dust("dust", "Coal", 2));
            fill(site, Direction.UP, "molten.calcite", 71);
            light(site);
            site.tick(5, bed);
            assertFalse(isLit(site));
            assertEquals(2, bed.inventory().getStackInSlot(0).getCount());
            assertEquals(71, bed.tank().amount());
            // Ashes in the way stop it as well.
            fill(site, Direction.UP, "molten.calcite", 900);
            bed.inventory().setStackInSlot(1, new ItemStack(Items.DIRT));
            light(site);
            site.tick(10_000, bed);
            assertFalse(isLit(site));
            assertEquals(1, bed.inventory().getStackInSlot(0).getCount());
            assertTrue(FluidizedBedFuels.FUELS.accepts(site.level, dust("blockDust", "Peat", 1)));
        });
    }

    private static BurningBoxBlock box(String id) {
        return (BurningBoxBlock) BuiltInRegistries.BLOCK.get(GregTech.id(id));
    }

    private static boolean isLit(TestSite site) {
        return site.level.getBlockState(site.center()).getValue(BurningBoxBlock.LIT);
    }

    private static void light(TestSite site) {
        ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
        assertTrue(lighter.useOn(new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, lighter, hit(site, Direction.NORTH))).consumesAction());
    }

    private static BlockHitResult hit(TestSite site, Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(site.center()), side, site.center(), false);
    }

    private static void hold(Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private static void click(TestSite site, Player player, Direction side) {
        var state = site.level.getBlockState(site.center());
        var result = state.useItemOn(player.getMainHandItem(), site.level, player, InteractionHand.MAIN_HAND, hit(site, side));
        if (!result.consumesAction()) state.useWithoutItem(site.level, player, hit(site, side));
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static IFluidHandler tank(TestSite site, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), side);
    }

    private static int fill(TestSite site, Direction side, String fluid, int amount) {
        return tank(site, side).fill(fluid(fluid, amount), FluidAction.EXECUTE);
    }

    private static ItemStack dust(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
