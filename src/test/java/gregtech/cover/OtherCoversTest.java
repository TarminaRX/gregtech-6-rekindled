package gregtech.cover;

import gregtech.item.CanvasPicture;
import gregtech.item.UsbData;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.registry.GTCovers;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pressure valve, redstone conductors, the item retriever, warning signs and canvases. */
@ExtendWith(EphemeralTestServerProvider.class)
class OtherCoversTest {
    private static final String PIPE = "fluid_pipe/medium/bronze";

    private static FluidPipeBlockEntity pipe(CoverSite site) {
        return (FluidPipeBlockEntity) site.place(site.center(), PIPE);
    }

    private static void fill(FluidPipeBlockEntity pipe, String fluid, int less) {
        int amount = (int) pipe.type().capacity() - less;
        assertEquals(amount, pipe.access(null).fill(CoverSite.fluid(fluid, amount), FluidAction.EXECUTE));
    }

    private static void tickValve(CoverSite site) {
        CoverTicker.tickAfterBlocks(site.site().level, 0);
    }

    @Test
    void aValveOpensOnlyWhenThePipeIsFull(MinecraftServer server) {
        CoverSite.on(server, site -> {
            FluidPipeBlockEntity pipe = pipe(site);
            ((ConnectorBlock) pipe.getBlockState().getBlock()).connect(site.site().level, site.center(), Direction.EAST);
            assertTrue(Covers.install(pipe, Direction.EAST, CoverSite.item("cover/pressure_valve")));
            Pig pig = EntityType.PIG.create(site.site().level);
            pig.setPos(site.center().getCenter().add(1.5, 0, 0));
            site.site().level.addFreshEntity(pig);
            fill(pipe, "steam", 1);
            tickValve(site);
            assertFalse(ConnectorBlock.isConnected(pipe.getBlockState(), Direction.EAST), "It closes the pipe");
            assertEquals(pipe.type().capacity() - 1, pipe.amountIn(0));
            fill(pipe, "steam", (int) pipe.type().capacity() - 1);
            tickValve(site);
            assertEquals(0, pipe.amountIn(0));
            assertTrue(pig.getHealth() < pig.getMaxHealth(), "Steam is hot");
        });
    }

    @Test
    void aValveKeepsLiquidsAndUsesTanks(MinecraftServer server) {
        CoverSite.on(server, site -> {
            FluidPipeBlockEntity pipe = pipe(site);
            Covers.install(pipe, Direction.EAST, CoverSite.item("cover/pressure_valve"));
            fill(pipe, "water", 0);
            tickValve(site);
            assertEquals(pipe.type().capacity(), pipe.amountIn(0));
            site.place(site.center().east(), "drum/bronze");
            tickValve(site);
            assertEquals(0, pipe.amountIn(0));
            assertEquals(pipe.type().capacity(), site.content(site.center().east()).getAmount());
        });
    }

    @Test
    void aValveNeedsAPipeWithNoPipeInFront(MinecraftServer server) {
        CoverSite.on(server, site -> {
            ItemStack valve = CoverSite.item("cover/pressure_valve");
            assertFalse(Covers.canInstall(site.place(site.center(), "drum/bronze"), Direction.EAST, valve));
            FluidPipeBlockEntity pipe = pipe(site);
            Covers.install(pipe, Direction.EAST, valve);
            site.place(site.center().east(), PIPE);
            assertFalse(((ConnectorBlock) pipe.getBlockState().getBlock()).connect(site.site().level, site.center(), Direction.EAST));
            Covers.of(pipe).remove(Direction.EAST);
            assertFalse(Covers.canInstall(pipe, Direction.EAST, valve));
        });
    }

    @Test
    void conductorsLeadRedstoneThrough(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            Covers.install(drum, Direction.WEST, CoverSite.item("cover/redstone_conductor/accept"));
            Covers.install(drum, Direction.EAST, CoverSite.item("cover/redstone_conductor/emit"));
            BlockPos lamp = site.center().east();
            site.site().level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            CoverTicker.tickAfterBlocks(site.site().level, 0);
            assertEquals(15, site.site().level.getSignal(site.center(), Direction.WEST));
            assertEquals(0, site.site().level.getDirectSignal(site.center(), Direction.WEST), "Not through solid blocks");
            assertTrue(site.site().level.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT));
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.AIR.defaultBlockState());
            CoverTicker.tickAfterBlocks(site.site().level, 1);
            assertEquals(0, site.site().level.getSignal(site.center(), Direction.WEST));
        });
    }

    /** Stands in for a pipe until there are some for items. */
    private static final class ItemPipe extends BlockEntity implements ItemNetwork {
        private final List<Stop> stops = new ArrayList<>();
        private final List<Stop> used = new ArrayList<>();
        private boolean hasCapacity = true;

        private ItemPipe(BlockPos pos, BlockState state) {
            super(GTTanks.BARREL_ENTITY.get(), pos, state);
        }

        @Override
        public boolean hasCapacity() {
            return hasCapacity;
        }

        @Override
        public List<Stop> stops() {
            return stops;
        }

        @Override
        public void onRetrieved(Stop from) {
            used.add(from);
        }
    }

    private static ItemPipe itemPipe(CoverSite site) {
        ItemPipe pipe = new ItemPipe(site.center(), site.place(site.center(), "drum/bronze").getBlockState());
        site.site().level.setBlockEntity(pipe);
        Covers.install(pipe, Direction.EAST, CoverSite.item("cover/item_retriever"));
        return pipe;
    }

    private static ItemStackHandler slots(ItemPipe pipe, Direction side, ItemStack... stacks) {
        ItemStackHandler slots = new ItemStackHandler(stacks.length);
        for (int i = 0; i < stacks.length; i++) slots.setStackInSlot(i, stacks[i]);
        pipe.stops.add(new ItemNetwork.Stop(pipe, side, slots));
        return slots;
    }

    @Test
    void aRetrieverFetchesAStackASecond(MinecraftServer server) {
        CoverSite.on(server, site -> {
            assertFalse(Covers.canInstall(site.place(site.center(), "drum/bronze"), Direction.EAST, CoverSite.item("cover/item_retriever")));
            ItemPipe pipe = itemPipe(site);
            site.site().level.setBlockAndUpdate(site.center().east(), Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) site.site().level.getBlockEntity(site.center().east());
            slots(pipe, Direction.EAST, new ItemStack(Items.DIRT, 64));
            ItemStackHandler near = slots(pipe, Direction.WEST, new ItemStack(Items.STONE, 64), new ItemStack(Items.APPLE, 10));
            ItemStackHandler far = slots(pipe, Direction.UP, new ItemStack(Items.APPLE, 20));
            CoverSide cover = Covers.at(pipe, Direction.EAST);
            cover.stack().set(GTCovers.FILTERED_ITEM, Items.APPLE);

            site.tick(0, 15);
            assertTrue(chest.isEmpty());
            site.tick(15, 1);
            assertEquals(10, chest.countItem(Items.APPLE));
            assertEquals(64, near.getStackInSlot(0).getCount());
            site.tick(16, 20);
            assertEquals(30, chest.countItem(Items.APPLE));
            assertTrue(far.getStackInSlot(0).isEmpty());
            assertEquals(2, pipe.used.size());

            // Everything but apples, and not from where they go to.
            site.click(site.center(), Direction.EAST, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            pipe.hasCapacity = false;
            site.tick(35, 1);
            assertEquals(0, chest.countItem(Items.STONE));
            pipe.hasCapacity = true;
            site.tick(55, 1);
            assertEquals(64, chest.countItem(Items.STONE));
            assertEquals(0, chest.countItem(Items.DIRT));
        });
    }

    /** Nothing gets lost if there is no room, and without an inventory it falls out. */
    @Test
    void aRetrieverLosesNothing(MinecraftServer server) {
        CoverSite.on(server, site -> {
            ItemPipe pipe = itemPipe(site);
            ItemStackHandler slots = slots(pipe, Direction.WEST, new ItemStack(Items.STONE, 64));
            site.site().level.setBlockAndUpdate(site.center().east(), Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) site.site().level.getBlockEntity(site.center().east());
            for (int slot = 0; slot < chest.getContainerSize(); slot++) chest.setItem(slot, new ItemStack(slot == 0 ? Items.STONE : Items.DIRT, slot == 0 ? 60 : 64));
            site.tick(15, 1);
            assertEquals(60, slots.getStackInSlot(0).getCount());
            assertEquals(64, chest.countItem(Items.STONE));
            site.tick(35, 1);
            assertEquals(60, slots.getStackInSlot(0).getCount());

            chest.clearContent();
            site.site().level.setBlockAndUpdate(site.center().east(), Blocks.AIR.defaultBlockState());
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.tick(55, 1));
            assertEquals(60, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
            assertTrue(slots.getStackInSlot(0).isEmpty());
        });
    }

    @Test
    void canvasesShowABlock(MinecraftServer server) {
        CoverSite.on(server, site -> {
            ItemStack canvas = new UsbData(1, UsbData.CANVAS, CanvasPicture.write(Blocks.BRICKS.defaultBlockState()))
                    .writeTo(new ItemStack(GTPaper.canvas(DyeColor.RED)));
            BlockEntity barrel = site.place(site.center(), "drum/bronze");
            assertTrue(site.click(site.center(), Direction.NORTH, canvas.copy()).isEmpty());
            CoverSide cover = Covers.at(barrel, Direction.NORTH);
            assertEquals(Blocks.BRICKS.defaultBlockState(), cover.cover().surface(cover).getFirst().copied());
            assertTrue(cover.cover().isDecorative());
            Covers.install(barrel, Direction.SOUTH, new ItemStack(GTPaper.canvas(DyeColor.RED)));
            CoverSide empty = Covers.at(barrel, Direction.SOUTH);
            assertEquals(0xFFFF0000, empty.cover().surface(empty).getFirst().color());
            assertTrue(ItemStack.isSameItemSameComponents(canvas, Covers.of(barrel).remove(Direction.NORTH)));
        });
    }

    /** All designs of all covers that have an item of their own, on every face. */
    @Test
    void everyPictureExists(MinecraftServer server) {
        int[] designs = IntStream.range(0, 512).toArray();
        List<Item> items = new ArrayList<>(List.of(Items.REDSTONE_TORCH, Items.REPEATER));
        GTTechnology.entries().forEach(entry -> items.add(GTTechnology.get(entry.id()).get()));
        Set<ResourceLocation> pictures = new HashSet<>();
        for (Item item : items) {
            Cover cover = GTCovers.find(new ItemStack(item));
            if (cover == null) continue;
            for (int design : designs) {
                cover.surface(design).forEach(picture -> pictures.add(picture.texture()));
                cover.holder(design).forEach(picture -> pictures.add(picture.texture()));
                for (Cover.Face face : Cover.Face.values()) cover.plate(design, face).forEach(picture -> pictures.add(picture.texture()));
            }
        }
        assertTrue(pictures.size() > 150, "Only " + pictures.size());
        for (ResourceLocation picture : pictures) {
            assertNotNull(GTCovers.class.getResource("/assets/" + picture.getNamespace() + "/textures/" + picture.getPath() + ".png"), picture.toString());
        }
    }

    @Test
    void warningsHaveTwentyDesigns(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            Covers.install(drum, Direction.UP, CoverSite.item("cover/warning"));
            for (int i = 1; i <= 20; i++) {
                site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.CHISEL.get()));
                assertEquals(i % 20, Covers.at(drum, Direction.UP).design());
            }
        });
    }
}
