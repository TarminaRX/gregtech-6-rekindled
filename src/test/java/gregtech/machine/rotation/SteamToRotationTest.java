package gregtech.machine.rotation;

import gregtech.GregTech;
import gregtech.machine.TestSite;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays the whole way from coal to a machine that is turned, built by hand and tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class SteamToRotationTest {
    private static final int TICKS = 1_000;

    /**
     * A burning box, a boiler on top and a pipe on top of that lead steam into the back of a turbine. Two axles go from
     * its front to a gearbox, which turns two more that go up to a rotation engine. That one blows air into a crucible.
     */
    @Test
    void coalTurnsAMachineAroundACorner(MinecraftServer server) {
        RotationSite.on(server, site -> {
            TestSite place = site.site();
            BlockPos corner = site.center();
            BlockPos pipe = corner.west(4);
            var turbine = site.machine(corner.west(3), "turbine/steam/bronze", Direction.EAST, SteamTurbineBlockEntity.class);
            var box = place.place(pipe.below(2), "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
            var boiler = place.place(pipe.below(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            site.build("fluid_pipe/medium/copper", boiler.getBlockPos(), Direction.UP);
            site.wrench(pipe, Direction.EAST);
            // The game does this at the start of its next tick, which the test server does not have.
            place.level.getBlockEntity(pipe).onLoad();

            GearboxBlockEntity gearbox = site.gearbox(corner, "bronze", Direction.WEST, Direction.UP);
            site.build("axle/small/bronze", turbine.getBlockPos(), Direction.EAST);
            site.build("axle/small/bronze", corner.west(2), Direction.EAST);
            site.wrench(corner.west(), Direction.EAST);
            site.build("axle/small/bronze", corner, Direction.UP);
            site.build("axle/small/bronze", corner.above(), Direction.UP);
            // Wood is enough for a single turbine.
            var engine = site.machine(corner.above(3), "engine/rotation/wood_treated", Direction.EAST, RotationEngineBlockEntity.class);
            site.wrench(corner.above(2), Direction.UP);
            var crucible = place.place(corner.above(3).east(), "crucible/ceramic", CrucibleBlockEntity.class);
            AxleBlockEntity[] axles = {site.axle(corner.west(2)), site.axle(corner.west()), site.axle(corner.above()), site.axle(corner.above(2))};

            boiler.fluidAccess(Direction.NORTH).fill(new FluidStack(GTFluids.get("water"), 4_000), FluidAction.EXECUTE);
            light(place, box);
            int warmUp = 0;
            Runnable tick = () -> {
                FluidPipeTicker.tick(place.level);
                place.tick(1, box, boiler, turbine);
                place.tick(1, axles);
                place.tick(1, gearbox, engine);
            };
            while (!engine.process().isActive()) {
                assertTrue(warmUp++ < 10_000, "Nothing turns after " + warmUp + " ticks, with " + boiler.process().steam() + " L of steam");
                tick.run();
            }
            long turned = 0;
            int running = 0;
            for (int i = 0; i < TICKS; i++) {
                if (i % 100 == 0) {
                    boiler.fluidAccess(Direction.NORTH).fill(new FluidStack(GTFluids.get("water"), 4_000), FluidAction.EXECUTE);
                }
                tick.run();
                turned += axles[3].energyLastTick();
                if (engine.process().isActive()) running++;
            }
            GregTech.LOGGER.info("After {} ticks of heating, {} RU in {} ticks reached the engine, which ran in {} of them",
                    warmUp, turned, TICKS, running);
            assertTrue(running > TICKS * 9 / 10, "It ran only in " + running + " ticks");
            assertTrue(gearbox.look().isMoving());
            assertTrue(crucible.process().contents().materials().stream().anyMatch(material -> material.name().equals("Air")));
            for (AxleBlockEntity axle : axles) assertFalse(axle.isRemoved());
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
