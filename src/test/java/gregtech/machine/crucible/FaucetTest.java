package gregtech.machine.crucible;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Metal on its way: faucets, crossings, basins, buckets and pipes, and what instruments say about it. */
@ExtendWith(EphemeralTestServerProvider.class)
class FaucetTest {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final int INGOT = 0b01110_01110_01110_01110_01110;

    /** The crucible stands in the north and the faucet hangs on its south side. */
    @Test
    void aClickLetsMetalFallIntoABasin(MinecraftServer server) {
        TestSite.on(server, site -> {
            CrucibleBlockEntity crucible = crucible(site, site.center(), "Tin", 12, 1100);
            hang(site, "faucet/ceramic", false);
            BasinBlockEntity basin = site.place(faucet(site).below(3), "basin/ceramic", BasinBlockEntity.class);
            // Other faucets and everything without a collision box let it through.
            site.level.setBlockAndUpdate(faucet(site).below(), site.level.getBlockState(faucet(site)));
            click(site, faucet(site), ItemStack.EMPTY);
            assertEquals("Tin", basin.displayedMaterial().name());
            assertEquals(3 * UNIT, crucible.process().contents().total());

            site.tick(120, basin);
            ItemStack block = MaterialItemLookup.stack("blockSolid", MaterialCatalog.get().material("Tin"), 1);
            assertFalse(block.isEmpty());
            assertTrue(ItemStack.matches(block, basin.casting()));
            click(site, faucet(site), ItemStack.EMPTY);
            assertEquals(3 * UNIT, crucible.process().contents().total(), "It is still full");
            assertTrue(ItemStack.matches(block, click(site, basin.getBlockPos(), ItemStack.EMPTY).getMainHandItem()));
        });
    }

    @Test
    void metalAlsoFallsIntoMoldsAndCrucibles(MinecraftServer server) {
        TestSite.on(server, site -> {
            CrucibleBlockEntity crucible = crucible(site, site.center(), "Tin", 4, 1100);
            hang(site, "faucet/ceramic", false);
            MoldBlockEntity mold = site.place(faucet(site).below(), "mold/ceramic", MoldBlockEntity.class);
            mold.setShape(INGOT);
            click(site, faucet(site), ItemStack.EMPTY);
            assertEquals("Tin", mold.displayedMaterial().name());
            assertEquals(3 * UNIT, crucible.process().contents().total());

            CrucibleBlockEntity lower = site.place(faucet(site).below(), "crucible/ceramic", CrucibleBlockEntity.class);
            lower.process().add(List.of(new MaterialAmount("Lead", 14 * UNIT)), 1100);
            click(site, faucet(site), ItemStack.EMPTY);
            assertEquals(15 * UNIT, lower.process().contents().total(), "Three units do not fit in, but one does");
            assertEquals(2 * UNIT, crucible.process().contents().total());

            site.level.setBlockAndUpdate(faucet(site).below(), Blocks.STONE.defaultBlockState());
            click(site, faucet(site), ItemStack.EMPTY);
            assertEquals(2 * UNIT, crucible.process().contents().total(), "Nothing is spilled");
        });
    }

    @Test
    void aFaucetMeltsUnderMetalThatIsTooHot(MinecraftServer server) {
        TestSite.on(server, site -> {
            crucible(site, site.center(), "Steel", 2, 2100);
            hang(site, "faucet/stone", false);
            MoldBlockEntity mold = site.place(faucet(site).below(), "mold/ceramic", MoldBlockEntity.class);
            mold.setShape(INGOT);
            click(site, faucet(site), ItemStack.EMPTY);
            assertTrue(site.level.getBlockState(faucet(site)).is(Blocks.LAVA), "Stone stands 1375 K");
            assertEquals("Steel", mold.displayedMaterial().name(), "The metal still got through");
        });
    }

    @Test
    void redstoneAndMonkeyWrenchesOpenFaucets(MinecraftServer server) {
        TestSite.on(server, site -> {
            CrucibleBlockEntity crucible = crucible(site, site.center(), "Tin", 9, 1100);
            hang(site, "faucet/ceramic", false);
            CrucibleBlockEntity lower = site.place(faucet(site).below(), "crucible/ceramic", CrucibleBlockEntity.class);
            pass(site, 1);
            assertEquals(9 * UNIT, crucible.process().contents().total());
            site.level.setBlockAndUpdate(faucet(site).east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            pass(site, 1);
            assertEquals(0, crucible.process().contents().total());
            assertEquals(9 * UNIT, lower.process().contents().total());

            site.level.setBlockAndUpdate(faucet(site).east(), Blocks.AIR.defaultBlockState());
            crucible.process().add(List.of(new MaterialAmount("Tin", UNIT)), 1100);
            crucible.process().setTemperature(1100);
            List<String> messages = new ArrayList<>();
            click(site, faucet(site), tool(GTTools.MONKEY_WRENCH), messages);
            assertTrue(site.level.getBlockState(faucet(site)).getValue(FaucetBlock.AUTOMATIC));
            pass(site, 19);
            assertEquals(UNIT, crucible.process().contents().total());
            pass(site, 20);
            assertEquals(0, crucible.process().contents().total());
            crucible.process().add(List.of(new MaterialAmount("Tin", UNIT)), 1100);
            crucible.process().setTemperature(1100);
            pass(site, 20);
            assertEquals(0, crucible.process().contents().total(), "Again and again");
            click(site, faucet(site), tool(GTTools.SOFT_HAMMER), messages);
            assertFalse(site.level.getBlockState(faucet(site)).getValue(FaucetBlock.AUTOMATIC));
            assertEquals(List.of("Crucible Auto-Input: AUTOMATIC", "Crucible Auto-Input: REDSTONE"), messages);
        });
    }

    /** The game keeps what is planned for a block even when the block is gone. */
    @Test
    void anEarlierFaucetDoesNotDisturbTheNext(MinecraftServer server) {
        TestSite.on(server, site -> {
            hang(site, "faucet/ceramic", false);
            click(site, faucet(site), tool(GTTools.MONKEY_WRENCH), new ArrayList<>());
        });
        redstoneAndMonkeyWrenchesOpenFaucets(server);
    }

    @Test
    void wrenchesTurnFaucets(MinecraftServer server) {
        TestSite.on(server, site -> {
            hang(site, "faucet/ceramic", false);
            click(site, faucet(site), tool(GTTools.WRENCH), new ArrayList<>(), 0.9, 0.5);
            assertEquals(Direction.EAST, site.level.getBlockState(faucet(site)).getValue(FaucetBlock.FACING));
        });
    }

    /** Four crossings in a square, with the crucible at one corner and the mold at the opposite one. */
    @Test
    void crossingsFindTheCrucibleEvenInACircle(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos corner = site.center();
            for (BlockPos pos : List.of(corner, corner.east(), corner.south(), corner.south().east())) {
                site.level.setBlockAndUpdate(pos, block("crossing/ceramic").defaultBlockState());
            }
            MoldBlockEntity mold = site.place(corner.south().east().south(), "mold/ceramic", MoldBlockEntity.class);
            mold.setShape(INGOT);
            click(site, mold.getBlockPos(), ItemStack.EMPTY);
            assertNull(mold.displayedMaterial(), "There is nothing at the other end");
            crucible(site, corner.north(), "Tin", 4, 1100);
            click(site, mold.getBlockPos(), ItemStack.EMPTY);
            assertEquals("Tin", mold.displayedMaterial().name());
        });
    }

    @Test
    void crossingsPassRedstoneOnToTheirSides(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, block("crossing/ceramic").defaultBlockState());
            site.level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            assertFalse(site.level.getBlockState(pos).getValue(CrossingBlock.POWERED), "Not from the side");
            site.level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            assertTrue(site.level.getBlockState(pos).getValue(CrossingBlock.POWERED));
            assertEquals(1, site.level.getSignal(pos, Direction.NORTH));
            assertEquals(0, site.level.getSignal(pos, Direction.DOWN));
        });
    }

    @Test
    void aMoldFillsItselfFromTheChosenSide(MinecraftServer server) {
        TestSite.on(server, site -> {
            MoldBlockEntity mold = site.place(site.center(), "mold/ceramic", MoldBlockEntity.class);
            mold.setShape(INGOT);
            CrucibleBlockEntity crucible = crucible(site, site.center().east(), "Tin", 4, 1100);
            List<String> messages = new ArrayList<>();
            click(site, site.center(), tool(GTTools.MONKEY_WRENCH), messages, 0.1, 0.5);
            click(site, site.center(), tool(GTTools.MONKEY_WRENCH), messages, 0.9, 0.5);
            click(site, site.center(), tool(GTTools.MONKEY_WRENCH), messages, 0.5, 0.5);
            assertEquals(List.of("Crucible Auto-Input: ON", "Crucible Auto-Input: ON", "Crucible Auto-Input: REDSTONE"), messages);
            mold.refill(site.level, site.center(), true);
            assertNull(mold.displayedMaterial(), "It waits for a signal");
            click(site, site.center(), tool(GTTools.MONKEY_WRENCH), messages, 0.5, 0.5);
            mold.refill(site.level, site.center(), true);
            assertEquals("Tin", mold.displayedMaterial().name());
            assertEquals(3 * UNIT, crucible.process().contents().total());

            messages.clear();
            click(site, site.center(), tool(GTTools.MAGNIFYING_GLASS), messages, 0.9, 0.5);
            assertEquals(List.of("This Mold produces Ingots", "Crucible Auto-Input: ON", "Crucible Auto-Input: NO REDSTONE"), messages);
            MoldBlockEntity loaded = new MoldBlockEntity(mold.getBlockPos(), mold.getBlockState());
            var saved = mold.saveWithoutMetadata(site.level.registryAccess());
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(saved, loaded.saveWithoutMetadata(site.level.registryAccess()));
            click(site, site.center(), tool(GTTools.SOFT_HAMMER), messages);
            assertEquals("Crucible Auto-Input: OFF & NO REDSTONE", messages.getLast());
        });
    }

    @Test
    void theThermometerWarnsBeforeAMeltdown(MinecraftServer server) {
        TestSite.on(server, site -> {
            crucible(site, site.center(), "Tin", 1, 1100);
            assertEquals(List.of("Temperature: 1100K"), measure(site, site.center()));
            crucible(site, site.center(), "Tin", 1, 1400);
            assertEquals(List.of("Temperature: 1400K (too hot to pick it up right now!)"), measure(site, site.center()));
            MoldBlockEntity mold = site.place(site.center(), "mold/ceramic", MoldBlockEntity.class);
            assertEquals(List.of("Temperature: " + mold.temperature() + "K"), measure(site, site.center()));
            BasinBlockEntity basin = site.place(site.center(), "basin/ceramic", BasinBlockEntity.class);
            assertEquals(List.of("Temperature: " + basin.temperature() + "K"), measure(site, site.center()));
        });
    }

    @Test
    void theMagnifyingGlassReadsAnvilsAndOvens(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<String> messages = new ArrayList<>();
            site.level.setBlockAndUpdate(site.center(), block("anvil/steel").defaultBlockState());
            click(site, site.center(), tool(GTTools.MAGNIFYING_GLASS), messages);
            assertEquals(1, messages.size());
            assertTrue(messages.getFirst().matches("Remaining Durability: [\\d,]+"), messages.toString());
            messages.clear();
            site.level.setBlockAndUpdate(site.center(), block("oven/steel").defaultBlockState());
            click(site, site.center(), tool(GTTools.MAGNIFYING_GLASS), messages);
            assertEquals(List.of("Produce whenever there is space", "Accept Input on all Input Slots",
                    "Auto Item Input Enabled", "Auto Item Output Enabled"), messages);
        });
    }

    @Test
    void bucketsAndBottlesWorkOnCrucibles(MinecraftServer server) {
        TestSite.on(server, site -> {
            CrucibleBlockEntity crucible = site.place(site.center(), "crucible/ceramic", CrucibleBlockEntity.class);
            ServerPlayer player = click(site, site.center(), new ItemStack(Items.WATER_BUCKET));
            assertTrue(player.getMainHandItem().is(Items.BUCKET));
            assertEquals(List.of(new MaterialAmount("Water", UNIT)), crucible.process().contents().amounts());
            player = click(site, site.center(), new ItemStack(Items.GLASS_BOTTLE));
            assertTrue(player.getMainHandItem().is(Items.POTION));
            assertEquals(UNIT - UNIT / 4, crucible.process().contents().total());

            // Nine units fit in. They heat the crucible up, but not enough to stay liquid.
            crucible.process().contents().clear();
            player = click(site, site.center(), new ItemStack(Items.LAVA_BUCKET));
            assertTrue(player.getMainHandItem().is(Items.BUCKET));
            assertEquals(List.of(new MaterialAmount("Obsidian", 9 * UNIT)), crucible.process().contents().amounts());
            assertTrue(crucible.process().temperature() > 500);
            player = click(site, site.center(), new ItemStack(Items.LAVA_BUCKET));
            assertTrue(player.getMainHandItem().is(Items.LAVA_BUCKET), "A second one does not");
        });
    }

    /** Three units of cinnabar give one of mercury, which is what a thermometer needs. */
    @Test
    void mercuryGoesIntoABottle(MinecraftServer server) {
        TestSite.on(server, site -> {
            CrucibleBlockEntity crucible = crucible(site, site.center(), "Mercury", 1, 400);
            ServerPlayer player = click(site, site.center(), new ItemStack(Items.GLASS_BOTTLE));
            assertTrue(player.getMainHandItem().is(GTTanks.MERCURY_BOTTLE));
            assertEquals(0, crucible.process().contents().total());
        });
    }

    @Test
    void pipesFillMoldsWithFluid(MinecraftServer server) {
        TestSite.on(server, site -> {
            MoldBlockEntity mold = site.place(site.center(), "mold/ceramic", MoldBlockEntity.class);
            mold.setShape(INGOT);
            IFluidHandler input = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.NORTH);
            assertEquals(0, input.fill(new FluidStack(GTFluids.get("molten.tin"), 143), FluidAction.EXECUTE));
            assertEquals(144, input.fill(new FluidStack(GTFluids.get("molten.tin"), 1000), FluidAction.SIMULATE));
            assertNull(mold.displayedMaterial());
            assertEquals(144, input.fill(new FluidStack(GTFluids.get("molten.tin"), 1000), FluidAction.EXECUTE));
            assertEquals("Tin", mold.displayedMaterial().name());
            assertEquals(0, input.fill(new FluidStack(GTFluids.get("molten.tin"), 1000), FluidAction.EXECUTE));

            BasinBlockEntity basin = site.place(site.center(), "basin/ceramic", BasinBlockEntity.class);
            input = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.NORTH);
            assertEquals(1000, input.fill(new FluidStack(GTFluids.get("lava"), 5000), FluidAction.EXECUTE));
            site.tick(200, basin);
            assertTrue(basin.casting().is(Items.OBSIDIAN), basin.casting().toString());
        });
    }

    private static CrucibleBlockEntity crucible(TestSite site, BlockPos pos, String metal, int units, long temperature) {
        CrucibleBlockEntity crucible = site.place(pos, "crucible/ceramic", CrucibleBlockEntity.class);
        crucible.process().contents().clear();
        crucible.process().setTemperature(temperature);
        crucible.process().add(List.of(new MaterialAmount(metal, units * UNIT)), temperature);
        return crucible;
    }

    private static BlockPos faucet(TestSite site) {
        return site.center().south();
    }

    private static void hang(TestSite site, String faucet, boolean automatic) {
        site.level.setBlockAndUpdate(faucet(site), block(faucet).defaultBlockState().setValue(FaucetBlock.AUTOMATIC, automatic));
    }

    /**
     * The clock of the test world stands still, so this looks at the scheduled ticks from a point in the future. The next
     * ones count from the present again.
     */
    private static void pass(TestSite site, int ticks) {
        site.level.getBlockTicks().tick(site.level.getGameTime() + ticks, Integer.MAX_VALUE, // Other tests leave some behind.
                (pos, block) -> site.level.getBlockState(pos).tick(site.level, pos, site.level.random));
    }

    private static List<String> measure(TestSite site, BlockPos pos) {
        List<String> messages = new ArrayList<>();
        click(site, pos, GTTools.THERMOMETER.toStack(), messages);
        return messages;
    }

    private static ItemStack tool(DeferredItem<? extends MaterialToolItem> tool) {
        return tool.get().create(ToolMaterials.of("Steel", "Wood"));
    }

    private static ServerPlayer click(TestSite site, BlockPos pos, ItemStack held) {
        return click(site, pos, held, new ArrayList<>());
    }

    private static ServerPlayer click(TestSite site, BlockPos pos, ItemStack held, List<String> messages) {
        return click(site, pos, held, messages, 0.5, 0.5);
    }

    private static ServerPlayer click(TestSite site, BlockPos pos, ItemStack held, List<String> messages, double x, double z) {
        ServerPlayer player = TestPlayers.holding(site.level, held, messages::add);
        BlockHitResult top = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x, 0.2, z), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, site.level, held, InteractionHand.MAIN_HAND, top);
        return player;
    }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(path));
    }
}
