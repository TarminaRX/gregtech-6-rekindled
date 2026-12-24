package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.SteamTurbineBlockEntity;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.wire.WireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays the whole way from coal to a meal that was cooked with electricity, built by hand and tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class CoalToElectricityTest {
    private static final int LONGEST_WAIT = 20_000;

    /**
     * From west to east: a burning box, a boiler on top and a pipe on top of that lead steam into the back of a turbine. An
     * axle goes from its front into the back of a dynamo. A cable leads from the front of that to a battery box, and two
     * more from the front of the box to a heater, which points up at an oven.
     *
     * <p>An oven loses its progress as soon as it runs short of heat. The turbine cannot quite keep up with two amperes, so
     * the heater is only connected once the batteries have something in them. A turbine of bronze would be too weak, because dynamos need at least 16 RU. One of invar gives the 32 they are made for.
     */
    @Test
    void coalCooksAMealFarAway(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            TestSite place = site.site();
            BlockPos pipe = site.center().west(5);
            var box = place.place(pipe.below(2), "burning_box/solid_dense/bronze", SolidBurningBoxBlockEntity.class);
            var boiler = place.place(pipe.below(), "boiler/steam_strong/bronze", SteamBoilerBlockEntity.class);
            var turbine = site.machine(pipe.east(), "turbine/steam/invar", Direction.EAST, SteamTurbineBlockEntity.class);
            site.build("fluid_pipe/large/copper", boiler.getBlockPos(), Direction.UP);
            site.use(GTTools.WRENCH.get(), pipe, Direction.EAST);
            place.level.getBlockEntity(pipe).onLoad();

            var dynamo = site.machine(pipe.east(3), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            site.build("axle/small/bronze", turbine.getBlockPos(), Direction.EAST);
            site.use(GTTools.WRENCH.get(), pipe.east(2), Direction.EAST);
            var axle = (AxleBlockEntity) place.level.getBlockEntity(pipe.east(2));

            var batteryBox = site.machine(pipe.east(5), "battery_box/lv", Direction.EAST, BatteryBoxBlockEntity.class);
            // With plenty of steam the dynamo gives up to 44 V, which would burn tin.
            site.build("cable_gt01/lead", dynamo.getBlockPos(), Direction.EAST);
            site.use(GTTools.WIRE_CUTTER.get(), pipe.east(4), Direction.EAST);
            WireBlockEntity before = site.load(pipe.east(4));

            var heater = site.machine(pipe.east(8), "heater/electric/lv", Direction.UP, ElectricConverterBlockEntity.class);
            site.build("cable_gt02/tin", batteryBox.getBlockPos(), Direction.EAST);
            site.build("cable_gt02/tin", pipe.east(6), Direction.EAST);
            WireBlockEntity[] after = {site.load(pipe.east(6)), site.load(pipe.east(7))};
            var oven = place.place(heater.getBlockPos().above(), "oven/steel", BasicMachineBlockEntity.class);
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 8));
            // Ovens push out what is done to the right of their front.
            place.level.setBlockAndUpdate(oven.getBlockPos().west(), Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) place.level.getBlockEntity(oven.getBlockPos().west());

            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            for (int slot = 0; slot < 2; slot++) batteryBox.inventory().setStackInSlot(slot, new ItemStack(battery));

            light(place, box);
            long[] ticks = {0};
            long[] throughTheCables = {0, 0};
            Runnable tick = () -> {
                assertTrue(ticks[0]++ < LONGEST_WAIT, "Nothing is cooked. There are " + boiler.process().steam() + " L of steam, "
                        + axle.energyLastTick() + " RU, " + batteryBox.process().energy() + " EU, " + oven.process().state());
                if (ticks[0] % 100 == 1) boiler.fluidAccess(Direction.NORTH).fill(new FluidStack(GTFluids.get("water"), 4_000), FluidAction.EXECUTE);
                FluidPipeTicker.tick(place.level);
                site.tick(box, boiler, turbine, axle, dynamo, batteryBox, heater, oven);
                throughTheCables[0] += before.powerLastTick();
                throughTheCables[1] += after[0].powerLastTick();
            };
            while (battery.stored(batteryBox.inventory().getStackInSlot(0)) < 3_000) tick.run();
            long charging = ticks[0];
            assertEquals(0, throughTheCables[1]);

            site.use(GTTools.WIRE_CUTTER.get(), pipe.east(7), Direction.EAST);
            while (chest.countItem(Items.COOKED_BEEF) < 8) tick.run();
            GregTech.LOGGER.info("The batteries had enough after {} ticks, and the meal was done {} later. {} EU went into the battery box "
                    + "and {} came out", charging, ticks[0] - charging, throughTheCables[0], throughTheCables[1]);
            long stored = batteryBox.process().energy() + 2 * battery.stored(batteryBox.inventory().getStackInSlot(0));
            // The cables take their share before and after the box.
            assertTrue(throughTheCables[1] > 0 && throughTheCables[1] + stored <= throughTheCables[0]);
            for (BlockEntity part : new BlockEntity[] {axle, before, after[0], after[1]}) assertFalse(part.isRemoved());
            assertEquals(0, before.load().overloads(place.level.getGameTime()));
        });
    }

    private static void light(TestSite site, SolidBurningBoxBlockEntity box) {
        box.inventory().setStackInSlot(0, new ItemStack(Items.COAL, 64));
        ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
        BlockPos pos = box.getBlockPos();
        lighter.useOn(new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, lighter,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)));
    }
}
