package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Electric mixers, looms and sifters next to those with other power, and slicers and lightning processors, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class SharedRecipeMachinesTest {
    /** Two batteries in a box give two packets of 32 EU, and a machine for LV takes in both. */
    private static final int POWER = 64;
    private static final int CONCRETE = 144;
    private static final List<String> TIERS = List.of("lv", "mv", "hv", "ev", "iv");
    private static final int LONGEST_WAIT = 5_000;
    /** All machines here look to the east, so that their left is in the south. */
    private static final Map<String, Set<Direction>> ENERGY_SIDES = Map.of(
            "electric_mixer", Set.of(Direction.DOWN), "electric_loom", Set.of(Direction.NORTH, Direction.SOUTH),
            "electric_sifter", Set.of(Direction.WEST), "slicer", Set.of(Direction.WEST), "lightning_processor", Set.of(Direction.WEST));

    /** A machine right in front of a battery box. */
    private record Setup(ElectricSite site, BatteryBoxBlockEntity box, BasicMachineBlockEntity machine) {
        static Setup build(ElectricSite site, String id, Direction side) {
            BasicMachineBlockEntity machine = place(site, id);
            BatteryBoxBlockEntity box = site.machine(site.center().relative(side), "battery_box/lv", side.getOpposite(), BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            for (int slot = 0; slot < 2; slot++) box.inventory().setStackInSlot(slot, battery.withEnergy(battery.capacity()));
            // The box looks at its batteries once per second.
            for (int i = 0; i < 25; i++) site.tick(box, machine);
            return new Setup(site, box, machine);
        }

        void tick(int times) {
            for (int i = 0; i < times; i++) site.tick(box, machine);
        }

        /** Until it is done with everything. */
        int work() {
            tick(1);
            assertTrue(machine.process().hasJob(), machine.inputs().toString());
            int ticks = 1;
            while (machine.process().hasJob()) {
                tick(1);
                assertTrue(++ticks < LONGEST_WAIT, machine.process().state().toString());
            }
            return ticks;
        }
    }

    private static BasicMachineBlockEntity place(ElectricSite site, String id) {
        site.site().level.setBlockAndUpdate(site.center(), BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow()
                .defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        return (BasicMachineBlockEntity) site.site().level.getBlockEntity(site.center());
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    @Test
    void theyDifferFromTheOthersWhereTheyShould(MinecraftServer server) {
        for (String kind : List.of("mixer", "loom", "sifter")) {
            var others = GTMachines.basicMachines(kind);
            var electric = GTMachines.basicMachines("electric_" + kind);
            assertEquals(TIERS.stream().map(tier -> "electric_" + kind + "/" + tier).toList(), electric.stream().map(machine -> machine.getId().getPath()).toList());
            others.forEach(machine -> assertNotEquals(EnergyType.ELECTRICITY, machine.get().processSettings().energyType()));
            electric.forEach(machine -> {
                assertEquals(EnergyType.ELECTRICITY, machine.get().processSettings().energyType());
                assertFalse(machine.get().processSettings().energyType().alternates());
                assertEquals(5_000, machine.get().processSettings().efficiency());
                assertTrue(machine.get().definition().displayName().startsWith("Electric "));
                assertEquals("electric" + kind, machine.get().texture());
                // The original's screens name the recipes and not the machine.
                assertEquals(others.getFirst().get().type().titleKey(), machine.get().type().titleKey());
                assertEquals(others.getFirst().get().screenTexture(), machine.get().screenTexture());
                assertEquals(others.getFirst().get().type().recipes(), machine.get().type().recipes());
            });
        }
        assertEquals(List.of(4, 8, 16, 32, 64), GTMachines.basicMachines("electric_mixer").stream().map(machine -> machine.get().processSettings().parallelRuns()).toList());
        assertEquals(List.of(4, 8, 16, 32), GTMachines.basicMachines("sifter").stream().map(machine -> machine.get().processSettings().parallelRuns()).toList());
        GTMachines.basicMachines("electric_sifter").forEach(machine -> assertEquals(1, machine.get().processSettings().parallelRuns()));
    }

    @Test
    void batteryBoxesOnlyWorkOnTheRightSides(MinecraftServer server) {
        ENERGY_SIDES.forEach((machine, sides) -> ElectricSite.on(server, site -> {
            Set<Direction> working = EnumSet.noneOf(Direction.class);
            for (Direction side : Direction.values()) {
                Setup setup = Setup.build(site, machine + "/lv", side);
                if (setup.machine.activity() == MachineActivity.RUNNING) working.add(side);
                site.site().level.removeBlock(setup.box.getBlockPos(), false);
                site.site().level.removeBlock(site.center(), false);
            }
            assertEquals(sides, working, machine);
        }));
    }

    @Test
    void aMixerMakesFourBatchesAtOnce(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Setup setup = Setup.build(site, "electric_mixer/lv", Direction.DOWN);
            BasicMachineBlockEntity machine = setup.machine;
            assertEquals(4000, machine.fluidAccess(Direction.UP).fill(fluid("water", 4000), FluidAction.EXECUTE));
            machine.inventory().setStackInSlot(0, stack("dust", "Concrete", 4));
            // 16 ticks at 16 EU, twice as much for its efficiency, and all of that four times.
            assertEquals(16 * 16 * 2 * 4 / POWER, setup.work());
            assertEquals(4 * CONCRETE, machine.fluidAccess(Direction.NORTH).getFluidInTank(0).getAmount());
            assertEquals(4 * CONCRETE, machine.fluidAccess(Direction.WEST).getFluidInTank(0).getAmount());
            assertTrue(machine.inventory().getStackInSlot(0).isEmpty());
        });
    }

    /** They have room for two batches, however many times a machine does a recipe at once. */
    @Test
    void tanksGrowWithTheParallelRuns(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            int bronze = place(site, "mixer/bronze").fluidAccess(Direction.UP).fill(fluid("water", Integer.MAX_VALUE), FluidAction.SIMULATE);
            for (int i = 0; i < TIERS.size(); i++) {
                var tank = place(site, "electric_mixer/" + TIERS.get(i)).fluidAccess(Direction.UP);
                assertEquals(bronze << i, tank.fill(fluid("water", Integer.MAX_VALUE), FluidAction.SIMULATE), TIERS.get(i));
            }
        });
    }

    @Test
    void aLoomWeavesWool(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (Direction side : ENERGY_SIDES.get("electric_loom")) {
                Setup setup = Setup.build(site, "electric_loom/lv", side);
                // It would drop the wool otherwise.
                site.site().level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
                setup.machine.inventory().setStackInSlot(0, GTSelectorTags.all().getFirst().toStack());
                setup.machine.inventory().setStackInSlot(1, new ItemStack(Items.STRING, 8));
                // One after the other.
                assertEquals(16 * 16 * 2 / POWER, setup.work());
                assertEquals(1, setup.machine.inventory().getStackInSlot(setup.machine.inventory().outputSlot(0)).getCount());
                assertEquals(16 * 16 * 2 / POWER, setup.work());
                ItemStack wool = setup.machine.inventory().getStackInSlot(setup.machine.inventory().outputSlot(0));
                assertTrue(wool.is(Items.WHITE_WOOL) && wool.getCount() == 2, wool.toString());
                assertEquals(1, setup.machine.inventory().getStackInSlot(0).getCount(), "The tag stays");
                site.site().level.removeBlock(setup.box.getBlockPos(), false);
                site.site().level.removeBlock(site.center(), false);
            }
        });
    }

    /** The current always comes from the same direction, which a sifter with strokes would wait to change. */
    @Test
    void aSifterNeedsNoStrokes(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            ItemStack ore = stack("crushedPurified", "Ruby", 1);
            Setup setup = Setup.build(site, "electric_sifter/lv", Direction.WEST);
            setup.machine.inventory().setStackInSlot(0, ore.copy());
            assertEquals(144 * 16 * 2 / POWER, setup.work());
            assertTrue(setup.machine.inventory().getStackInSlot(0).isEmpty());

            BasicMachineBlockEntity withStrokes = place(site, "sifter/bronze");
            withStrokes.inventory().setStackInSlot(0, ore.copy());
            for (int i = 0; i < 1000; i++) {
                assertEquals(1, site.insert(site.center(), Direction.WEST, EnergyType.PISTON, 32, 1));
                site.tick(withStrokes);
            }
            assertTrue(withStrokes.process().hasJob());
        });
    }

    @Test
    void lightningMakesHydrogenPeroxide(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Setup setup = Setup.build(site, "lightning_processor/lv", Direction.WEST);
            var tanks = setup.machine.fluidAccess(Direction.UP);
            assertEquals(120, tanks.fill(fluid("water", 120), FluidAction.EXECUTE));
            assertEquals(40, tanks.fill(fluid("oxygen", 40), FluidAction.EXECUTE));
            setup.machine.inventory().setStackInSlot(0, GTSelectorTags.all().get(1).toStack());
            assertEquals(20 * 64 / POWER, setup.work());
            assertEquals(20 * 64 / POWER, setup.work());
            assertTrue(FluidStack.matches(fluid("hydrogenperoxide", 160), setup.machine.fluidAccess(Direction.DOWN).getFluidInTank(0)));

            // Nitrogen monoxide takes 256 EU per tick, which is too much for LV.
            setup.machine.inventory().setStackInSlot(0, GTSelectorTags.all().get(2).toStack());
            tanks.fill(fluid("nitrogen", 10), FluidAction.EXECUTE);
            tanks.fill(fluid("oxygen", 10), FluidAction.EXECUTE);
            setup.tick(100);
            assertEquals(MachineActivity.RUNNING, setup.machine.activity());
        });
    }

    /** Only possible once there are blades. */
    @Test
    void aSlicerKeepsItsBlades(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var blades = OldItems.find(OldItems.TECHNOLOGICAL, 10903).stream().findFirst();
            if (blades.isEmpty()) return;
            Setup setup = Setup.build(site, "slicer/lv", Direction.WEST);
            site.site().level.setBlockAndUpdate(site.center().north(), Blocks.STONE.defaultBlockState());
            var inventory = setup.machine.inventory();
            inventory.setStackInSlot(0, new ItemStack(Items.MELON));
            inventory.setStackInSlot(1, new ItemStack(blades.get()));
            assertEquals(16 * 16 / POWER, setup.work());
            assertTrue(inventory.getStackInSlot(0).isEmpty());
            assertTrue(inventory.getStackInSlot(1).is(blades.get()));
            assertTrue(ItemStack.matches(new ItemStack(Items.MELON_SLICE, 8), inventory.getStackInSlot(inventory.outputSlot(0))));
            assertTrue(ItemStack.matches(new ItemStack(Items.MELON_SEEDS), inventory.getStackInSlot(inventory.outputSlot(1))));
        });
    }

    /** What the one with an axle did last does not matter to the electric one. */
    @Test
    void everyMixerRemembersItsOwnRecipe(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BasicMachineBlockEntity turned = site.site().place(site.center().above(2), "mixer/bronze", BasicMachineBlockEntity.class);
            BasicMachineBlockEntity electric = place(site, "electric_mixer/lv");
            for (BasicMachineBlockEntity mixer : List.of(turned, electric)) {
                mixer.fluidAccess(Direction.UP).fill(fluid("water", 1000), FluidAction.EXECUTE);
                mixer.inventory().setStackInSlot(0, stack("dust", "Concrete", 8));
                if (mixer == turned) assertTrue(makes(mixer, "concrete"));
                mixer.inventory().setStackInSlot(1, stack("dust", "Sand", 2));
                mixer.inventory().setStackInSlot(2, stack("dustSmall", "Clay", 1));
            }
            assertTrue(makes(turned, "concrete"));
            assertTrue(makes(electric, "ic2constructionfoam"));
            assertTrue(makes(turned, "concrete"));
        });
    }

    private static boolean makes(BasicMachineBlockEntity machine, String fluid) {
        return machine.usualRecipe(machine.inputs()).orElseThrow().fluidOutputs().getFirst().is(GTFluids.get(fluid));
    }
}
