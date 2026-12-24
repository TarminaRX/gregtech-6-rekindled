package gregtech.machine.basic;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.recipe.ExtruderShape;
import gregtech.recipe.ExtruderShape.Heat;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines that run on heat, in the world. Distilling 10 water takes 256 heat, and a steel distillery does it 8 times at once. */
@ExtendWith(EphemeralTestServerProvider.class)
class HeatMachinesTest {
    private static final int HEAT = 16;
    private static final int BATCH_TICKS = 8 * 256 / HEAT;
    private static final int WATER_PER_BATCH = 8 * 10;
    private static final int RESULT_PER_BATCH = 8 * 8;

    @Test
    void everyMachineHasItsOwnIdentifier(MinecraftServer server) {
        Set<String> names = GTMachines.basicMachines().stream()
                .filter(machine -> machine.get().processSettings().energyType() == EnergyType.HEAT)
                .map(machine -> machine.getId().getPath()).collect(Collectors.toSet());
        assertEquals(42, names.size());
        assertTrue(names.containsAll(Set.of("melter", "fermenter", "extruder/steel", "extruder/tungsten_carbide", "smelter/invar")));
        // This one is called "Low Heat Extruder", but it is a tier like the others.
        assertEquals("Low Heat Extruder (Steel)", GTMachines.basicMachines("extruder").getFirst().get().definition().displayName());
    }

    /** Water comes from a drum above, coal heats from below, and a pipe behind leads the result into another drum. */
    @Test
    void coalDistilsWaterFromDrumToDrum(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos boxPos = site.center();
            SolidBurningBoxBlockEntity box = site.place(boxPos, "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
            BasicMachineBlockEntity distillery = site.place(boxPos.above(), "distillery/steel", BasicMachineBlockEntity.class);
            site.place(boxPos.above(2), "drum/bronze", BarrelBlockEntity.class);
            BlockPos pipePos = boxPos.above().south();
            FluidPipeBlockEntity pipe = pipe(site, pipePos, Direction.NORTH, Direction.SOUTH);
            site.place(pipePos.south(), "drum/bronze", BarrelBlockEntity.class);
            site.level.setBlockAndUpdate(boxPos.above().west(), Blocks.STONE.defaultBlockState());

            IFluidHandler source = tank(site, boxPos.above(2));
            source.fill(water(1000), FluidAction.EXECUTE);
            distillery.inventory().setStackInSlot(0, GTSelectorTags.all().getFirst().toStack());
            box.inventory().setStackInSlot(0, new ItemStack(Items.COAL));
            light(site, boxPos);

            // Tick 1 lights the coal. Heat arrives in tick 2, and with it the machine fetches water and starts.
            site.tick(1, box, distillery);
            assertEquals(1000, source.getFluidInTank(0).getAmount());
            site.tick(1, box, distillery);
            assertEquals(MachineActivity.ACTIVE, distillery.activity());
            assertEquals(0, source.getFluidInTank(0).getAmount(), "The input tank has room for all of it");
            assertEquals(1000 - WATER_PER_BATCH, distillery.tanks().inputContents().getFirst().getAmount());

            site.tick(BATCH_TICKS - 2, box, distillery);
            assertEquals(0, output(distillery));
            site.tick(1, box, distillery);
            assertEquals(RESULT_PER_BATCH, output(distillery));
            assertEquals(1000 - WATER_PER_BATCH, distillery.tanks().inputContents().getFirst().getAmount());

            // The next tick pushes the result into the pipe and starts over.
            site.tick(1, box, distillery);
            assertEquals(0, output(distillery));
            assertEquals(1000 - 2 * WATER_PER_BATCH, distillery.tanks().inputContents().getFirst().getAmount());
            for (int i = 0; i < 20; i++) FluidPipeTicker.tick(site.level);
            FluidStack result = tank(site, pipePos.south()).getFluidInTank(0);
            assertTrue(result.is(GTFluids.get("ic2distilledwater")));
            assertEquals(RESULT_PER_BATCH, result.getAmount() + pipe.access(null).getFluidInTank(0).getAmount());
            assertTrue(result.getAmount() > 0);

            assertTrue(distillery.inventory().getStackInSlot(0).is(GTSelectorTags.all().getFirst()), "The tag stays");
        });
    }

    @Test
    void aFullOutputTankStopsIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity distillery = distillery(site, site.center());
            distillery.tanks().deliver(new FluidStack(GTFluids.get("ic2distilledwater"), 16_000));
            heat(site, distillery, 50);
            assertEquals(MachineActivity.RUNNING, distillery.activity());
            assertEquals(1000, distillery.tanks().inputContents().getFirst().getAmount());

            // A tap or a pipe takes some out at the back.
            tank(site, site.center(), Direction.SOUTH).drain(1, FluidAction.EXECUTE);
            heat(site, distillery, 1);
            assertEquals(MachineActivity.ACTIVE, distillery.activity());
            heat(site, distillery, BATCH_TICKS - 1);
            assertEquals(15_999 + RESULT_PER_BATCH, output(distillery));
        });
    }

    @Test
    void savingInTheMiddleOfAJobLosesNothing(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity distillery = distillery(site, site.center());
            heat(site, distillery, BATCH_TICKS / 2);
            CompoundTag saved = distillery.saveWithoutMetadata(site.level.registryAccess());

            site.level.removeBlock(site.center(), false);
            BasicMachineBlockEntity loaded = site.place(site.center(), "distillery/steel", BasicMachineBlockEntity.class);
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(1000 - WATER_PER_BATCH, loaded.tanks().inputContents().getFirst().getAmount());
            heat(site, loaded, BATCH_TICKS / 2 - 1);
            assertEquals(0, output(loaded));
            heat(site, loaded, 1);
            assertEquals(RESULT_PER_BATCH, output(loaded));
        });
    }

    @Test
    void fluidsOnlyGoInAtTheTopAndTheLeft(MinecraftServer server) {
        TestSite.on(server, site -> {
            distillery(site, site.center());
            for (Direction side : Direction.values()) {
                IFluidHandler access = tank(site, site.center(), side);
                boolean takes = access != null && access.fill(water(10), FluidAction.SIMULATE) > 0;
                // Seen from the front, which faces north, east is on the left.
                assertEquals(side == Direction.UP || side == Direction.EAST, takes, side.toString());
            }
            site.place(site.center().north(2), "distillery/invar", BasicMachineBlockEntity.class);
            IFluidHandler empty = tank(site, site.center().north(2), Direction.UP);
            assertEquals(0, empty.fill(new FluidStack(GTFluids.get("steam"), 10), FluidAction.SIMULATE), "No recipe takes steam");
            assertEquals(10, empty.fill(water(10), FluidAction.SIMULATE));
        });
    }

    @Test
    void extrudersKeepTheirShape(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
            BasicMachineBlockEntity extruder = site.place(site.center(), "extruder/steel", BasicMachineBlockEntity.class);
            ItemStack shape = GTExtruderShapes.all().get(Heat.LOW).get(ExtruderShape.ROD).toStack();
            extruder.inventory().setStackInSlot(0, bronze("ingot", 3));
            extruder.inventory().setStackInSlot(1, shape.copy());
            // Two rods are one unit: 64 ticks at 16.
            heat(site, extruder, 63);
            assertTrue(extruder.inventory().getStackInSlot(2).isEmpty());
            heat(site, extruder, 1);
            assertTrue(ItemStack.matches(bronze("stick", 2), extruder.inventory().getStackInSlot(2)));
            heat(site, extruder, 128);
            assertEquals(6, extruder.inventory().getStackInSlot(2).getCount());
            assertTrue(ItemStack.matches(shape, extruder.inventory().getStackInSlot(1)));
        });
    }

    @Test
    void smeltersMeltMetal(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity smelter = site.place(site.center(), "smelter/steel", BasicMachineBlockEntity.class);
            smelter.inventory().setStackInSlot(0, bronze("ingot", 1));
            heat(site, smelter, 2000);
            FluidStack molten = smelter.tanks().outputs().getFirst().getFluid();
            assertTrue(molten.is(GTFluids.get("molten.bronze")));
            assertEquals(144, molten.getAmount());
        });
    }

    /** With a tag and a bucket of water in it. */
    private static BasicMachineBlockEntity distillery(TestSite site, BlockPos pos) {
        BasicMachineBlockEntity distillery = site.place(pos, "distillery/steel", BasicMachineBlockEntity.class);
        distillery.inventory().setStackInSlot(0, GTSelectorTags.all().getFirst().toStack());
        assertEquals(1000, tank(site, pos, Direction.UP).fill(water(1000), FluidAction.EXECUTE));
        return distillery;
    }

    private static FluidPipeBlockEntity pipe(TestSite site, BlockPos pos, Direction... connections) {
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id("fluid_pipe/medium/bronze")).defaultBlockState();
        for (Direction side : connections) state = ConnectorBlock.withConnection(state, side, true);
        site.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        FluidPipeBlockEntity pipe = (FluidPipeBlockEntity) site.level.getBlockEntity(pos);
        pipe.onLoad();
        return pipe;
    }

    private static void light(TestSite site, BlockPos pos) {
        ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
        lighter.useOn(new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, lighter,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)));
    }

    private static void heat(TestSite site, BasicMachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, machine.getBlockPos(), Direction.DOWN)
                    .insert(EnergyType.HEAT, 1, HEAT, false);
            site.tick(1, machine);
        }
    }

    private static IFluidHandler tank(TestSite site, BlockPos pos) {
        return tank(site, pos, null);
    }

    private static IFluidHandler tank(TestSite site, BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    private static int output(BasicMachineBlockEntity machine) {
        return machine.tanks().outputs().getFirst().getFluidAmount();
    }

    private static FluidStack water(int amount) {
        return new FluidStack(GTFluids.get("water"), amount);
    }

    private static ItemStack bronze(String form, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("Bronze"), count);
    }
}
