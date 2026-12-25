package gregtech.machine.hopper;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class HoppersTest {
    /** The first tick after they were placed is the fourth, because they rest at the beginning. */
    private static final int UNTIL_FIRST_WORK = 4;

    private static HopperBlockEntity place(TestSite site, String hopper, Direction facing) {
        HopperBlockEntity placed = site.place(site.center(), hopper, HopperBlockEntity.class);
        site.level.setBlock(site.center(), placed.getBlockState().setValue(GTHopperBlock.FACING, facing), Block.UPDATE_CLIENTS);
        return placed;
    }

    private static ChestBlockEntity chest(TestSite site, BlockPos pos) {
        // Hoppers that are asleep have to hear about it.
        site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.level.getBlockEntity(pos);
    }

    private static int count(ChestBlockEntity chest) {
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) count += chest.getItem(slot).getCount();
        return count;
    }

    private static List<Integer> counts(HopperBlockEntity hopper) {
        List<Integer> counts = new ArrayList<>();
        for (int slot = 0; slot < hopper.inventory().getSlots(); slot++) counts.add(hopper.inventory().getStackInSlot(slot).getCount());
        return counts;
    }

    private static void use(TestSite site, MaterialToolItem tool, boolean sneaking, List<String> messages) {
        ServerPlayer player = TestPlayers.holding(site.level, tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel")), messages::add);
        player.setShiftKeyDown(sneaking);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false));
    }

    @Test
    void movesAStackEveryFourTicks(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/steel", Direction.DOWN);
            assertEquals(5, hopper.inventory().getSlots());
            ChestBlockEntity above = chest(site, site.center().above());
            ChestBlockEntity below = chest(site, site.center().below());
            for (int slot = 0; slot < 4; slot++) above.setItem(slot, new ItemStack(Items.APPLE, 64));
            site.tick(UNTIL_FIRST_WORK - 1, hopper);
            assertEquals(256, count(above));
            site.tick(1, hopper);
            assertEquals(192, count(above));
            assertEquals(0, count(below));
            site.tick(4, hopper);
            assertEquals(List.of(128, 64), List.of(count(above), count(below)));
            site.tick(100, hopper);
            assertEquals(List.of(0, 256), List.of(count(above), count(below)));
        });
    }

    @Test
    void aSignalStopsIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/steel", Direction.DOWN);
            ChestBlockEntity below = chest(site, site.center().below());
            hopper.inventory().setStackInSlot(0, new ItemStack(Items.APPLE, 9));
            site.level.setBlock(site.center().east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            site.tick(50, hopper);
            assertEquals(0, count(below));
            site.level.setBlock(site.center().east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            site.tick(1, hopper);
            assertEquals(9, count(below), "It notices at once");
        });
    }

    @Test
    void toolsSetPortions(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/steel", Direction.DOWN);
            ChestBlockEntity below = chest(site, site.center().below());
            List<String> messages = new ArrayList<>();
            use(site, GTTools.SCREWDRIVER.get(), true, messages);
            assertEquals(new HopperSetting(64, false), hopper.setting());
            use(site, GTTools.SOFT_HAMMER.get(), false, messages);
            for (int i = 0; i < 10; i++) use(site, GTTools.SCREWDRIVER.get(), false, messages);
            assertEquals(new HopperSetting(10, false), hopper.setting());
            assertEquals("message.gregtech.hopper.divisible_amount", messages.getLast());
            assertEquals(60, hopper.inventory().getSlotLimit(0));

            hopper.inventory().setStackInSlot(0, new ItemStack(Items.APPLE, 35));
            site.tick(UNTIL_FIRST_WORK, hopper);
            assertEquals(30, count(below));
            assertEquals(5, hopper.inventory().getStackInSlot(0).getCount(), "Not enough for another portion");

            use(site, GTTools.MONKEY_WRENCH.get(), false, messages);
            assertEquals("message.gregtech.hopper.exact_amount", messages.getLast());
            hopper.inventory().setStackInSlot(0, new ItemStack(Items.APPLE, 35));
            site.tick(4, hopper);
            assertEquals(40, count(below), "Only one portion at a time");
        });
    }

    @Test
    void takesItemsFromTheGroundAndDropsThem(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/steel", Direction.EAST);
            Vec3 above = Vec3.atCenterOf(site.center().above());
            ItemEntity lying = new ItemEntity(site.level, above.x, above.y, above.z, new ItemStack(Items.APPLE, 12));
            site.level.addFreshEntity(lying);
            site.tick(UNTIL_FIRST_WORK, hopper);
            assertFalse(lying.isAlive());
            assertEquals(List.of(12, 0, 0, 0, 0), counts(hopper), "It was sorted to the front");
            hopper.inventory().setStackInSlot(0, new ItemStack(Items.APPLE, 12));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.tick(4, hopper));
            assertEquals(1, dropped.size());
            assertEquals(12, dropped.getFirst().getItem().getCount());
            assertEquals(site.center().east(), dropped.getFirst().blockPosition());
        });
    }

    @Test
    void sidesAreThoseOfTheOriginal(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/steel", Direction.DOWN);
            hopper.inventory().setStackInSlot(4, new ItemStack(Items.APPLE));
            HopperBlockEntity queue = place(site, "queue_hopper/steel", Direction.NORTH);
            queue.inventory().setStackInSlot(4, new ItemStack(Items.APPLE));
            for (Direction side : Direction.values()) {
                IItemHandler slots = site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), side);
                assertEquals(0, slots.insertItem(0, new ItemStack(Items.STONE), true).getCount());
                assertEquals(1, slots.insertItem(1, new ItemStack(Items.STONE), true).getCount());
                assertEquals(side != Direction.NORTH, !slots.extractItem(4, 1, true).isEmpty());
                assertTrue(slots.extractItem(0, 1, true).isEmpty());
            }
            place(site, "hopper/steel", Direction.DOWN).inventory().setStackInSlot(4, new ItemStack(Items.APPLE));
            for (Direction side : Direction.values()) {
                IItemHandler slots = site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), side);
                assertEquals(side != Direction.DOWN, slots.insertItem(1, new ItemStack(Items.STONE), true).isEmpty());
                assertEquals(side != Direction.DOWN, !slots.extractItem(4, 1, true).isEmpty());
            }
        });
    }

    @Test
    void aQueueKeepsTheOrder(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "queue_hopper/steel", Direction.DOWN);
            IItemHandler top = hopper.access(Direction.UP);
            List<Item> items = List.of(Items.APPLE, Items.CARROT, Items.POTATO, Items.BEETROOT);
            // Nowhere to go: a solid block is in front.
            site.level.setBlock(site.center().below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            for (var item : items) {
                assertTrue(top.insertItem(0, new ItemStack(item, 3), false).isEmpty());
                site.tick(1, hopper);
            }
            for (int i = 0; i < items.size(); i++) assertTrue(hopper.inventory().getStackInSlot(4 - i).is(items.get(i)));
            ChestBlockEntity below = chest(site, site.center().below());
            site.tick(60, hopper);
            for (int i = 0; i < items.size(); i++) assertTrue(below.getItem(i).is(items.get(i)), "Place " + i);
        });
    }

    @Test
    void placingItOnAPipeOpensThat(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pipe = site.center().below();
            site.level.setBlock(pipe, GTItemPipes.pipes().findFirst().orElseThrow().get().defaultBlockState(), Block.UPDATE_CLIENTS);
            ItemStack stack = GTHoppers.hoppers(HopperKind.HOPPER).getFirst().toStack();
            ServerPlayer player = TestPlayers.holding(site.level, stack);
            ((BlockItem) stack.getItem()).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atBottomCenterOf(site.center()), Direction.UP, pipe, false)));
            assertEquals(Direction.DOWN, site.level.getBlockState(site.center()).getValue(GTHopperBlock.FACING));
            assertTrue(ConnectorBlock.isConnected(site.level.getBlockState(pipe), Direction.UP));
        });
    }

    @Test
    void keepsItsSettingAndDropsItsContents(MinecraftServer server) {
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/steel", Direction.DOWN);
            hopper.set(new HopperSetting(7, true));
            hopper.inventory().setStackInSlot(3, new ItemStack(Items.APPLE, 21));
            CompoundTag saved = hopper.saveWithoutMetadata(server.registryAccess());
            HopperBlockEntity loaded = new PlainHopperBlockEntity(site.center(), hopper.getBlockState());
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(hopper.setting(), loaded.setting());
            assertEquals(counts(hopper), counts(loaded));

            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(21, dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.APPLE)).mapToInt(ItemStack::getCount).sum());
            ItemStack item = dropped.stream().map(ItemEntity::getItem).filter(stack -> !stack.is(Items.APPLE)).findFirst().orElseThrow();
            assertEquals(new HopperSetting(7, true), item.get(GTHoppers.SETTING));

            place(site, "hopper/steel", Direction.DOWN);
            List<ItemEntity> plain = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertNull(plain.getFirst().getItem().get(GTHoppers.SETTING), "A new one stacks with others");
        });
    }

    /** Every number of slots needs a picture, and all slots have to lie on it. */
    @Test
    void everyHopperHasAScreen(MinecraftServer server) {
        GTHoppers.hoppers().forEach(hopper -> {
            int slots = hopper.get().slots();
            assertEquals(0, slots % HopperMenu.columnsFor(slots));
            assertTrue(getClass().getResource("/assets/gregtech/textures/gui/chest/" + slots + ".png") != null, slots + " slots");
        });
        TestSite.on(server, site -> {
            HopperBlockEntity hopper = place(site, "hopper/iridium", Direction.DOWN);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.APPLE, 5));
            HopperMenu menu = new HopperMenu(1, player.getInventory(), hopper);
            assertEquals(36 + 36, menu.slots.size());
            assertEquals(8, menu.slots.getFirst().x);
            assertEquals(8, menu.slots.getFirst().y);
            menu.quickMoveStack(player, 36);
            assertEquals(5, hopper.inventory().getStackInSlot(0).getCount());
            assertFalse(menu.slots.get(36).hasItem());
        });
    }
}
