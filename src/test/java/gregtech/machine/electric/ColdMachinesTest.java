package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Freezers and cryo mixers next to a cooler that runs on batteries, tick by tick, and what the heat behind it is good for. */
@ExtendWith(EphemeralTestServerProvider.class)
class ColdMachinesTest {
    private static final String FREEZER = "freezer/t1";
    private static final String CRYO_MIXER = "cryo_mixer/t1";
    /** The cooler makes 8 CU and 8 HU of each 32 EU. */
    private static final int PACKET = 8;
    /** At 16 CU. */
    private static final int SNOWBALL_TICKS = 16;
    private static final int CRYOTHEUM_TICKS = 32;
    private static final int LONGEST_WAIT = 20_000;

    /** A battery box, a cooler that it touches, and a crucible with tin behind that. */
    private record Setup(ElectricSite site, BatteryBoxBlockEntity box, ElectricConverterBlockEntity cooler, CrucibleBlockEntity crucible) {
        /** The cooler is in the middle, and the box next to it on some side, looking at it. */
        static Setup build(ElectricSite site, Direction coldSide, Direction boxSide, int batteries) {
            BlockPos pos = site.center();
            var box = site.machine(pos.relative(boxSide), "battery_box/lv", boxSide.getOpposite(), BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            for (int slot = 0; slot < batteries; slot++) box.inventory().setStackInSlot(slot, battery.withEnergy(battery.capacity()));
            var cooler = site.machine(pos, "cooler/electric/lv", coldSide, ElectricConverterBlockEntity.class);
            var crucible = site.site().place(pos.relative(coldSide.getOpposite()), "crucible/ceramic", CrucibleBlockEntity.class);
            crucible.inventory().setStackInSlot(0, MaterialItemLookup.stack("ingot", material("Tin"), 1));
            // A box looks after its batteries once per second. From then on it gives one packet for each of them.
            for (int tick = 0; cooler.process().energy() == 0; tick++) {
                assertTrue(tick <= 20, "The box gives nothing");
                site.tick(box);
            }
            cooler.process().clear();
            return new Setup(site, box, cooler, crucible);
        }

        void tick(BasicMachineBlockEntity machine) {
            site.tick(box, cooler, machine, crucible);
        }

        /** Whether the crucible has made liquid tin, which only the heat of the cooler can do. */
        boolean hasMoltenTin() {
            return !crucible.process().contents().isEmpty() && crucible.process().isMolten(material("Tin"));
        }

        /** Goes on until the tin melts. */
        void meltTin(BasicMachineBlockEntity machine) {
            int ticks = 0;
            while (!hasMoltenTin()) {
                assertTrue(ticks++ < LONGEST_WAIT, "It only has " + crucible.process().temperature() + " K");
                tick(machine);
            }
        }
    }

    @Test
    void batteriesMakeSnowAndMeltTin(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            // Cold goes east, into the back of the freezer, and heat goes west.
            Setup setup = Setup.build(site, Direction.EAST, Direction.DOWN, 2);
            var freezer = machine(site, site.center().east(), FREEZER, Direction.EAST);
            ChestBlockEntity chest = chestFor(site, freezer);
            freezer.inventory().setStackInSlot(0, tag(1));
            fill(site, freezer, "water", 4 * 250);
            long before = setup.crucible.process().temperature();
            for (int tick = 1; tick <= 4 * SNOWBALL_TICKS; tick++) {
                setup.tick(freezer);
                assertEquals(MachineActivity.ACTIVE, freezer.activity(), "after " + tick + " ticks");
                assertEquals(tick / SNOWBALL_TICKS, chest.countItem(Items.SNOWBALL), "after " + tick + " ticks");
            }
            assertTrue(setup.crucible.process().temperature() > before, "The heat arrived at the same time");
            assertTrue(freezer.inventory().getStackInSlot(0).is(tag(1).getItem()), "The tag stays");
            setup.meltTin(freezer);
        });
    }

    @Test
    void batteriesMakeCryotheumAndMeltTin(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            // Cold goes up, into the bottom of the mixer, and heat goes down.
            Setup setup = Setup.build(site, Direction.UP, Direction.WEST, 2);
            var mixer = machine(site, site.center().above(), CRYO_MIXER, Direction.EAST);
            ChestBlockEntity chest = chestFor(site, mixer);
            mixer.inventory().setStackInSlot(0, stack("dust", "Redstone", 6));
            mixer.inventory().setStackInSlot(1, stack("dustTiny", "Blizz", 6));
            mixer.inventory().setStackInSlot(2, stack("dust", "Niter", 6));
            fill(site, mixer, "water", 6 * 250);
            ItemStack cryotheum = stack("dust", "Cryotheum", 1);
            long before = setup.crucible.process().temperature();
            // It does up to four at once, which takes four times as long.
            for (int tick = 1; tick <= 6 * CRYOTHEUM_TICKS; tick++) {
                setup.tick(mixer);
                int batches = tick < 4 * CRYOTHEUM_TICKS ? 0 : tick < 6 * CRYOTHEUM_TICKS ? 4 : 6;
                assertEquals(2 * batches, chest.countItem(cryotheum.getItem()), "after " + tick + " ticks");
            }
            assertTrue(setup.crucible.process().temperature() > before, "The heat arrived at the same time");
            assertTrue(mixer.inputs().isEmpty());
            setup.meltTin(mixer);
        });
    }

    /**
     * Small packets add up, but only within a tick, because a machine keeps nothing for the next one. The 8 CU of a single
     * battery never become the 16 that a freezer needs. The original does the same.
     */
    @Test
    void oneBatteryIsTooLittle(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Setup setup = Setup.build(site, Direction.EAST, Direction.DOWN, 1);
            var freezer = machine(site, site.center().east(), FREEZER, Direction.EAST);
            ChestBlockEntity chest = chestFor(site, freezer);
            freezer.inventory().setStackInSlot(0, tag(1));
            fill(site, freezer, "water", 4 * 250);
            for (int tick = 1; tick <= 400; tick++) {
                setup.tick(freezer);
                assertEquals(MachineActivity.INACTIVE, freezer.activity(), "after " + tick + " ticks");
            }
            assertTrue(chest.isEmpty());
            // Another cooler cannot help, because there is only one side for it. More current can.
            var battery = setup.box.inventory().getStackInSlot(0).copy();
            setup.box.inventory().setStackInSlot(1, battery);
            for (int tick = 0; chest.isEmpty(); tick++) {
                assertTrue(tick <= 2 * SNOWBALL_TICKS, "Two batteries are too little as well");
                setup.tick(freezer);
            }
        });
    }

    /** Freezing iron takes 128 CU. The second freezer can do that, with a cooler that is two tiers better. */
    @Test
    void ironFreezesInTheSecondFreezer(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var cooler = site.machine(pos, "cooler/electric/hv", Direction.EAST, ElectricConverterBlockEntity.class);
            for (String tier : new String[] {"freezer/t2", FREEZER}) {
                var freezer = machine(site, pos.east(), tier, Direction.EAST);
                ChestBlockEntity chest = chestFor(site, freezer);
                freezer.inventory().setStackInSlot(0, stack("plate", "Iron", 2));
                boolean isStrong = !tier.equals(FREEZER);
                for (int tick = 1; tick <= 2 * 144; tick++) {
                    assertEquals(1, site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 512, 1));
                    site.tick(cooler, freezer);
                    assertEquals(isStrong ? tick / 144 : 0, chest.countItem(stack("plate", "FrozenIron", 1).getItem()), tier + " after " + tick + " ticks");
                }
                site.site().level.removeBlock(chest.getBlockPos(), false);
                site.site().level.removeBlock(pos.east(), false);
            }
        });
    }

    /** All five tiers take cold only from behind or from below. */
    @Test
    void onlyOneSideTakesCold(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            for (String kind : new String[] {"freezer", "cryo_mixer"}) {
                assertEquals(5, GTMachines.basicMachines(kind).size());
                for (DeferredBlock<BasicMachineBlock> tier : GTMachines.basicMachines(kind)) {
                    for (Direction facing : Direction.Plane.HORIZONTAL) {
                        machine(site, pos, tier.getId().getPath(), facing);
                        Direction expected = kind.equals("freezer") ? facing.getOpposite() : Direction.DOWN;
                        for (Direction side : Direction.values()) {
                            if (side == expected) assertNotNull(site.receiver(pos, side), tier.getId() + " " + side);
                            else assertNull(site.receiver(pos, side), tier.getId() + " " + side);
                        }
                        assertEquals(0, site.insert(pos, expected, EnergyType.HEAT, 1, 16));
                        assertEquals(0, site.insert(pos, expected, EnergyType.ELECTRICITY, 32, 1));
                        assertEquals(16, site.insert(pos, expected, EnergyType.COLD, 1, 16));
                    }
                }
            }
        });
    }

    /** The same on every side of a real cooler: only its front counts, and only where the machine takes cold. */
    @Test
    void coolersReachAMachineOnOneSideOnly(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            for (String id : new String[] {FREEZER, CRYO_MIXER}) {
                Direction expected = id.equals(FREEZER) ? Direction.WEST : Direction.DOWN;
                for (Direction side : Direction.values()) {
                    for (Direction facing : Direction.values()) {
                        var machine = machine(site, pos, id, Direction.EAST);
                        var cooler = site.machine(pos.relative(side), "cooler/electric/lv", facing, ElectricConverterBlockEntity.class);
                        Direction input = facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
                        assertEquals(2, site.insert(pos.relative(side), input, EnergyType.ELECTRICITY, 32, 2));
                        assertEquals(0, site.insert(pos.relative(side), facing, EnergyType.ELECTRICITY, 32, 2), "The front gives cold");
                        assertEquals(0, site.insert(pos.relative(side), facing.getOpposite(), EnergyType.ELECTRICITY, 32, 2), "The back gives heat");
                        site.tick(cooler);
                        boolean arrives = side == expected && facing == side.getOpposite();
                        assertEquals(arrives ? 2 * PACKET : 0, machine.process().state().storedEnergy(), id + ", cooler " + side + " looks " + facing);
                        site.site().level.removeBlock(pos.relative(side), false);
                        site.site().level.removeBlock(pos, false);
                    }
                }
            }
        });
    }

    private static BasicMachineBlockEntity machine(ElectricSite site, BlockPos pos, String id, Direction facing) {
        Block block = BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow();
        site.site().level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(MachineBlock.FACING, facing));
        return (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
    }

    /** Both push what they have made out to their right. */
    private static ChestBlockEntity chestFor(ElectricSite site, BasicMachineBlockEntity machine) {
        BlockPos pos = machine.getBlockPos().relative(machine.getBlockState().getValue(MachineBlock.FACING).getCounterClockWise());
        site.site().level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site().level.getBlockEntity(pos);
    }

    /** Through the left side, like a pipe. */
    private static void fill(ElectricSite site, BasicMachineBlockEntity machine, String fluid, int amount) {
        Direction left = machine.getBlockState().getValue(MachineBlock.FACING).getClockWise();
        var access = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, machine.getBlockPos(), left);
        assertEquals(amount, access.fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE));
    }

    private static ItemStack tag(int number) {
        return GTSelectorTags.all().get(number).toStack();
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, material(material), count);
    }
}
