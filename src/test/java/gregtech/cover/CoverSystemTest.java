package gregtech.cover;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTCovers;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Putting covers on and taking them off, and what happens to them when a block is saved, sent or broken. */
@ExtendWith(EphemeralTestServerProvider.class)
class CoverSystemTest {
    private static final String PLATE = "plate/bronze";

    @Test
    void aPlayerPutsAPlateOnOneSide(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            assertNull(Covers.of(drum));
            ItemStack left = site.click(site.center(), Direction.WEST, CoverSite.item(PLATE).copyWithCount(3));
            assertEquals(2, left.getCount());
            Covers covers = Covers.of(drum);
            assertTrue(covers.at(Direction.WEST).stack().is(CoverSite.item(PLATE).getItem()));
            assertEquals(1, covers.at(Direction.WEST).stack().getCount());
            assertNull(covers.at(Direction.EAST));

            left = site.click(site.center(), Direction.WEST, CoverSite.item("plate/iron"));
            assertEquals(1, left.getCount(), "There is one already");
        });
    }

    @Test
    void theEdgesOfAPipeStandForItsSides(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity pipe = site.place(site.center(), "fluid_pipe/medium/bronze");
            site.click(site.center(), Direction.NORTH, new Vec3(0.9, 0.5, 0), site.player(CoverSite.item(PLATE)));
            assertNotNull(Covers.at(pipe, Direction.EAST));
            site.click(site.center(), Direction.NORTH, new Vec3(0.1, 0.1, 0), site.player(CoverSite.item(PLATE)));
            assertNotNull(Covers.at(pipe, Direction.SOUTH));
            assertNull(Covers.at(pipe, Direction.NORTH));
        });
    }

    @Test
    void aPlateKeepsToolsAndHandsAway(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            site.click(site.center(), Direction.WEST, CoverSite.item(PLATE));
            ItemStack wrench = site.click(site.center(), Direction.WEST, CoverSite.tool(GTTools.WRENCH.get()));
            assertEquals(List.of(), site.messages());
            assertEquals(0, ToolWear.current(wrench));
            site.click(site.center(), Direction.EAST, CoverSite.tool(GTTools.WRENCH.get()));
            assertEquals(1, site.messages().size(), "The other sides still work");

            BlockPos oven = site.center().above();
            site.place(oven, "oven/steel");
            ServerPlayer player = site.player(ItemStack.EMPTY);
            assertTrue(Covers.install(site.site().level.getBlockEntity(oven), Direction.EAST, CoverSite.item(PLATE)));
            assertFalse(site.click(oven, Direction.EAST, CoverSite.MIDDLE, player).consumesAction());
            assertTrue(site.click(oven, Direction.WEST, CoverSite.MIDDLE, player).consumesAction());
            assertNotNull(Covers.of(drum));
        });
    }

    @Test
    void aChiselChangesTheDesign(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            site.click(site.center(), Direction.UP, CoverSite.item(PLATE));
            ItemStack chisel = CoverSite.tool(GTTools.CHISEL.get());
            for (int clicks = 1; clicks <= 7; clicks++) {
                chisel = site.click(site.center(), Direction.UP, chisel);
                assertEquals(clicks % 6, Covers.at(drum, Direction.UP).design());
            }
            assertEquals(7, ToolWear.current(chisel), "A hundredth of 25 for each, rounded up");
        });
    }

    /** Smelteries take none, and wooden barrels only plates. */
    @Test
    void onlySomeBlocksTakeCovers(MinecraftServer server) {
        CoverSite.on(server, site -> {
            assertFalse(Covers.canInstall(site.place(site.center(), "crucible/bronze"), Direction.UP, CoverSite.item(PLATE)));
            assertTrue(Covers.canInstall(site.place(site.center(), "barrel/wooden"), Direction.UP, CoverSite.item(PLATE)));
            site.site().level.setBlockAndUpdate(site.center(), Blocks.FURNACE.defaultBlockState());
            assertFalse(Covers.canInstall(site.site().level.getBlockEntity(site.center()), Direction.UP, CoverSite.item(PLATE)));
            assertFalse(Covers.canInstall(site.place(site.center(), "drum/bronze"), Direction.UP, new ItemStack(Items.IRON_INGOT)));
        });
    }

    /** They have a look at the item first, in case it is fuel. */
    @Test
    void burningBoxesTakeWhatDoesNotBurn(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity box = site.place(site.center(), "burning_box/solid/steel");
            assertTrue(site.click(site.center(), Direction.UP, CoverSite.item(PLATE)).isEmpty());
            assertNotNull(Covers.at(box, Direction.UP));
        });
    }

    @Test
    void takingOneOffGivesItBack(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            site.click(site.center(), Direction.WEST, CoverSite.item(PLATE));
            site.click(site.center(), Direction.EAST, CoverSite.item("plate/tin"));
            assertTrue(Covers.of(drum).remove(Direction.WEST).is(CoverSite.item(PLATE).getItem()));
            assertNull(Covers.at(drum, Direction.WEST));
            assertTrue(Covers.of(drum).remove(Direction.UP).isEmpty());
            Covers.of(drum).remove(Direction.EAST);
            assertNull(Covers.of(drum), "Nothing stays behind");
            assertFalse(drum.hasAttachments());
        });
    }

    @Test
    void coversAreSavedAndSent(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            Covers.install(drum, Direction.WEST, CoverSite.item(PLATE));
            Covers.at(drum, Direction.WEST).setDesign(3);
            Covers.at(drum, Direction.WEST).setValue(-5);
            Covers.of(drum).setStopped(true);

            CompoundTag saved = drum.saveWithFullMetadata(server.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(site.center(), drum.getBlockState(), saved, server.registryAccess());
            CoverSide side = Covers.at(loaded, Direction.WEST);
            assertTrue(side.stack().is(CoverSite.item(PLATE).getItem()));
            assertEquals(3, side.design());
            assertEquals(-5, side.value());
            assertTrue(Covers.of(loaded).isStopped());

            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess(), ConnectionType.NEOFORGE);
            Covers.SyncHandler handler = new Covers.SyncHandler();
            handler.write(buffer, Covers.of(drum), true);
            Covers received = handler.read(site.place(site.center().above(), "drum/bronze"), buffer, null);
            assertEquals(3, received.at(Direction.WEST).design());
            assertNull(received.at(Direction.EAST));
            assertEquals(0, buffer.readableBytes());
        });
    }

    /** The original writes them into the item of the machine, so they come back with it. */
    @Test
    void coversStayOnABrokenBlock(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockPos ground = site.center().below();
            site.site().level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            Covers.install(drum, Direction.NORTH, CoverSite.item(PLATE));
            Covers.at(drum, Direction.NORTH).setDesign(2);

            List<ItemEntity> dropped = site.site().itemsDroppedBy(() ->
                    Block.dropResources(drum.getBlockState(), site.site().level, site.center(), drum, null, ItemStack.EMPTY));
            assertEquals(1, dropped.size());
            ItemStack item = dropped.getFirst().getItem();
            assertTrue(item.has(GTCovers.COVERS_ON_ITEM));

            site.site().level.removeBlock(site.center(), false);
            ServerPlayer player = site.player(item);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false);
            assertTrue(player.gameMode.useItemOn(player, site.site().level, item, InteractionHand.MAIN_HAND, hit).consumesAction());
            BlockEntity placed = site.site().level.getBlockEntity(site.center());
            assertEquals(2, Covers.at(placed, Direction.NORTH).design());
            assertFalse(placed.components().has(GTCovers.COVERS_ON_ITEM.get()), "Or they would come back from the dead");
        });
    }

    @Test
    void platesLookLikeTheirMaterial(MinecraftServer server) {
        List<ItemStack> plates = Stream.of("plate", "plateDouble", "plateTriple", "plateQuadruple", "plateQuintuple", "plateDense", "plateCurved", "plateGem", "foil")
                .flatMap(form -> GTMaterialItems.ofForm(MaterialCatalog.get().form(form)).stream()).map(plate -> plate.toStack()).toList();
        assertTrue(plates.size() > 3000);
        for (ItemStack plate : plates) {
            Cover cover = assertInstanceOf(PanelCover.class, GTCovers.find(plate), plate::toString);
            for (int design = 0; design < 9; design++) {
                for (CoverPicture picture : cover.surface(design)) assertPicture(picture);
            }
        }
        assertNull(GTCovers.find(CoverSite.item("ingot/bronze")));
    }

    static void assertPicture(CoverPicture picture) {
        if (!picture.texture().getNamespace().equals(GregTech.MOD_ID)) return;
        assertNotNull(CoverPicture.class.getResource("/assets/gregtech/textures/" + picture.texture().getPath() + ".png"), picture.toString());
    }
}
