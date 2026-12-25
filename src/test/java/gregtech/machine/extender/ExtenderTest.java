package gregtech.machine.extender;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.fluid.FluidContainers;
import gregtech.item.FluidDisplayItem;
import gregtech.machine.TestSite;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ExtenderTest {
    /** An extender in the middle, with its front to the east and its second side to the west. */
    private static ExtenderBlockEntity extender(TestSite site, int number) {
        BlockState state = GTExtenders.all().get(number).get().defaultBlockState()
                .trySetValue(ExtenderBlock.FACING, Direction.EAST).trySetValue(ExtenderBlock.SECOND_FACING, Direction.WEST);
        site.level.setBlockAndUpdate(site.center(), state);
        return (ExtenderBlockEntity) site.level.getBlockEntity(site.center());
    }

    private static Container chest(TestSite site, BlockPos pos, ItemStack... contents) {
        site.level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        Container chest = (Container) site.level.getBlockEntity(pos);
        for (int slot = 0; slot < contents.length; slot++) chest.setItem(slot, contents[slot]);
        return chest;
    }

    private static IItemHandler items(TestSite site, Direction side) {
        return site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), side);
    }

    private static IFluidHandler fluids(TestSite site, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), side);
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static void click(TestSite site, ServerPlayer player, Direction face) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()).relative(face, 0.5), face, site.center(), false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel"));
    }

    @Test
    void anExtenderStandsForWhatIsAtItsFront(MinecraftServer server) {
        TestSite.on(server, site -> {
            extender(site, 30000);
            IItemHandler above = items(site, Direction.UP);
            assertEquals(0, above.getSlots(), "Nothing is there");
            assertEquals(5, above.insertItem(0, new ItemStack(Items.DIRT, 5), false).getCount());
            Container front = chest(site, site.center().east(), new ItemStack(Items.DIRT, 60));
            Container second = chest(site, site.center().west());
            assertEquals(27, above.getSlots(), "It notices by itself");
            assertEquals(1, above.insertItem(0, new ItemStack(Items.DIRT, 5), false).getCount());
            assertEquals(64, front.getItem(0).getCount());
            assertTrue(items(site, Direction.EAST).insertItem(3, new ItemStack(Items.STICK), false).isEmpty());
            assertEquals(1, second.getItem(3).getCount(), "The front leads to the second side");
            assertEquals(64, items(site, null).extractItem(0, 64, false).getCount());
            assertNull(fluids(site, Direction.UP), "Only items");
            site.level.removeBlock(site.center().east(), false);
            assertEquals(0, above.getSlots());
            site.level.setBlockAndUpdate(site.center().east(), GTExtenders.all().get(30000).get().defaultBlockState());
            assertEquals(0, above.getSlots());
            chest(site, site.center().east().above());
            assertEquals(0, above.getSlots(), "Never through two of them");
        });
    }

    @Test
    void aBridgeLeadsToTheOtherSide(MinecraftServer server) {
        TestSite.on(server, site -> {
            extender(site, 30502);
            for (Direction side : Direction.values()) {
                Container chest = chest(site, site.center().relative(side));
                assertTrue(items(site, side.getOpposite()).insertItem(0, new ItemStack(Items.DIRT), false).isEmpty());
                assertEquals(1, chest.getItem(0).getCount(), side.toString());
            }
            assertNull(items(site, null));
            site.place(site.center().above(), "drum/bronze", BlockEntity.class);
            assertEquals(100, fluids(site, Direction.DOWN).fill(fluid("water", 100), FluidAction.EXECUTE));
            assertEquals(100, fluids(site, Direction.DOWN).drain(1_000, FluidAction.EXECUTE).getAmount());
            assertEquals(1, fluids(site, Direction.NORTH).getTanks(), "So that pipes connect");
        });
    }

    @Test
    void universalOnesRelayEnergyRedstoneAndControl(MinecraftServer server) {
        TestSite.on(server, site -> {
            ExtenderBlockEntity extender = extender(site, 30255);
            site.place(site.center().east(), "battery_box/lv", BlockEntity.class);
            EnergyReceiver energy = site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.UP);
            assertTrue(energy.takes(EnergyType.ELECTRICITY), "Also if it only gives some");
            assertFalse(energy.takes(EnergyType.HEAT));
            site.place(site.center().east(), "oven/steel", BlockEntity.class);
            Switchable direct = (Switchable) site.level.getBlockEntity(site.center().east());
            ((Switchable) extender).switchOn(false);
            assertFalse(direct.isSwitchedOn());
            ((Switchable) extender).switchOn(true);
            assertTrue(((Switchable) extender).isSwitchedOn());

            site.level.setBlockAndUpdate(site.center().east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            site.tick(1, extender);
            assertEquals(15, site.level.getSignal(site.center(), Direction.DOWN), "Seen from above");
            assertEquals(0, site.level.getSignal(site.center(), Direction.WEST), "Seen from the front");
            assertEquals(15, site.level.getBlockState(site.center()).getAnalogOutputSignal(site.level, site.center()));
            site.level.removeBlock(site.center().east(), false);
            site.level.setBlockAndUpdate(site.center().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            site.tick(1, extender);
            assertEquals(15, site.level.getSignal(site.center(), Direction.WEST));
            assertEquals(0, site.level.getSignal(site.center(), Direction.UP));
        });
        TestSite.on(server, site -> {
            ExtenderBlockEntity bridge = extender(site, 30755);
            site.level.setBlockAndUpdate(site.center().east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            site.tick(1, bridge);
            assertEquals(15, site.level.getSignal(site.center(), Direction.EAST), "Seen from the west");
            assertEquals(0, site.level.getSignal(site.center(), Direction.UP));
            assertFalse(((Switchable) bridge).isSwitchedOn(), "It has no front");
        });
    }

    @Test
    void toolsTurnBothSides(MinecraftServer server) {
        TestSite.on(server, site -> {
            extender(site, 30000);
            click(site, TestPlayers.holding(site.level, tool(GTTools.WRENCH.get())), Direction.UP);
            click(site, TestPlayers.holding(site.level, tool(GTTools.MONKEY_WRENCH.get())), Direction.NORTH);
            BlockState state = site.level.getBlockState(site.center());
            assertEquals(Direction.UP, state.getValue(ExtenderBlock.FACING));
            assertEquals(Direction.NORTH, state.getValue(ExtenderBlock.SECOND_FACING));
        });
    }

    @Test
    void aFilterOnlyLetsItsSamplesThrough(MinecraftServer server) {
        TestSite.on(server, site -> {
            var filter = (ItemFilterBlockEntity) extender(site, 30258);
            Container front = chest(site, site.center().east(), new ItemStack(Items.STICK, 3), new ItemStack(Items.DIRT, 3));
            IItemHandler above = items(site, Direction.UP);
            assertTrue(above.extractItem(0, 1, true).isEmpty());
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            ItemFilterMenu menu = new ItemFilterMenu(1, player.getInventory(), filter);
            menu.setCarried(new ItemStack(Items.STICK, 7));
            menu.clicked(4, 0, ClickType.PICKUP, player);
            assertEquals(7, menu.getCarried().getCount(), "It is only a picture");
            assertEquals(1, above.extractItem(0, 1, true).getCount());
            assertTrue(above.extractItem(1, 1, true).isEmpty());
            assertEquals(1, above.insertItem(2, new ItemStack(Items.DIRT), true).getCount());
            chest(site, site.center().west());
            assertTrue(items(site, Direction.EAST).insertItem(2, new ItemStack(Items.DIRT), true).isEmpty(), "The front lets everything pass");
            assertTrue(filter.logisticsFilter(null).test(new ItemStack(Items.STICK)));

            List<String> messages = new ArrayList<>();
            click(site, TestPlayers.holding(site.level, tool(GTTools.SCREWDRIVER.get()), messages::add), Direction.UP);
            assertEquals(List.of("Blacklist Filter"), messages);
            assertTrue(above.extractItem(0, 1, true).isEmpty());
            assertEquals(1, above.extractItem(1, 1, true).getCount());
            assertNull(filter.logisticsFilter(null));

            ItemStack drop = Block.getDrops(filter.getBlockState(), site.level, site.center(), filter).getFirst();
            assertEquals(filter.settings(), drop.get(GTExtenders.ITEM_FILTER_SETTINGS));
            var tag = filter.saveWithFullMetadata(server.registryAccess());
            var loaded = (ItemFilterBlockEntity) BlockEntity.loadStatic(site.center(), filter.getBlockState(), tag, server.registryAccess());
            assertEquals(filter.settings(), loaded.settings());
            click(site, TestPlayers.holding(site.level, tool(GTTools.SOFT_HAMMER.get())), Direction.UP);
            assertEquals(ItemFilterSettings.EMPTY, filter.settings());
            assertEquals(3, front.getItem(0).getCount());
        });
    }

    @Test
    void samplesCanBeFluidsAndLessStrict(MinecraftServer server) {
        TestSite.on(server, site -> {
            var filter = (ItemFilterBlockEntity) extender(site, 30258);
            site.place(site.center().east(), "drum/bronze", BlockEntity.class);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            ItemFilterMenu menu = new ItemFilterMenu(1, player.getInventory(), filter);
            assertEquals(0, fluids(site, Direction.UP).fill(fluid("water", 50), FluidAction.EXECUTE));
            menu.setCarried(new ItemStack(Items.WATER_BUCKET));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            assertFalse(FluidContainers.contentsOf(filter.settings().slots().getFirst()).isEmpty());
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(0, 1, ClickType.PICKUP, player);
            assertEquals("water", FluidDisplayItem.fluidIn(filter.settings().slots().getFirst()).getFluid().builtInRegistryHolder().key().location().getPath());
            assertEquals(50, fluids(site, Direction.UP).fill(fluid("water", 50), FluidAction.EXECUTE));
            assertEquals(50, fluids(site, Direction.UP).drain(100, FluidAction.SIMULATE).getAmount());
            assertEquals(0, fluids(site, Direction.UP).fill(fluid("lava", 50), FluidAction.EXECUTE));

            ItemStack worn = new ItemStack(Items.IRON_SWORD);
            worn.setDamageValue(5);
            menu.setCarried(worn);
            menu.clicked(1, 0, ClickType.PICKUP, player);
            assertFalse(filter.allows(new ItemStack(Items.IRON_SWORD)));
            assertTrue(filter.allows(worn));
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(1, 1, ClickType.PICKUP, player);
            assertTrue(filter.allows(new ItemStack(Items.IRON_SWORD)));
            menu.clicked(1, 0, ClickType.PICKUP, player);
            assertFalse(filter.allows(worn));

            // With shift, the first free slot gets it, but only once.
            player.getInventory().setItem(0, new ItemStack(Items.DIRT, 9));
            for (int i = 0; i < 2; i++) menu.clicked(ItemFilterSettings.SLOTS, 0, ClickType.QUICK_MOVE, player);
            assertEquals(9, player.getInventory().getItem(0).getCount());
            assertTrue(filter.settings().slots().get(1).is(Items.DIRT));
            assertTrue(filter.settings().slots().get(2).isEmpty());
        });
        TestSite.on(server, site -> {
            var filter = (ItemFilterBlockEntity) extender(site, 30257);
            assertNull(items(site, Direction.UP));
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            ItemFilterMenu menu = new ItemFilterMenu(1, player.getInventory(), filter);
            menu.setCarried(new ItemStack(Items.IRON_INGOT));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            assertTrue(filter.settings().slots().getFirst().isEmpty(), "Iron is not a fluid at room temperature");
            menu.setCarried(new ItemStack(Items.LAVA_BUCKET));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            assertTrue(filter.allows(fluid("lava", 1)));
        });
    }

    @Test
    void aFilterForFormsTakesEveryMaterial(MinecraftServer server) {
        TestSite.on(server, site -> {
            var filter = (FormFilterBlockEntity) extender(site, 30259);
            ItemStack bronze = item("plate/bronze");
            assertFalse(filter.allows(bronze));
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            FormFilterMenu menu = new FormFilterMenu(1, player.getInventory(), filter);
            menu.setCarried(bronze);
            menu.clicked(0, 0, ClickType.PICKUP, player);
            assertEquals("plate", filter.form().name());
            assertTrue(filter.allows(bronze) && filter.allows(item("plate/tin")) && !filter.allows(item("ingot/tin")));
            assertTrue(filter.allows(fluid("water", 1)));
            menu.broadcastChanges();
            assertTrue(filter.allows(menu.getSlot(0).getItem()));
            menu.setCarried(new ItemStack(Items.IRON_INGOT));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            assertTrue(filter.allows(new ItemStack(Items.GOLD_INGOT)) && filter.allows(item("ingot/tin")));
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(0, 0, ClickType.PICKUP, player);
            assertNull(filter.form());
            assertNull(filter.logisticsFilter(null));
            assertNotNull(filter.settings());
        });
    }

    private static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(GregTech.id(path)).orElseThrow());
    }
}
