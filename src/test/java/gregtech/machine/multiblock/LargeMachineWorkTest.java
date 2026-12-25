package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.multiblock.PartRole.Port;
import gregtech.machine.tank.FittingAccess;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every large machine with a real recipe, tick by tick, and what is special about some of them. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargeMachineWorkTest {
    private static final int ELECTROLYZER = 17103;
    private static final int CRUSHER = 17108;
    private static final int SHREDDER = 17109;
    private static final int IMPLOSION_COMPRESSOR = 17110;
    private static final int MATTER_FABRICATOR = 17199;

    /**
     * One job of a machine.
     *
     * @param power    what it gets each tick
     * @param runs     how often the original does the recipe at once with this much
     * @param eut      energy per tick of the recipe in the export
     * @param duration of the recipe in the export
     */
    private record Job(int number, long power, int runs, long eut, long duration, List<ItemStack> items, List<FluidStack> fluids) {}

    private static ItemStack of(String form, String material, int count) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        assertFalse(stack.isEmpty(), form + material);
        return stack;
    }

    private static ItemStack tag(int number) {
        return GTSelectorTags.all().get(number).toStack();
    }

    private static List<FluidStack> fluid(String name, int amount) {
        return List.of(MultiblockSite.fluid(name, amount));
    }

    /** The coke oven has a test of its own in {@link LargeMachinesTest}, because somebody has to light it. */
    private static List<Job> jobs() {
        return List.of(
                new Job(17100, 512, 16, 16, 64, List.of(new ItemStack(Items.SLIME_BALL, 16)), List.of()),
                new Job(17101, 512, 1, 64, 128, List.of(), fluid("oil", 25)),
                // Two dusts each, and a slot takes 64.
                new Job(17102, 512, 32, 16, 64, List.of(of("dust", "Copper", 32), new ItemStack(Items.REDSTONE, 32)), List.of()),
                new Job(ELECTROLYZER, 2048, 16, 28, 584, List.of(tag(0), of("dust", "Carborundum", 32)), List.of()),
                new Job(17104, 1, 64, 0, 16, List.of(new ItemStack(Items.WHITE_CARPET, 64)), fluid("dye.chemical.orange", 320)),
                new Job(17105, 1, 64, 0, 256, List.of(), fluid("latex", 1024)),
                new Job(17106, 512, 64, 16, 16, List.of(new ItemStack(Items.SAND, 64)), List.of()),
                // Luck may bring nine tiny piles from each.
                new Job(17107, 512, 7, 16, 144, List.of(of("crushed", "Galena", 7)), fluid("water", 6300)),
                new Job(CRUSHER, 4096, 64, 16, 32, List.of(new ItemStack(Items.COBBLESTONE, 64)), List.of()),
                new Job(SHREDDER, 512, 16, 16, 32, List.of(new ItemStack(Items.BONE, 16)), List.of()),
                new Job(IMPLOSION_COMPRESSOR, 1, 8, 0, 256, List.of(of("dust", "Diamond", 8), new ItemStack(Items.TNT, 64), tag(1)), List.of()),
                new Job(17111, 512, 1, 64, 64, List.of(), fluid("air", 200)),
                new Job(17112, 1, 16, 0, 3200, List.of(of("dust", "Apatite", 16), tag(2)), fluid("steam", 16 * 102_400)),
                new Job(17113, 512, 256, 16, 64, List.of(tag(0)), fluid("grapejuice", 256 * 50)),
                new Job(17114, 512, 32, 16, 16, List.of(new ItemStack(Items.CACTUS, 32)), List.of()),
                new Job(MATTER_FABRICATOR, 2_097_152, 64, 1, 2_621_440, List.of(), fluid("argon", 64 * 500)));
    }

    /** What the original works out in its checkRecipe, for machines that get at least what a recipe needs. */
    private static long ticks(Job job, LargeMachineBlock block) {
        var parameters = block.definition().parameters();
        boolean longer = parameters.getBoolean("gt.paradura");
        boolean time = block.processSettings().energyType() == EnergyType.TIME;
        long perTick = Math.max(1, longer || time ? job.eut : job.eut * job.runs);
        long total = perTick * job.duration * (longer ? job.runs : 1);
        long efficiency = parameters.contains("gt.eff") ? parameters.getLong("gt.eff") : 10_000;
        return Math.ceilDiv(Math.ceilDiv(total * 10_000, efficiency), job.power);
    }

    @Test
    void allWorkAsLongAsTheOriginal(MinecraftServer server) {
        List<Job> jobs = jobs();
        Set<Integer> tested = new HashSet<>(Set.of(17000));
        jobs.forEach(job -> tested.add(job.number));
        GTMultiblocks.largeMachines().forEach(machine -> assertTrue(tested.contains(machine.get().definition().id()), machine.getId().toString()));
        assertAll(jobs.stream().map(job -> () -> MultiblockSite.on(server, site -> run(site, job))));
    }

    private static void run(MultiblockSite site, Job job) {
        String name = "Machine " + job.number;
        var machine = site.build(job.number, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
        if (job.number == MATTER_FABRICATOR) addConversion(site);
        assertTrue(machine.formation().check(), name);
        // Without it the items would fall down. Towers and fermenters have a part there, and their outlets behind.
        if (site.state(site.center().below()).isAir()) site.level().setBlockAndUpdate(site.center().below(), Blocks.CHEST.defaultBlockState());
        var block = (LargeMachineBlock) machine.getBlockState().getBlock();
        for (ItemStack item : job.items) assertTrue(insert(site, job.number, item.copy()), name + " takes " + item);
        for (FluidStack fluid : job.fluids) assertTrue(fill(site, job.number, fluid), name + " takes " + fluid.getAmount());
        MachineRecipe recipe = machine.usualRecipe(machine.inputs()).orElseThrow(() -> new AssertionError(name + " has no recipe"));
        assertEquals(job.eut, recipe.energyPerTick(), name);
        assertEquals(job.duration, recipe.duration(), name);

        EnergyType type = block.processSettings().energyType();
        EnergyReceiver energy = type == EnergyType.TIME ? null : energy(site, job.number, type);
        long expected = ticks(job, block);
        for (long tick = 1; tick <= expected; tick++) {
            assertTrue(outputs(site, machine).isEmpty(), name + " is done before tick " + tick + " of " + expected);
            if (energy != null) assertEquals(1, energy.insert(type, job.power, 1, false), name);
            site.site().tick(1, machine);
            assertEquals(MachineActivity.ACTIVE, machine.activity(), name + " in tick " + tick);
        }
        Map<Object, Long> outputs = outputs(site, machine);
        Map<Object, Long> certain = new HashMap<>();
        recipe.outputs().forEach(output -> {
            if (output.chance() >= 10_000) certain.merge(output.item().getItem(), (long) output.item().getCount() * job.runs, Long::sum);
        });
        recipe.fluidOutputs().forEach(fluid -> certain.merge(fluid.getFluid(), (long) fluid.getAmount() * job.runs, Long::sum));
        assertFalse(outputs.isEmpty(), name + " is not done after " + expected + ": " + machine.process().state() + machine.inputs());
        certain.forEach((what, amount) -> assertEquals(amount, outputs.get(what), name + " " + what));
        // Everything was used but the selector tags.
        assertTrue(machine.inputs().items().stream().allMatch(item -> item.isEmpty() || GTSelectorTags.all().stream().anyMatch(tag -> item.is(tag.get()))), name);
        assertTrue(machine.inputs().fluids().stream().allMatch(FluidStack::isEmpty), name);
    }

    /** It takes four control and four conversion processors. */
    private static void addConversion(MultiblockSite site) {
        List<BlockPos> processors = new ArrayList<>();
        MultiblockSite.forEachPart(MATTER_FABRICATOR, site.center(), Direction.NORTH, (pos, part) -> {
            if (part.numbers().size() > 1) processors.add(pos);
        });
        processors.subList(0, 4).forEach(pos -> site.put(pos, 18204));
    }

    private static Map<Object, Long> outputs(MultiblockSite site, LargeMachineBlockEntity machine) {
        Map<Object, Long> found = new HashMap<>();
        for (int i = 0; i < machine.inventory().outputSlots(); i++) {
            ItemStack stack = machine.inventory().getStackInSlot(machine.inventory().outputSlot(i));
            if (!stack.isEmpty()) found.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
        }
        if (site.level().getBlockEntity(site.center().below()) instanceof ChestBlockEntity chest) {
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack stack = chest.getItem(i);
                if (!stack.isEmpty()) found.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
            }
        }
        IFluidHandler tanks = machine.fluidAccess(null);
        for (int i = machine.recipes().settings().fluidInputSlots(); tanks != null && i < tanks.getTanks(); i++) {
            FluidStack fluid = tanks.getFluidInTank(i);
            if (!fluid.isEmpty()) found.merge(fluid.getFluid(), (long) fluid.getAmount(), Long::sum);
        }
        return found;
    }

    /** Goes through every part, and makes sure that only those take something in whose role says so. */
    private static List<BlockPos> parts(int number, MultiblockSite site, Port port) {
        List<BlockPos> found = new ArrayList<>();
        MultiblockSite.forEachPart(number, site.center(), Direction.NORTH, (pos, part) -> {
            if (part.role().allows(port)) found.add(pos);
        });
        assertFalse(found.isEmpty(), number + " " + port);
        return found;
    }

    private static boolean insert(MultiblockSite site, int number, ItemStack stack) {
        MultiblockSite.forEachPart(number, site.center(), Direction.NORTH, (pos, part) -> {
            if (part.role().allows(Port.ITEM_IN)) return;
            IItemHandler items = site.items(pos, Direction.UP);
            for (int slot = 0; items != null && slot < items.getSlots(); slot++) assertEquals(stack.getCount(), items.insertItem(slot, stack, true).getCount());
        });
        IItemHandler items = site.items(parts(number, site, Port.ITEM_IN).getFirst(), Direction.UP);
        ItemStack rest = stack;
        for (int slot = 0; slot < items.getSlots() && !rest.isEmpty(); slot++) rest = items.insertItem(slot, rest, false);
        return rest.isEmpty();
    }

    private static boolean fill(MultiblockSite site, int number, FluidStack fluid) {
        MultiblockSite.forEachPart(number, site.center(), Direction.NORTH, (pos, part) -> {
            IFluidHandler tanks = part.role().allows(Port.FLUID_IN) ? null : site.fluids(pos, Direction.UP);
            if (tanks != null) assertEquals(0, tanks.fill(fluid, FluidAction.SIMULATE));
        });
        return site.fluids(parts(number, site, Port.FLUID_IN).getFirst(), Direction.UP).fill(fluid, FluidAction.EXECUTE) == fluid.getAmount();
    }

    private static EnergyReceiver energy(MultiblockSite site, int number, EnergyType type) {
        MultiblockSite.forEachPart(number, site.center(), Direction.NORTH, (pos, part) -> {
            for (Direction side : Direction.values()) {
                EnergyReceiver energy = site.energy(pos, side);
                boolean takes = energy != null && energy.takes(type);
                if (!part.role().allows(Port.ENERGY_IN)) assertFalse(takes, number + " at " + pos);
            }
        });
        return site.energy(parts(number, site, Port.ENERGY_IN).getFirst(), Direction.DOWN);
    }

    // What is special

    @Test
    void wheelsHurtWhoeverStandsOnThem(MinecraftServer server) {
        for (int number : List.of(CRUSHER, SHREDDER)) MultiblockSite.on(server, site -> {
            var machine = site.build(number, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
            LivingEntity onWheels = cow(site, site.center().offset(1, 3, 3));
            LivingEntity onWall = cow(site, site.center().offset(2, 3, 2));
            float health = onWheels.getHealth();
            site.site().tick(50, machine);
            assertEquals(health, onWheels.getHealth(), "It stands still");
            // Energy is enough, there does not have to be anything to do.
            energy(site, number, EnergyType.ROTATION).insert(EnergyType.ROTATION, 512, 1, false);
            site.site().tick(1, machine);
            assertEquals(health - 5, onWheels.getHealth());
            assertEquals(health, onWall.getHealth());
            assertEquals("gregtech." + (number == CRUSHER ? "crusher" : "shredder"), onWheels.getLastDamageSource().type().msgId());
        });
    }

    private static LivingEntity cow(MultiblockSite site, BlockPos pos) {
        LivingEntity cow = EntityType.COW.create(site.level());
        cow.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        cow.setOnGround(true);
        assertTrue(site.level().addFreshEntity(cow));
        return cow;
    }

    @Test
    void electrolyzersFlicker(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var machine = site.build(ELECTROLYZER, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
            assertEquals(Set.of(0), designs(site));
            insert(site, ELECTROLYZER, tag(0));
            insert(site, ELECTROLYZER, of("dust", "Carborundum", 2));
            energy(site, ELECTROLYZER, EnergyType.ELECTRICITY).insert(EnergyType.ELECTRICITY, 512, 1, false);
            site.site().tick(1, machine);
            Set<Integer> seen = new HashSet<>();
            for (int look = 0; look < 40; look++) {
                assertTrue(machine.formation().check());
                seen.addAll(designs(site));
            }
            assertEquals(Set.of(2, 3, 4, 5, 6, 7), seen);
            site.site().tick(50, machine);
            assertEquals(MachineActivity.INACTIVE, machine.activity());
            assertEquals(Set.of(0), designs(site));
        });
    }

    private static Set<Integer> designs(MultiblockSite site) {
        Set<Integer> designs = new HashSet<>();
        MultiblockSite.forEachPart(ELECTROLYZER, site.center(), Direction.NORTH, (pos, part) -> {
            if (pos.getY() > site.center().getY()) designs.add(site.state(pos).getValue(MultiblockPartBlock.DESIGN));
        });
        return designs;
    }

    @Test
    void someCanBeHeard(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var machine = site.build(IMPLOSION_COMPRESSOR, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
            insert(site, IMPLOSION_COMPRESSOR, of("dust", "Diamond", 1));
            insert(site, IMPLOSION_COMPRESSOR, new ItemStack(Items.TNT, 8));
            insert(site, IMPLOSION_COMPRESSOR, tag(1));
            assertEquals(List.of(SoundEvents.GENERIC_EXPLODE.value()), sounds(() -> site.site().tick(200, machine)), "Only at the start");
            assertEquals(List.of(SoundEvents.ITEM_BREAK), sounds(() -> {
                site.level().removeBlock(site.center().above(), false);
                site.site().tick(10, machine);
            }), "Machines that keep their progress break off like this");
        });
    }

    private static List<SoundEvent> sounds(Runnable action) {
        List<SoundEvent> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> heard.add(event.getSound().value());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            action.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        return heard;
    }

    /** Taps and funnels do not care what a part is for, but the machine has to be complete. */
    @Test
    void tapsAndFunnelsWorkOnEveryPart(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            site.build(17101, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
            BlockPos base = site.center().south().below();
            assertNull(site.fluids(base, Direction.DOWN), "Pipes find nothing there");
            IFluidHandler access = ((FittingAccess) site.part(base)).fittingFluids(Direction.DOWN);
            assertEquals(30, access.fill(MultiblockSite.fluid("oil", 30), FluidAction.EXECUTE));
            assertEquals(0, access.fill(MultiblockSite.fluid("latex", 30), FluidAction.EXECUTE), "There is no recipe for it");
            FluidStack drained = access.drain(10, FluidAction.EXECUTE);
            assertEquals("oil", GTFluids.definitionOf(drained.getFluid()).orElseThrow().name(), "Without results the inputs run out");
            assertEquals(20, access.drain(1000, FluidAction.SIMULATE).getAmount());
            site.level().removeBlock(site.center().above(), false);
            assertNull(((FittingAccess) site.part(base)).fittingFluids(Direction.DOWN));
        });
    }

    /** In the original a part whose machine is not loaded is as good as free. */
    @Test
    void machinesThatAreNotLoadedLoseTheirParts(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            BlockPos far = pos.east(100_000);
            assertFalse(site.level().isLoaded(far));
            var machine = site.main(17104, pos, Direction.NORTH, LargeMachineBlockEntity.class);
            MultiblockSite.forEachPart(17104, pos, Direction.NORTH, (place, part) -> {
                site.put(place, MultiblockSite.anyOf(part));
                CompoundTag tag = site.part(place).saveWithFullMetadata(site.level().registryAccess());
                tag.put("target", NbtUtils.writeBlockPos(far));
                site.part(place).loadWithComponents(tag, site.level().registryAccess());
                assertEquals(far, site.part(place).target());
            });
            assertTrue(machine.formation().check());
            assertNotNull(site.items(pos.south(), Direction.UP));
            assertEquals(pos, site.part(pos.south()).target());
        });
    }

    /** Coils of both kinds do, but not a mixture. Which ones it has makes no difference. */
    @Test
    void ovensTakeOneKindOfCoil(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var oven = site.build(17106, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
            List<BlockPos> coils = new ArrayList<>();
            MultiblockSite.forEachPart(17106, site.center(), Direction.NORTH, (pos, part) -> {
                if (part.numbers().size() > 1) coils.add(pos);
            });
            assertEquals(8, coils.size());
            for (BlockPos coil : coils) {
                assertTrue(oven.formation().check() == coil.equals(coils.getFirst()));
                site.put(coil, 18043);
            }
            assertTrue(oven.formation().check());
        });
    }
}
