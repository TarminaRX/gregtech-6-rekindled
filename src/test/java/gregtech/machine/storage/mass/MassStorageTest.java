package gregtech.machine.storage.mass;

import gregtech.TestPlayers;
import gregtech.logistics.LogisticsStorage;
import gregtech.logistics.LogisticsStorage.Priority;
import gregtech.machine.TestSite;
import gregtech.machine.storage.shelf.ClickedSide;
import gregtech.registry.GTMassStorage;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MassStorageTest {
    private static final Vec3 ITEM_FIELD = front(8, 10);

    /** A place on the front, which is to the north, in pixels from its upper left corner. */
    private static Vec3 front(double x, double y) {
        return new Vec3(1 - x / 16, 1 - y / 16, 0);
    }

    private static MassStorageBlockEntity place(TestSite site, String block) {
        return site.place(site.center(), block, MassStorageBlockEntity.class);
    }

    private static IItemHandler slots(TestSite site, BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
    }

    private static void fill(MassStorageBlockEntity storage, Item item, int amount) {
        storage.setContents(new MassStorageContents(new ItemStack(item), amount, 0, storage.contents().settings()));
    }

    private static InteractionResult click(TestSite site, Vec3 where, ServerPlayer player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(site.center()).add(where), Direction.NORTH, site.center(), false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel"));
    }

    private static List<String> useTool(TestSite site, ItemStack tool) {
        List<String> messages = new ArrayList<>();
        click(site, ITEM_FIELD, TestPlayers.holding(site.level, tool, messages::add));
        return messages;
    }

    private static int count(List<ItemEntity> entities, Item item) {
        return entities.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static ItemStack material(String form, String material, int count) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        assertFalse(stack.isEmpty(), form + material);
        return stack;
    }

    @Test
    void capacitiesAreThoseOfTheOriginal(MinecraftServer server) {
        assertEquals(60 + 60 + 13 + 4, GTMassStorage.massStorages().size());
        GTMassStorage.massStorages().forEach(block -> assertEquals(switch (block.getId().getPath()) {
            case "plastic_storage_box/128" -> 128;
            case "plastic_storage_box/256" -> 256;
            case "plastic_storage_box/512" -> 512;
            case "plastic_storage_box/1024" -> 1024;
            case "item_barrel/weedwood", "item_barrel/wooden_with_lead_hoops", "item_barrel/wooden_with_bismuth_hoops",
                 "item_barrel/wooden_with_bronze_hoops", "item_barrel/wooden_with_brass_hoops" -> 5000;
            default -> block.getId().getPath().startsWith("item_barrel/") ? 10_000 : 1_000_000;
        }, block.get().capacity(), block.getId().toString()));
    }

    @Test
    void theFrontHasButtonsWhereTheyArePainted(MinecraftServer server) {
        assertEquals(FrontArea.BORDER, FrontArea.at(new ClickedSide(0.5, 8)));
        assertEquals(FrontArea.BORDER, FrontArea.at(new ClickedSide(8, 15.5)));
        assertEquals(FrontArea.PANEL, FrontArea.at(new ClickedSide(8, 3)));
        assertEquals(FrontArea.PANEL, FrontArea.at(new ClickedSide(2, 8.5)));
        assertEquals(FrontArea.ITEM, FrontArea.at(new ClickedSide(8, 8)));
        List<FrontArea> left = List.of(FrontArea.TAKE_8, FrontArea.TAKE_4, FrontArea.TAKE_1);
        List<FrontArea> right = List.of(FrontArea.TAKE_64, FrontArea.TAKE_32, FrontArea.TAKE_16);
        IntStream.range(0, 3).forEach(row -> {
            assertEquals(left.get(row), FrontArea.at(new ClickedSide(2, 7 + 3 * row)));
            assertEquals(right.get(row), FrontArea.at(new ClickedSide(14, 7 + 3 * row)));
        });
        for (Direction side : Direction.Plane.HORIZONTAL) {
            // A bit to the right of whoever looks at this side.
            Vec3 right2 = new Vec3(0.5, 0.75, 0.5).add(Vec3.atLowerCornerOf(side.getCounterClockWise().getNormal()).scale(0.25));
            assertEquals(new ClickedSide(12, 4), ClickedSide.of(side, right2), side.toString());
        }
    }

    @Test
    void clicksPutItemsInAndTakeThemOut(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.COBBLESTONE, 40));
            ServerPlayer clumsy = TestPlayers.holding(site.level, new ItemStack(Items.IRON_INGOT, 5));
            click(site, front(0.5, 8), clumsy);
            assertEquals(5, clumsy.getMainHandItem().getCount(), "Its border does nothing");
            click(site, ITEM_FIELD, player);
            assertTrue(player.getMainHandItem().isEmpty());
            assertEquals(40, storage.amount());

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 5));
            click(site, ITEM_FIELD, player);
            assertEquals(5, player.getMainHandItem().getCount(), "It takes only one kind");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (int slot = 9; slot < 20; slot++) player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
            player.getInventory().setItem(20, new ItemStack(Items.DIRT, 3));
            click(site, front(8, 3), player);
            assertEquals(40, storage.amount(), "Only the large field takes everything");
            click(site, ITEM_FIELD, player);
            assertEquals(40 + 11 * 64, storage.amount());
            assertEquals(3, player.getInventory().getItem(20).getCount());

            int left = storage.amount();
            for (int[] button : new int[][] {{2, 13, 1}, {2, 10, 4}, {2, 7, 8}, {14, 13, 16}, {14, 10, 32}, {14, 7, 64}}) {
                List<ItemEntity> dropped = site.itemsDroppedBy(() -> click(site, front(button[0], button[1]), player));
                assertEquals(button[2], count(dropped, Items.COBBLESTONE));
                assertEquals(site.center().north(), dropped.getFirst().blockPosition());
                left -= button[2];
                assertEquals(left, storage.amount());
            }
        });
    }

    @Test
    void itemsThatDoNotStackComeOutOneByOne(MinecraftServer server) {
        TestSite.on(server, site -> {
            fill(place(site, "mass_storage/bronze"), Items.SADDLE, 10);
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> click(site, front(14, 7), TestPlayers.holding(site.level, ItemStack.EMPTY)));
            assertEquals(10, dropped.size());
            assertTrue(dropped.stream().allMatch(entity -> entity.getItem().getCount() == 1));
        });
    }

    @Test
    void otherModsSeeAndMoveMoreThanAStack(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            for (Direction side : Direction.values()) {
                assertTrue(ItemHandlerHelper.insertItem(slots(site, site.center(), side), new ItemStack(Items.COBBLESTONE, 64), false).isEmpty());
            }
            assertEquals(6 * 64, storage.amount());
            IItemHandler slots = slots(site, site.center(), Direction.UP);
            // Some mods move more than a stack at once.
            assertTrue(slots.insertItem(0, new ItemStack(Items.COBBLESTONE, 500_000), true).isEmpty());
            assertEquals(6 * 64, storage.amount(), "That was only a question");
            assertTrue(slots.insertItem(0, new ItemStack(Items.COBBLESTONE, 500_000), false).isEmpty());
            assertEquals(384 + 500_000, slots.getStackInSlot(1).getCount());
            assertEquals(384, slots.insertItem(0, new ItemStack(Items.COBBLESTONE, 500_000), false).getCount(), "Not more than a million fit");
            assertEquals(1_000_000, storage.amount());
            assertEquals(64, slots.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount());
            assertEquals(5, slots.insertItem(0, new ItemStack(Items.DIRT, 5), false).getCount());

            assertEquals(64, slots.extractItem(1, Integer.MAX_VALUE, true).getCount(), "Only one stack at a time comes out");
            assertEquals(1_000_000, storage.amount());
            assertEquals(64, slots.extractItem(1, Integer.MAX_VALUE, false).getCount());
            assertEquals(999_936, storage.amount());
            slots.getStackInSlot(1).setCount(1);
            assertEquals(999_936, storage.amount(), "What it shows is a copy");
        });
    }

    @Test
    void hoppersOfMinecraftFillAndEmptyIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            fill(storage, Items.COBBLESTONE, 1000);
            BlockPos above = site.center().above();
            BlockPos below = site.center().below();
            site.level.setBlockAndUpdate(above, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            site.level.setBlockAndUpdate(below, Blocks.HOPPER.defaultBlockState());
            HopperBlockEntity giving = (HopperBlockEntity) site.level.getBlockEntity(above);
            HopperBlockEntity taking = (HopperBlockEntity) site.level.getBlockEntity(below);
            giving.setItem(0, new ItemStack(Items.COBBLESTONE, 10));
            for (int i = 0; i < 200; i++) {
                HopperBlockEntity.pushItemsTick(site.level, above, site.level.getBlockState(above), giving);
                HopperBlockEntity.pushItemsTick(site.level, below, site.level.getBlockState(below), taking);
            }
            assertTrue(giving.isEmpty());
            int taken = IntStream.range(0, 5).map(slot -> taking.getItem(slot).getCount()).sum();
            assertTrue(taken > 0);
            assertEquals(1010, storage.amount() + taken);
        });
    }

    @Test
    void piecesBecomeWholeItems(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            storage.insert(material("ingot", "Bronze", 1), false);
            assertEquals(8, storage.insert(material("nugget", "Bronze", 8), false));
            assertEquals(1, storage.amount());
            assertEquals(1, storage.insert(material("nugget", "Bronze", 1), false));
            assertEquals(2, storage.amount());
            assertEquals(0, storage.partialUnits());
            assertEquals(3, storage.insert(material("blockIngot", "Bronze", 3), false));
            assertEquals(2 + 27, storage.amount());
            assertEquals(0, storage.insert(material("dust", "Bronze", 1), false), "Dust is no ingot");
            assertEquals(0, storage.insert(material("nugget", "Copper", 1), false));

            fill(storage, Items.IRON_INGOT, 1);
            assertEquals(9, storage.insert(material("nugget", "Iron", 9), false), "Those of Minecraft count as well");
            assertEquals(2, storage.amount());

            assertEquals(0, storage.insert(material("dust", "Bronze", 1), false));
            storage.setContents(MassStorageContents.EMPTY);
            storage.insert(material("dust", "Bronze", 1), false);
            storage.insert(material("dustTiny", "Bronze", 7), false);
            storage.insert(material("dustSmall", "Bronze", 1), false);
            assertEquals(2, storage.amount());
            // 7/9 + 1/4 - 1 = 1/36, or two of 72.
            assertEquals(MaterialItemLookup.stack("dustDiv72", MaterialCatalog.get().material("Bronze"), 2).toString(),
                    PartialUnits.stackOf(storage.storedKind(), storage.partialUnits()).toString());

            fill(storage, Items.GLASS, 5);
            assertEquals(0, storage.insert(new ItemStack(Items.GLASS_PANE), false));
        });
    }

    @Test
    void piecesDropWhenItIsBroken(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            storage.insert(material("ingot", "Bronze", 3), false);
            storage.insert(material("nugget", "Bronze", 5), false);
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(3, count(dropped, material("ingot", "Bronze", 1).getItem()));
            assertEquals(5, count(dropped, material("nugget", "Bronze", 1).getItem()));
            assertEquals(1, count(dropped, storage.block().asItem()));
        });
    }

    @Test
    void theFilterStaysUntilAScrewdriverSaysOtherwise(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            fill(storage, Items.COBBLESTONE, 2);
            IItemHandler slots = slots(site, site.center(), Direction.UP);
            slots.extractItem(1, 64, false);
            assertTrue(storage.storedKind().is(Items.COBBLESTONE));
            assertEquals(1, slots.insertItem(0, new ItemStack(Items.DIRT), false).getCount());
            assertEquals(List.of("message.gregtech.mass_storage.filter_resets"), useTool(site, tool(GTTools.SCREWDRIVER.get())));
            assertTrue(storage.storedKind().isEmpty());
            assertTrue(slots.insertItem(0, new ItemStack(Items.DIRT), false).isEmpty());
            slots.extractItem(1, 1, false);
            assertTrue(storage.storedKind().isEmpty());
            assertEquals(List.of("message.gregtech.mass_storage.filter_stays"), useTool(site, tool(GTTools.SCREWDRIVER.get())));
        });
    }

    @Test
    void aMonkeyWrenchLetsItFillWhatIsBelow(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity upper = site.place(site.center().above(), "mass_storage/bronze", MassStorageBlockEntity.class);
            MassStorageBlockEntity lower = place(site, "plastic_storage_box/128");
            fill(upper, Items.COBBLESTONE, 1000);
            site.tick(200, upper, lower);
            assertEquals(0, lower.amount());
            upper.setContents(new MassStorageContents(new ItemStack(Items.COBBLESTONE), 1000, 0, MassStorageContents.FILLS_BELOW));
            site.tick(400, upper, lower);
            assertEquals(128, lower.amount());
            assertEquals(872, upper.amount());
            assertEquals(1, slots(site, site.center().above(), Direction.DOWN).insertItem(0, new ItemStack(Items.COBBLESTONE), false).getCount(),
                    "Nothing gets in where it goes out");
            // Room below is used in the next tick, because the lower one tells.
            slots(site, site.center(), Direction.NORTH).extractItem(1, 64, false);
            site.tick(1, lower, upper);
            assertEquals(128, lower.amount());
            assertEquals(808, upper.amount());
        });
    }

    @Test
    void aCutterLetsOnlyTheOverflowGoDown(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity box = site.place(site.center(), "plastic_storage_box/128", MassStorageBlockEntity.class);
            assertEquals(List.of("message.gregtech.mass_storage.emits_overflow"), useTool(site, tool(GTTools.WIRE_CUTTER.get())));
            fill(box, Items.COBBLESTONE, 128);
            assertEquals(256, box.insert(new ItemStack(Items.COBBLESTONE, 400), false), "There is some room for what cannot go down");
            assertEquals(128 + 256, box.amount());
            site.level.setBlockAndUpdate(site.center().below(), Blocks.CHEST.defaultBlockState());
            site.tick(100, box);
            assertEquals(128, box.amount());
            IItemHandler chest = slots(site, site.center().below(), Direction.UP);
            assertEquals(256, IntStream.range(0, chest.getSlots()).map(slot -> chest.getStackInSlot(slot).getCount()).sum());
        });
    }

    @Test
    void aSoftHammerEmptiesIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            fill(storage, Items.COBBLESTONE, 129 * 64 + 10);
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> useTool(site, tool(GTTools.SOFT_HAMMER.get())));
            assertEquals(128 * 64, count(dropped, Items.COBBLESTONE));
            assertEquals(64 + 10, storage.amount());
            dropped = site.itemsDroppedBy(() -> useTool(site, tool(GTTools.SOFT_HAMMER.get())));
            assertEquals(74, count(dropped, Items.COBBLESTONE));
            assertTrue(storage.storedKind().isEmpty(), "This also resets the filter");
        });
    }

    @Test
    void aMagnifyingGlassTellsEverything(MinecraftServer server) {
        TestSite.on(server, site -> {
            fill(place(site, "mass_storage/bronze"), Items.COBBLESTONE, 1234);
            List<String> messages = useTool(site, tool(GTTools.MAGNIFYING_GLASS.get()));
            assertEquals(4, messages.size());
            assertTrue(messages.getFirst().startsWith("message.gregtech.mass_storage.contains"));
        });
    }

    @Test
    void tapeKeepsAMillionItemsInTheItem(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "logistics_mass_storage/bronze");
            ItemStack named = new ItemStack(Items.DIAMOND);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Shiny"));
            storage.setContents(new MassStorageContents(named, 1_000_000, 0, MassStorageContents.EMITS_OVERFLOW));
            assertEquals(List.of("message.gregtech.mass_storage.too_little_tape"), useTool(site, GTMassStorage.tapesById().get(12002).toStack()));
            ServerPlayer player = TestPlayers.holding(site.level, GTMassStorage.tapesById().get(12008).toStack());
            click(site, ITEM_FIELD, player);
            assertTrue(storage.isTaped());
            assertTrue(storage.getBlockState().getValue(MassStorageBlock.TAPED));
            assertEquals(9_000_000L, player.getMainHandItem().get(GTMassStorage.TAPE_LEFT));
            assertTrue(player.getMainHandItem().is(GTMassStorage.tapesById().get(12009)));
            IItemHandler slots = slots(site, site.center(), Direction.UP);
            assertTrue(slots.extractItem(1, 1, false).isEmpty());
            assertEquals(1, slots.insertItem(0, named, false).getCount());

            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(1, dropped.size(), "Nothing falls out");
            ItemStack item = dropped.getFirst().getItem();
            assertEquals(1, item.getMaxStackSize());
            // Through a save file and back into the world.
            var ops = site.level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            item = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, item).getOrThrow()).getOrThrow();
            site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            ServerPlayer builder = TestPlayers.holding(site.level, item);
            BlockHitResult ground = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center().below(), false);
            builder.gameMode.useItemOn(builder, site.level, item, InteractionHand.MAIN_HAND, ground);
            MassStorageBlockEntity again = assertInstanceOf(MassStorageBlockEntity.class, site.level.getBlockEntity(site.center()));
            assertEquals(1_000_000, again.amount());
            assertEquals("Shiny", again.storedKind().getHoverName().getString());
            assertTrue(again.has(MassStorageContents.EMITS_OVERFLOW));
            assertTrue(again.getBlockState().getValue(MassStorageBlock.TAPED));

            site.level.setBlockAndUpdate(site.center(), again.getBlockState().setValue(MassStorageBlock.FACING, Direction.NORTH));
            useTool(site, tool(GTTools.KNIFE.get()));
            assertFalse(again.isTaped());
            assertFalse(again.getBlockState().getValue(MassStorageBlock.TAPED));
        });
    }

    @Test
    void savingKeepsEverything(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            MassStorageContents contents = new MassStorageContents(new ItemStack(Items.IRON_INGOT), 987_654, 12_345, MassStorageContents.FORGETS_KIND);
            storage.setContents(contents);
            var saved = storage.saveWithFullMetadata(site.level.registryAccess());
            MassStorageBlockEntity loaded = (MassStorageBlockEntity) BlockEntity.loadStatic(site.center(), storage.getBlockState(), saved, site.level.registryAccess());
            assertEquals(contents, loaded.contents());
            // An empty one still knows its filter.
            storage.setContents(new MassStorageContents(new ItemStack(Items.IRON_INGOT), 0, 0, 0));
            saved = storage.saveWithFullMetadata(site.level.registryAccess());
            loaded = (MassStorageBlockEntity) BlockEntity.loadStatic(site.center(), storage.getBlockState(), saved, site.level.registryAccess());
            assertTrue(loaded.storedKind().is(Items.IRON_INGOT));
        });
    }

    @Test
    void breakingDropsUpTo512StacksAndKeepsTheSettings(MinecraftServer server) {
        TestSite.on(server, site -> {
            MassStorageBlockEntity storage = place(site, "mass_storage/bronze");
            storage.setContents(new MassStorageContents(new ItemStack(Items.COBBLESTONE), 512 * 64 + 100, 0, MassStorageContents.FILLS_BELOW));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertEquals(512 * 64, count(dropped, Items.COBBLESTONE));
            ItemStack item = dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(storage.block().asItem())).findFirst().orElseThrow();
            assertEquals(new MassStorageContents(ItemStack.EMPTY, 0, 0, MassStorageContents.FILLS_BELOW), MassStorageItem.contentsOf(item));
            assertEquals(16, item.getMaxStackSize());
            place(site, "mass_storage/bronze");
            dropped = site.itemsDroppedBy(() -> site.level.destroyBlock(site.center(), true));
            assertNull(dropped.getFirst().getItem().get(GTMassStorage.CONTENTS), "New ones stack with those from the crafting table");
        });
    }

    @Test
    void explosionsTakeWhatIsNotTaped(MinecraftServer server) {
        TestSite.on(server, site -> {
            fill(place(site, "mass_storage/bronze"), Items.COBBLESTONE, 500);
            assertEquals(0, count(site.itemsDroppedBy(() -> explode(site)), Items.COBBLESTONE));
            assertTrue(site.level.getBlockState(site.center()).isAir());
        });
    }

    private static void explode(TestSite site) {
        Explosion explosion = new Explosion(site.level, null, site.center().getX(), site.center().getY(), site.center().getZ(), 1, false,
                Explosion.BlockInteraction.DESTROY, List.of(site.center()));
        site.level.getBlockState(site.center()).onBlockExploded(site.level, site.center(), explosion);
    }

    @Test
    void onlyTheLogisticsKindBelongsToANetwork(MinecraftServer server) {
        TestSite.on(server, site -> {
            LogisticsStorage ordinary = place(site, "mass_storage/bronze");
            assertFalse(ordinary.connectsToLogistics(Direction.UP));
            assertEquals(Priority.DISABLED, ordinary.itemPriority());
            MassStorageBlockEntity storage = place(site, "logistics_mass_storage/bronze");
            for (Direction side : Direction.values()) assertTrue(storage.connectsToLogistics(side));
            assertEquals(Priority.GENERIC, storage.itemPriority());
            fill(storage, Items.COBBLESTONE, 0);
            assertEquals(Priority.SEMI_FILTERED, storage.itemPriority());
            assertEquals(Priority.DISABLED, storage.fluidPriority());
        });
    }

    @Test
    void bothKindsPreferWhatTheyHoldAndItsPieces(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (String block : List.of("mass_storage/bronze", "logistics_mass_storage/bronze")) {
                MassStorageBlockEntity storage = place(site, block);
                assertNull(storage.logisticsFilter(null));
                fill(storage, material("ingot", "Bronze", 1).getItem(), 0);
                var filter = storage.logisticsFilter(Direction.UP);
                assertTrue(filter.test(material("ingot", "Bronze", 1)));
                assertTrue(filter.test(material("nugget", "Bronze", 1)));
                assertTrue(filter.test(material("blockIngot", "Bronze", 1)));
                assertFalse(filter.test(material("dust", "Bronze", 1)));
                assertFalse(filter.test(material("ingot", "Copper", 1)));
                fill(storage, Items.COBBLESTONE, 1_000_000);
                assertTrue(storage.logisticsFilter(null).test(new ItemStack(Items.COBBLESTONE)), "Also if it is full");
                assertFalse(storage.logisticsFilter(null).test(new ItemStack(Items.DIRT)));
            }
        });
    }

    /** An aisle of five blocks with storage on both sides. */
    @Test
    void theInserterSortsAnInventory(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos start = site.center();
            Level level = site.level;
            for (int x = 0; x < 5; x++) level.setBlockAndUpdate(start.offset(x, -1, 0), Blocks.STONE.defaultBlockState());
            BlockPos inserter = start.west();
            Block block = GTMassStorage.STORAGE_INSERTER.get();
            level.setBlockAndUpdate(inserter, block.defaultBlockState());
            MassStorageBlockEntity cobblestone = storage(site, start.offset(1, 0, 1), Direction.NORTH);
            MassStorageBlockEntity iron = storage(site, start.offset(2, 1, -1), Direction.SOUTH);
            MassStorageBlockEntity empty = storage(site, start.offset(3, 0, 1), Direction.NORTH);
            MassStorageBlockEntity turnedAway = storage(site, start.offset(1, 0, -1), Direction.NORTH);
            fill(cobblestone, Items.COBBLESTONE, 1);
            fill(iron, Items.IRON_INGOT, 1);
            fill(turnedAway, Items.DIRT, 1);

            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.COBBLESTONE, 10));
            player.getInventory().setItem(9, new ItemStack(Items.COBBLESTONE, 20));
            player.getInventory().setItem(10, new ItemStack(Items.IRON_INGOT, 30));
            player.getInventory().setItem(11, new ItemStack(Items.TORCH, 5));
            player.getInventory().setItem(12, new ItemStack(Items.DIRT, 7));
            clickInserter(site, inserter, player);
            assertEquals(11, cobblestone.amount(), "With something in the hand it is about that");
            assertEquals(20, player.getInventory().getItem(9).getCount());

            clickInserter(site, inserter, player);
            assertEquals(31, cobblestone.amount());
            assertEquals(31, iron.amount());
            assertEquals(1, turnedAway.amount());
            assertTrue(empty.storedKind().is(Items.DIRT), "The rest looks for a new place");
            assertEquals(5, player.getInventory().getItem(11).getCount());
        });
    }

    private static MassStorageBlockEntity storage(TestSite site, BlockPos pos, Direction facing) {
        MassStorageBlockEntity storage = site.place(pos, "mass_storage/bronze", MassStorageBlockEntity.class);
        site.level.setBlockAndUpdate(pos, storage.getBlockState().setValue(MassStorageBlock.FACING, facing));
        return storage;
    }

    private static void clickInserter(TestSite site, BlockPos inserter, ServerPlayer player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(inserter).add(0.5, 0, 0), Direction.EAST, inserter, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
}
