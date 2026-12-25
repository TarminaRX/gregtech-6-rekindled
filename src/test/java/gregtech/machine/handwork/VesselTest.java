package gregtech.machine.handwork;

import gregtech.TestPlayers;
import gregtech.machine.Climate;
import gregtech.machine.crucible.MetalReceiver;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MixerRecipes;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTFluids;
import gregtech.registry.GTHandwork;
import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.IntStream;

import static gregtech.machine.handwork.HandworkSite.MIDDLE;
import static gregtech.machine.handwork.HandworkSite.RIM;
import static gregtech.machine.handwork.HandworkSite.fluid;
import static gregtech.machine.handwork.HandworkSite.stack;
import static gregtech.machine.handwork.HandworkSite.tool;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mixing bowls and bathing pots. */
@ExtendWith(EphemeralTestServerProvider.class)
class VesselTest {
    private static final String BOWL = "ceramic_bowl";
    private static final String POT = "bathing_pot";

    private static VesselBlockEntity vessel(HandworkSite site) {
        return site.entity(VesselBlockEntity.class);
    }

    private static ItemStack slot(HandworkSite site, int slot) {
        return vessel(site).slots().getStackInSlot(slot);
    }

    private static void fillWithGunpowder(HandworkSite site, int times) {
        for (ItemStack dust : List.of(stack("dust", "Carbon", 2 * times), stack("dust", "SodiumNitrate", times), stack("dust", "Sulfur", times))) {
            site.hold(dust).clickTop(MIDDLE, MIDDLE);
            assertTrue(site.held().isEmpty());
        }
    }

    @Test
    void oneClickMixesOnceAndTheNextTakesTheResult(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            fillWithGunpowder(site, 2);
            assertEquals(0, site.exhaustion());
            site.clickTop(MIDDLE, MIDDLE);
            assertEquals(4, slot(site, 6).getCount());
            assertTrue(slot(site, 6).is(Items.GUNPOWDER));
            assertEquals(2, slot(site, 0).getCount());
            float once = site.exhaustion();
            long energy = MixerRecipes.MIXER.find(site.level(), new MachineInputs(
                    List.of(stack("dust", "Carbon", 2), stack("dust", "SodiumNitrate", 1), stack("dust", "Sulfur", 1)), List.of())).orElseThrow().totalEnergy();
            assertEquals(energy / 250F, once, 1e-4);

            site.player().addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 0));
            site.clickTop(MIDDLE, MIDDLE);
            assertEquals(3 * once, site.exhaustion(), 1e-3);
            assertEquals(8, slot(site, 6).getCount());
            assertTrue(IntStream.range(0, 6).allMatch(slot -> slot(site, slot).isEmpty()));

            site.clickTop(MIDDLE, MIDDLE);
            assertTrue(slot(site, 6).isEmpty());
            assertEquals(8, site.carried(Items.GUNPOWDER));
        });
    }

    @Test
    void theSideOnlyGivesAndTakes(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            fillWithGunpowder(site, 1);
            Item carbon = stack("dust", "Carbon", 1).getItem();
            site.clickSide(Direction.NORTH);
            assertTrue(slot(site, 6).isEmpty());
            assertEquals(2, site.carried(carbon), "Without results, what was put in comes out again");
            // Machines cannot stir, but everything else.
            ServerPlayer machine = TestPlayers.holding(site.level(), stack("dust", "Carbon", 2));
            site.click(machine, Direction.UP, MIDDLE, MIDDLE);
            assertEquals(2, machine.getMainHandItem().getCount());
            site.click(machine, Direction.NORTH, MIDDLE, MIDDLE);
            assertTrue(machine.getMainHandItem().isEmpty());
        });
    }

    @Test
    void theCornerWithTheSymbolDoesNothing(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            assertTrue(site.hold(new ItemStack(Items.COAL)).clickTop(1, 1).consumesAction());
            assertEquals(1, site.held().getCount());
            site.clickTop(1, 3);
            assertTrue(site.held().isEmpty());
        });
    }

    @Test
    void containersAreEmptiedAsAWholeAndFilledAtTheRim(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            for (int bucket = 0; bucket < 8; bucket++) {
                site.hold(new ItemStack(Items.WATER_BUCKET)).clickTop(MIDDLE, MIDDLE);
                assertTrue(site.held().is(Items.BUCKET));
            }
            assertEquals(8000, vessel(site).tanks().getFluidInTank(0).getAmount());
            site.hold(new ItemStack(Items.WATER_BUCKET)).clickTop(RIM, MIDDLE);
            assertTrue(slot(site, 0).is(Items.WATER_BUCKET), "It does not fit any more, so the bucket goes in");
            site.hold(ItemStack.EMPTY).clickTop(MIDDLE, MIDDLE);
            assertTrue(site.held().is(Items.WATER_BUCKET));

            site.hold(new ItemStack(Items.BUCKET, 2)).clickTop(RIM, MIDDLE);
            assertEquals(1, site.held().getCount());
            assertEquals(7000, vessel(site).tanks().getFluidInTank(0).getAmount());
            site.clickTop(MIDDLE, MIDDLE);
            assertTrue(slot(site, 0).is(Items.BUCKET), "In the middle, things go in first");
        });
    }

    @Test
    void fluidsMixAndRunOut(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            assertEquals(1000, site.fluids(Direction.NORTH).fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE));
            site.hold(new ItemStack(Items.INK_SAC, 3)).clickTop(MIDDLE, MIDDLE);
            if (slot(site, 0).isEmpty()) throw new AssertionError("Nothing went in");
            for (int i = 0; i < 3; i++) site.clickTop(MIDDLE, MIDDLE);
            FluidStack dye = site.fluids(Direction.DOWN).drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
            assertTrue(FluidStack.matches(fluid("dye.watermixed.black", 3 * 216), dye));
            assertEquals(1000 - 3 * 144, vessel(site).tanks().getFluidInTank(0).getAmount());
            // Pipes only get results.
            assertTrue(site.fluids(Direction.DOWN).drain(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE).isEmpty());
            assertEquals(3 * 216, site.fluids(Direction.DOWN).drain(dye, FluidAction.EXECUTE).getAmount());
            assertTrue(site.fluids(Direction.DOWN).drain(1, FluidAction.EXECUTE).isEmpty());
        });
    }

    @Test
    void itWaitsWhenThereIsABucketOfTheResult(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            vessel(site).tanks().add(List.of(fluid("dye.watermixed.black", 1000)));
            site.fluids(null).fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
            site.hold(new ItemStack(Items.INK_SAC)).clickTop(MIDDLE, MIDDLE);
            site.clickTop(MIDDLE, MIDDLE);
            assertEquals(1000, vessel(site).tanks().outputs().getFirst().getAmount());
            assertEquals(1, site.carried(Items.INK_SAC), "The click took it back instead");
        });
    }

    @Test
    void everyVesselOnlyHoldsWhatItCanStand(MinecraftServer server) {
        check(server, BOWL, List.of("water", "lava", "milk"), List.of("steam", "sulfuricacid", "molten.iron"));
        check(server, POT, List.of("water", "lava", "sulfuricacid", "molten.iron"), List.of("steam", "molten.tungsten"));
        check(server, "wooden_bathing_pot_table", List.of("water", "milk"), List.of("lava", "steam", "sulfuricacid", "molten.iron"));
    }

    private static void check(MinecraftServer server, String block, List<String> good, List<String> bad) {
        for (List<String> fluids : List.of(good, bad)) {
            for (String name : fluids) {
                HandworkSite.with(server, block, site -> assertEquals(fluids == good ? 100 : 0,
                        site.fluids(Direction.UP).fill(fluid(name, 100), FluidAction.EXECUTE), block + " with " + name));
            }
        }
        HandworkSite.with(server, block, site -> assertEquals(block.startsWith("wooden") ? 4000 : 8000,
                site.fluids(Direction.UP).fill(new FluidStack(Fluids.WATER, 100_000), FluidAction.EXECUTE)));
    }

    @Test
    void anElectricMixerStirsWithoutMakingTired(MinecraftServer server) {
        HandworkSite.with(server, "ceramic_bowl_table", site -> {
            fillWithGunpowder(site, 1);
            ItemStack mixer = tool(GTElectricTools.get("mixer_lv"));
            site.hold(mixer).clickTop(MIDDLE, MIDDLE);
            assertEquals(4, slot(site, 6).getCount());
            assertEquals(0, site.exhaustion());
            assertTrue(ToolWear.current(site.held()) > 0);
            long wear = ToolWear.current(site.held());
            site.clickTop(MIDDLE, MIDDLE);
            assertEquals(4, slot(site, 6).getCount(), "It only stirs");
            assertEquals(wear, ToolWear.current(site.held()));
        });
        HandworkSite.with(server, POT, site -> {
            site.hold(tool(GTElectricTools.get("mixer_lv"))).clickTop(MIDDLE, MIDDLE);
            assertFalse(slot(site, 0).isEmpty(), "A pot is no bowl, so it goes for a swim");
        });
    }

    @Test
    void dyeingWoolInAPot(MinecraftServer server) {
        HandworkSite.with(server, POT, site -> {
            vessel(site).tanks().fill(fluid("dye.watermixed.black", 1000), FluidAction.EXECUTE);
            site.hold(new ItemStack(Items.WHITE_WOOL, 2)).clickTop(MIDDLE, MIDDLE);
            site.clickTop(MIDDLE, MIDDLE);
            assertTrue(slot(site, 6).is(Items.BLACK_WOOL));
            assertEquals(1, slot(site, 0).getCount());
            assertEquals(1 / 1000F, site.exhaustion(), 1e-6);
        });
    }

    @Test
    void hoppersFeedAndEmptyIt(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            var items = site.items(Direction.UP);
            assertTrue(items.insertItem(0, stack("dust", "Carbon", 2), false).isEmpty());
            assertEquals(1, items.insertItem(1, stack("dust", "Carbon", 1), false).getCount(), "There is some in another slot");
            assertEquals(1, items.insertItem(6, stack("dust", "Sulfur", 1), false).getCount());
            assertEquals(1, items.insertItem(1, new ItemStack(Items.SADDLE), false).getCount(), "Good for nothing");
            assertTrue(items.extractItem(0, 64, false).isEmpty());
            items.insertItem(1, stack("dust", "SodiumNitrate", 1), false);
            items.insertItem(2, stack("dust", "Sulfur", 1), false);
            site.clickTop(MIDDLE, MIDDLE);
            site.level().setBlockAndUpdate(site.pos().below(), Blocks.HOPPER.defaultBlockState());
            HopperBlockEntity hopper = (HopperBlockEntity) site.level().getBlockEntity(site.pos().below());
            for (int i = 0; i < 4; i++) HopperBlockEntity.suckInItems(site.level(), hopper);
            assertEquals(4, hopper.getItem(0).getCount());
            assertTrue(slot(site, 6).isEmpty());
        });
    }

    @Test
    void faucetsAndTapsAboveFillIt(MinecraftServer server) {
        HandworkSite.with(server, POT, site -> {
            var tin = MaterialCatalog.get().material("Tin");
            MetalReceiver receiver = (MetalReceiver) site.level().getBlockState(site.pos()).getBlock();
            assertEquals(MaterialUnits.UNIT, receiver.catchMetal(site.level(), site.pos(), tin, 3 * MaterialUnits.UNIT, 1000));
            assertEquals(144, vessel(site).tanks().getFluidInTank(0).getAmount());
            assertEquals(0, receiver.catchMetal(site.level(), site.pos(), MaterialCatalog.get().material("Copper"), MaterialUnits.UNIT, 2000), "Only one tank");
            assertEquals(MaterialUnits.UNIT / 2, receiver.catchMetal(site.level(), site.pos(), tin, MaterialUnits.UNIT / 2, 1000));
            assertEquals(144 + 72, vessel(site).tanks().getFluidInTank(0).getAmount());
            assertEquals(100, vessel(site).pourIn(fluid("molten.tin", 100)));
        });
    }

    @Test
    void rainCollects(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            site.level().setRainLevel(1);
            try {
                HandworkSite.setTime(site.level(), 600_009);
                int perShower = 2 * Climate.rainOnto(site.level(), site.pos());
                site.pass(1);
                assertEquals(perShower, vessel(site).tanks().getFluidInTank(0).getAmount());
                site.pass(599);
                assertEquals(perShower, vessel(site).tanks().getFluidInTank(0).getAmount());
            } finally {
                site.level().setRainLevel(0);
            }
        });
    }

    @Test
    void instrumentsAndPlungersKnowIt(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            site.hold(GTTools.MAGNIFYING_GLASS.toStack()).clickSide(Direction.NORTH);
            assertEquals(List.of("handwork.no_fluids"), site.messages());
            site.messages().clear();
            site.fluids(null).fill(new FluidStack(Fluids.WATER, 1500), FluidAction.EXECUTE);
            vessel(site).tanks().add(List.of(fluid("milk", 500)));
            site.hold(GTTools.MAGNIFYING_GLASS.toStack()).clickSide(Direction.NORTH);
            assertEquals(2, site.messages().size());
            assertTrue(site.messages().getFirst().startsWith("handwork.input 1,500"), site.messages().getFirst());
            assertTrue(site.messages().getLast().startsWith("handwork.output 500"));

            site.hold(tool(GTTools.PLUNGER.get())).clickSide(Direction.NORTH);
            assertTrue(vessel(site).tanks().outputs().getFirst().isEmpty(), "Results go first");
            assertEquals(1500, vessel(site).tanks().getFluidInTank(0).getAmount());
            site.clickSide(Direction.NORTH);
            assertEquals(500, vessel(site).tanks().getFluidInTank(0).getAmount());
        });
    }

    @Test
    void everythingIsSavedAndOnlyItemsDrop(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            fillWithGunpowder(site, 2);
            site.fluids(null).fill(new FluidStack(Fluids.WATER, 700), FluidAction.EXECUTE);
            site.clickTop(MIDDLE, MIDDLE);
            VesselBlockEntity loaded = site.saveAndLoad(VesselBlockEntity.class);
            for (int slot = 0; slot < 7; slot++) assertTrue(ItemStack.matches(slot(site, slot), loaded.slots().getStackInSlot(slot)));
            assertEquals(700, loaded.tanks().getFluidInTank(0).getAmount());

            var dropped = site.site().itemsDroppedBy(() -> site.level().destroyBlock(site.pos(), true));
            assertEquals(2 + 1 + 1 + 4, dropped.stream().map(item -> item.getItem()).filter(stack -> !stack.is(GTHandwork.byId().get(32706).asItem())).mapToInt(ItemStack::getCount).sum());
            assertEquals(1, dropped.stream().filter(item -> item.getItem().is(GTHandwork.byId().get(32706).asItem())).count());
        });
    }

    /** The clients draw fluids first, then the last thing that is in there. */
    @Test
    void clientsHearWhatItLooksLike(MinecraftServer server) {
        HandworkSite.with(server, BOWL, site -> {
            assertFalse(seen(site).surface().isThere());
            site.hold(new ItemStack(Items.SADDLE)).clickTop(MIDDLE, MIDDLE);
            assertTrue(seen(site).surface().isThere());
            site.hold(stack("dust", "Copper", 1)).clickTop(MIDDLE, MIDDLE);
            assertEquals("Copper", seen(site).surface().material().name());
            site.fluids(null).fill(new FluidStack(GTFluids.get("milk"), 1), FluidAction.EXECUTE);
            assertTrue(seen(site).surface().fluid().is(GTFluids.get("milk")));
        });
    }

    private static VesselBlockEntity seen(HandworkSite site) {
        VesselBlockEntity client = new VesselBlockEntity(site.pos(), site.level().getBlockState(site.pos()));
        client.handleUpdateTag(vessel(site).getUpdateTag(site.level().registryAccess()), site.level().registryAccess());
        return client;
    }

    @Test
    void aTableHasClosedSidesAndABowlDoesNot(MinecraftServer server) {
        HandworkSite.with(server, "ceramic_bowl_table", site -> {
            var state = site.level().getBlockState(site.pos());
            assertTrue(state.isFaceSturdy(site.level(), site.pos(), Direction.NORTH));
            assertFalse(state.isFaceSturdy(site.level(), site.pos(), Direction.UP));
            assertEquals(Block.box(0, 0, 0, 16, 16, 16).bounds(), state.getShape(site.level(), site.pos()).bounds());
        });
        HandworkSite.with(server, BOWL, site -> {
            var state = site.level().getBlockState(site.pos());
            assertFalse(state.isFaceSturdy(site.level(), site.pos(), Direction.NORTH));
            assertTrue(state.isFaceSturdy(site.level(), site.pos(), Direction.DOWN));
        });
    }
}
