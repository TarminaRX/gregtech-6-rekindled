package gregtech.machine.reactor;

import gregtech.GregTech;
import gregtech.cover.CoverTicker;
import gregtech.cover.Covers;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.multiblock.power.LargeBoilerBlockEntity;
import gregtech.machine.multiblock.power.LargeHeatExchangerBlockEntity;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.pipe.FluidPipeTicker;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTReactors;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static gregtech.machine.reactor.ReactorSite.NAQUADRIA;
import static gregtech.machine.reactor.ReactorSite.URANIUM_235;
import static gregtech.machine.reactor.ReactorSite.fluid;
import static gregtech.machine.reactor.ReactorSite.rod;
import static gregtech.machine.reactor.ReactorSite.tool;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reactor cores in a world. {@link ReactorSamplesTest} covers what happens inside. */
@ExtendWith(EphemeralTestServerProvider.class)
class ReactorTest {
    private static final int EXCHANGER = 17197;
    private static final int BIG_BOILER = 17203;
    private static final int HEAT_PER_LITRE = 20;
    private static final int COOLANT = 30_000;

    private static FluidPipeBlockEntity pipe(MultiblockSite site, BlockPos pos, Direction... connections) {
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id("fluid_pipe/medium/tungstensteel")).defaultBlockState();
        for (Direction side : connections) state = ConnectorBlock.withConnection(state, side, true);
        site.level().setBlockAndUpdate(pos, state);
        FluidPipeBlockEntity pipe = (FluidPipeBlockEntity) site.level().getBlockEntity(pos);
        pipe.onLoad();
        return pipe;
    }

    /** Coolant goes round between a reactor and a large heat exchanger, whose heat boils water. Nothing gets lost on the way. */
    @Test
    void aReactorHeatsABoilerWithCoolantInPipes(MinecraftServer server) {
        MultiblockSite.on(server, large -> {
            ReactorSite site = ReactorSite.in(large.site());
            BlockPos main = large.center();
            var exchanger = large.build(EXCHANGER, main, Direction.DOWN, LargeHeatExchangerBlockEntity.class);
            // On all of its eight outlets.
            var boiler = large.build(BIG_BOILER, main.above(3).north(), Direction.NORTH, LargeBoilerBlockEntity.class);
            assertTrue(exchanger.formation().isFormed() && boiler.formation().isFormed());

            // The cold side leads down and to the reactor, the hot one from its other side up to the exchanger.
            BlockPos reactorPos = main.below(2).east(2);
            var pipes = List.of(pipe(large, main.below(), Direction.UP, Direction.DOWN), pipe(large, main.below(2), Direction.UP, Direction.EAST),
                    pipe(large, main.below(2).east(), Direction.WEST, Direction.EAST), pipe(large, reactorPos.south(), Direction.NORTH, Direction.UP),
                    pipe(large, main.below().offset(2, 0, 1), Direction.DOWN, Direction.WEST), pipe(large, main.below().offset(1, 0, 1), Direction.EAST, Direction.UP));
            ReactorCoreBlockEntity reactor = site.core(reactorPos, 4, URANIUM_235, URANIUM_235, URANIUM_235, URANIUM_235);
            site.turn(reactorPos, Direction.SOUTH, Direction.SOUTH);
            assertEquals(COOLANT, site.tanks(reactorPos, Direction.WEST).fill(fluid("ic2coolant", COOLANT), FluidAction.EXECUTE));

            long made = 0;
            for (int tick = 0; tick < 1_200; tick++) {
                FluidPipeTicker.tick(large.level());
                large.site().tick(1, exchanger);
                site.tick(1, reactor);
                made += reactor.process().heatOfLastTick();
            }
            assertTrue(reactor.process().isRunning() && reactor.process().rod(0) != null, "It has not melted");
            // 128 of their own and at least 128 of each neighbour, four times each in this coolant.
            assertTrue(reactor.process().neutrons(0) > 4 * 3 * 32, "Only " + reactor.process().neutrons(0));
            long inPipes = pipes.stream().mapToLong(pipe -> pipe.access(null).getFluidInTank(0).getAmount()).sum();
            long hot = reactor.process().hotAmount() + exchanger.process().hotTank().amount()
                    + pipes.stream().map(pipe -> pipe.access(null).getFluidInTank(0)).filter(content -> content.is(fluid("ic2hotcoolant", 1).getFluid())).mapToLong(content -> content.getAmount()).sum();
            assertEquals(COOLANT, inPipes + reactor.process().coolantAmount() + reactor.process().hotAmount()
                    + exchanger.process().hotTank().amount() + exchanger.process().coldTank().amount());
            long arrived = boiler.process().process().heat();
            assertTrue(arrived > made / 2, arrived + " of " + made);
            long lost = made - arrived - hot * HEAT_PER_LITRE - reactor.process().energy() - exchanger.process().energy();
            // The exchanger throws away what cannot be shared by eight.
            assertTrue(lost >= 0 && lost < 8 * 1_200, "Lost " + lost + " of " + made);
        });
    }

    @Test
    void withoutCoolantItMeltsDown(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            ReactorCoreBlockEntity reactor = site.core(site.center(), 4, NAQUADRIA, NAQUADRIA, NAQUADRIA, NAQUADRIA);
            site.turn(site.center(), Direction.UP, Direction.UP);
            assertEquals(2_000, site.tanks(site.center(), Direction.NORTH).fill(fluid("ic2coolant", 2_000), FluidAction.EXECUTE));
            LivingEntity cow = EntityType.COW.create(site.site.level);
            cow.setPos(site.center().getX() + 3.5, site.center().getY(), site.center().getZ() + 0.5);
            site.site.level.addFreshEntity(cow);

            int ticks = 0;
            for (; ticks < 200 && reactor.process().rod(0) != null; ticks++) site.tick(1, reactor);
            assertTrue(ticks > 20 && ticks < 200, "After " + ticks);
            for (int slot = 0; slot < 4; slot++) assertTrue(reactor.rodIn(slot).isEmpty());
            assertFalse(reactor.isRemoved(), "As in the original, only the rods are gone");
            assertFalse(cow.getActiveEffects().isEmpty(), "It radiates");

            // Nothing is left that could go on.
            site.tick(40, reactor);
            assertFalse(reactor.process().isRunning());
            assertEquals(0, reactor.process().allNeutrons());
        });
    }

    /** As soon as hot coolant cannot leave, there is no room for more. */
    @Test
    void itAlsoMeltsIfTheHotCoolantStays(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            ReactorCoreBlockEntity reactor = site.core(site.center(), 1, NAQUADRIA);
            site.turn(site.center(), Direction.UP, Direction.UP);
            reactor.process().setHot("steam", 1);
            site.tanks(site.center(), Direction.NORTH).fill(fluid("ic2coolant", 64_000), FluidAction.EXECUTE);
            site.tick(60, reactor);
            assertTrue(reactor.rodIn(0).isEmpty(), "Another fluid is in the way");
        });
    }

    @Test
    void neighboursShareNeutronsAlsoThroughExtenders(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos west = site.center();
            ReactorCoreBlockEntity first = site.core(west, 1, URANIUM_235);
            ReactorCoreBlockEntity second = site.core(west.east(), 1, URANIUM_235);
            for (ReactorCoreBlockEntity core : List.of(first, second)) core.process().setCoolant(Coolant.HELIUM, 64_000);
            site.tick(20, first, second);
            // 32 of its own, and half of 32 from each side of the other.
            assertEquals(32 + 16, first.process().neutrons(0));
            assertEquals(first.process().neutrons(0), second.process().neutrons(0));

            site.site.level.removeBlock(west.east(), false);
            ReactorCoreBlockEntity far = site.core(west.east(2), 1, URANIUM_235);
            far.process().setCoolant(Coolant.HELIUM, 64_000);
            first = site.core(west, 1, URANIUM_235);
            first.process().setCoolant(Coolant.HELIUM, 64_000);
            site.time = 0;
            site.tick(20, first, far);
            assertEquals(32, first.process().neutrons(0), "Too far away");
            BlockState bridge = BuiltInRegistries.BLOCK.get(GTExtenders.all().get(30755).getId()).defaultBlockState();
            site.site.level.setBlockAndUpdate(west.east(), bridge);
            site.tick(20, first, far);
            assertTrue(first.process().neutrons(0) >= 48, "Only " + first.process().neutrons(0));
        });
    }

    @Test
    void fluidsLeaveThroughTheirSides(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            ReactorCoreBlockEntity reactor = site.core(pos, 4);
            site.turn(pos, Direction.EAST, Direction.WEST);
            site.site.place(pos.east(), "drum/stainless_steel", BlockEntity.class);
            site.site.place(pos.west(), "drum/stainless_steel", BlockEntity.class);
            assertEquals(0, site.tanks(pos, Direction.UP).fill(fluid("water", 1_000), FluidAction.EXECUTE), "Only distilled water");
            for (Coolant coolant : Coolant.values()) assertTrue(site.tanks(pos, Direction.UP).fill(fluid(coolant.fluid(), 1), FluidAction.SIMULATE) == 1, coolant.fluid());
            assertEquals(ReactorProcess.TANK_CAPACITY, site.tanks(pos, Direction.UP).fill(fluid("helium", 100_000), FluidAction.EXECUTE));
            assertEquals(0, site.tanks(pos, Direction.UP).fill(fluid("carbondioxide", 1), FluidAction.EXECUTE));
            assertTrue(site.tanks(pos, Direction.UP).drain(100, FluidAction.EXECUTE).isEmpty(), "Pipes only get hot coolant");
            assertEquals(100, reactor.fittingFluids(Direction.UP).drain(100, FluidAction.SIMULATE).getAmount(), "But a tap can");
            site.site.tick(1, reactor);
            assertEquals(32_000, reactor.process().coolantAmount());
            assertEquals(32_000, site.tanks(pos.west(), Direction.EAST).getFluidInTank(0).getAmount());

            reactor.process().setHot("hothelium", 500);
            site.site.tick(1, reactor);
            assertNull(reactor.process().hotFluid());
            assertEquals(500, site.tanks(pos.east(), Direction.WEST).getFluidInTank(0).getAmount());

            // With both on the same side, the cold one stays.
            site.turn(pos, Direction.EAST, Direction.EAST);
            reactor.process().setCoolant(Coolant.HELIUM, 60_000);
            site.site.tick(1, reactor);
            assertEquals(60_000, reactor.process().coolantAmount());
        });
    }

    @Test
    void rodsGoInAndOutByHand(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            ReactorCoreBlockEntity reactor = site.core(pos, 4);
            double[][] corners = {{0.2, 0.2}, {0.2, 0.8}, {0.8, 0.2}, {0.8, 0.8}};
            for (int slot = 0; slot < 4; slot++) {
                reactor.process().setStopped(false);
                ServerPlayer player = site.player(rod(URANIUM_235).copyWithCount(3));
                site.click(player, pos, Direction.NORTH, 0.5, 0.5, 0);
                assertNull(reactor.process().rod(slot), "Only from above");
                site.click(player, pos, Direction.UP, corners[slot][0], 1, corners[slot][1]);
                assertNotNull(reactor.process().rod(slot));
                assertEquals(2, player.getMainHandItem().getCount());
                assertTrue(reactor.process().isStopped());
                site.click(player, pos, Direction.UP, corners[slot][0], 1, corners[slot][1]);
                assertEquals(2, player.getMainHandItem().getCount(), "It is full");
            }
            reactor.process().setStopped(false);
            reactor.process().setCoolant(Coolant.DISTILLED_WATER, 64_000);
            site.tick(1, reactor);
            ItemStack used = reactor.rodIn(1);
            assertEquals(1_200_000_000 - 400, used.get(GTReactors.ROD_STATE).durability(), "Water moderates, so it wears four times as fast");

            ServerPlayer player = site.player(tool(GTTools.PINCERS.get()));
            site.click(player, pos, Direction.NORTH, 0.2, 0.5, 0);
            assertNotNull(reactor.process().rod(1));
            site.click(player, pos, Direction.UP, 0.2, 1, 0.8);
            assertNull(reactor.process().rod(1));
            assertTrue(player.getInventory().contains(used), "Exactly this one");
            assertEquals(1, player.getInventory().countItem(used.getItem()));

            // The others drop when it is broken, and with them what they have been through.
            List<ItemEntity> dropped = site.site.itemsDroppedBy(() -> site.site.level.destroyBlock(pos, false));
            assertEquals(3, dropped.stream().filter(item -> ItemStack.isSameItemSameComponents(item.getItem(), used)).count());
            assertEquals(3, dropped.size());
        });
    }

    @Test
    void machinesOnlyReachSlotsThatAreOff(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            LargeReactorCoreBlockEntity reactor = (LargeReactorCoreBlockEntity) site.core(pos, 4);
            assertNull(site.items(pos, Direction.NORTH));
            var slots = site.items(pos, Direction.UP);
            assertEquals(4, slots.getSlots());
            assertEquals(5, slots.insertItem(0, rod(URANIUM_235).copyWithCount(5), false).getCount(), "It is on");
            reactor.adjust(0b0110);
            assertEquals(5, slots.insertItem(0, rod(URANIUM_235).copyWithCount(5), false).getCount());
            assertEquals(4, slots.insertItem(1, rod(URANIUM_235).copyWithCount(5), true).getCount());
            assertNull(reactor.process().rod(1), "That was only a question");
            assertEquals(4, slots.insertItem(1, rod(URANIUM_235).copyWithCount(5), false).getCount());
            assertEquals(4, slots.insertItem(1, rod(URANIUM_235).copyWithCount(4), false).getCount());
            assertEquals(1, slots.insertItem(2, new ItemStack(Items.STICK), false).getCount());
            assertFalse(reactor.process().isStopped());
            reactor.adjust(0);
            assertTrue(slots.extractItem(1, 1, false).isEmpty());
            reactor.switchOn(false);
            assertEquals(1, slots.extractItem(1, 1, true).getCount());
            assertEquals(1, slots.extractItem(1, 64, false).getCount());
            assertTrue(slots.extractItem(1, 1, false).isEmpty());

            // A hopper fills all slots, but only one rod into each.
            site.site.level.setBlockAndUpdate(pos.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            HopperBlockEntity hopper = (HopperBlockEntity) site.site.level.getBlockEntity(pos.above());
            hopper.setItem(0, rod(9203).copyWithCount(6));
            for (int i = 0; i < 100; i++) site.site.tick(1, hopper);
            assertEquals(2, hopper.getItem(0).getCount());
            for (int slot = 0; slot < 4; slot++) assertTrue(reactor.rodIn(slot).is(rod(9203).getItem()));
            assertTrue(reactor.rodIn(0).getComponentsPatch().isEmpty(), "Rods without a state stay as they are");
        });
    }

    @Test
    void coversControlIt(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            ReactorCoreBlockEntity small = site.core(pos, 1, URANIUM_235);
            assertFalse(Covers.canInstall(small, Direction.NORTH, cover("manual_selector")), "It has nothing to select");
            assertFalse(Covers.canInstall(small, Direction.NORTH, cover("activity_detector/success")));

            ReactorCoreBlockEntity reactor = site.core(pos, 4, URANIUM_235, URANIUM_235);
            reactor.process().setCoolant(Coolant.INDUSTRIAL_COOLANT, 64_000);
            assertTrue(Covers.install(reactor, Direction.NORTH, cover("redstone_selector")));
            site.site.level.setBlockAndUpdate(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            assertEquals(15, reactor.process().mode());
            Covers.of(reactor).remove(Direction.NORTH);
            assertEquals(0, reactor.process().mode());

            assertTrue(Covers.install(reactor, Direction.SOUTH, cover("redstone_switch")));
            assertTrue(reactor.process().isStopped(), "There is no signal");
            site.site.level.setBlockAndUpdate(pos.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            assertFalse(reactor.process().isStopped());

            assertTrue(Covers.install(reactor, Direction.WEST, cover("activity_detector/processing")));
            site.tick(20, reactor);
            CoverTicker.tickAfterBlocks(site.site.level, 1);
            assertEquals(15, site.site.level.getSignal(pos, Direction.EAST));
            // A comparator behind the cover sees the same, and nothing on the other sides.
            assertFalse(reactor.getBlockState().hasAnalogOutputSignal());
        });
    }

    private static ItemStack cover(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("cover/" + path)));
    }

    @Test
    void toolsWorkOnIt(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            ReactorCoreBlockEntity reactor = site.core(pos, 4, URANIUM_235);
            reactor.process().setCoolant(Coolant.TIN, 5_000);
            site.tick(41, reactor);
            List<String> told = site.use(new ItemStack(GTReactors.GEIGER_COUNTER.get()), pos, Direction.NORTH, 0.5, 0.5, 0);
            assertEquals(2, told.size(), told.toString());
            assertEquals(1, site.use(new ItemStack(GTTools.THERMOMETER.get()), pos, Direction.NORTH, 0.5, 0.5, 0).size());
            assertEquals(3, site.use(tool(GTTools.MAGNIFYING_GLASS.get()), pos, Direction.NORTH, 0.5, 0.5, 0).size());
            assertEquals(1, site.use(tool(GTTools.SOFT_HAMMER.get()), pos, Direction.NORTH, 0.5, 0.5, 0).size());
            assertTrue(reactor.process().isStopped());
            site.use(tool(GTTools.WRENCH.get()), pos, Direction.NORTH, 0.5, 0.95, 0);
            assertEquals(Direction.UP, reactor.getBlockState().getValue(ReactorCoreBlock.FACING));
            site.use(tool(GTTools.MONKEY_WRENCH.get()), pos, Direction.NORTH, 0.5, 0.5, 0);
            assertEquals(Direction.NORTH, reactor.getBlockState().getValue(ReactorCoreBlock.SECOND_FACING));
            assertEquals(Direction.UP, reactor.getBlockState().getValue(ReactorCoreBlock.FACING));
            assertEquals(reactor, site.site.level.getBlockEntity(pos));
        });
    }

    @Test
    void savesEverything(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            ReactorCoreBlockEntity reactor = site.core(pos, 4, URANIUM_235, 9204, 0, 9410);
            site.turn(pos, Direction.UP, Direction.UP);
            reactor.process().setCoolant(Coolant.DISTILLED_WATER, 50_000);
            reactor.process().setMode(4);
            site.tick(75, reactor);
            CompoundTag saved = reactor.saveWithoutMetadata(server.registryAccess());
            ReactorCoreBlockEntity loaded = site.core(pos.east(3), 4);
            site.turn(pos.east(3), Direction.UP, Direction.UP);
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(saved, loaded.saveWithoutMetadata(server.registryAccess()));
            assertTrue(reactor.process().hotAmount() > 0 && reactor.process().allNeutrons() > 0);
            // And it goes on in the same way.
            site.tick(75, reactor, loaded);
            assertEquals(reactor.saveWithoutMetadata(server.registryAccess()), loaded.saveWithoutMetadata(server.registryAccess()));
        });
    }

    /** Names and whatever else other mods put on items stay, until a rod becomes another one. */
    @Test
    void rodsKeepTheirName(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            ReactorCoreBlockEntity reactor = site.core(site.center(), 1);
            ItemStack named = rod(9430);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Number one"));
            named.set(GTReactors.ROD_STATE, new RodState(10, 0, 0));
            reactor.switchOn(false);
            assertTrue(site.items(site.center(), Direction.DOWN).insertItem(0, named, false).isEmpty());
            assertTrue(ItemStack.matches(named, reactor.rodIn(0)));
            reactor.switchOn(true);
            reactor.process().load(new int[] {20, 0, 0, 0}, new int[4], 0, false);
            reactor.process().setCoolant(Coolant.HELIUM, 1_000);
            site.tick(1, reactor);
            assertTrue(ItemStack.matches(rod(9431), reactor.rodIn(0)), "It was bred into tritium");
        });
    }
}
