package gregtech.machine.crucible;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.machine.melting.MoldShapes;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MoldTest {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final int INGOT = 0b01110_01110_01110_01110_01110;

    @Test
    void aChiselCarvesTheSquareItHits(MinecraftServer server) {
        with(server, (site, mold) -> {
            ServerPlayer player = holding(site, GTTools.CHISEL);
            clickSquare(site, mold.getBlockPos(), player, 3, 1);
            assertEquals(MoldShapes.square(3, 1), mold.shape());
            long wear = ToolWear.current(player.getMainHandItem());
            assertEquals(25, wear);
            // The same square again and the rim do nothing.
            clickSquare(site, mold.getBlockPos(), player, 3, 1);
            click(site, mold.getBlockPos(), player, 0.05, 0.5);
            assertEquals(MoldShapes.square(3, 1), mold.shape());
            assertEquals(wear, ToolWear.current(player.getMainHandItem()));
        });
    }

    @Test
    void wrenchAndScrewdriverTurnTheShape(MinecraftServer server) {
        with(server, (site, mold) -> {
            mold.setShape(INGOT);
            clickSquare(site, mold.getBlockPos(), holding(site, GTTools.WRENCH), 2, 2);
            assertEquals(MoldShapes.rotate(INGOT), mold.shape());
            clickSquare(site, mold.getBlockPos(), holding(site, GTTools.SCREWDRIVER), 2, 2);
            assertEquals(INGOT, mold.shape());
        });
    }

    @Test
    void metalFlowsInFromTheClickedSideAndComesOutAsAnItem(MinecraftServer server) {
        with(server, (site, mold) -> {
            CrucibleBlockEntity crucible = crucibleWithTin(site, mold.getBlockPos().east());
            mold.setShape(INGOT);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            click(site, mold.getBlockPos(), player, 0.1, 0.5);
            assertNull(mold.displayedMaterial(), "There is no crucible in the west");
            click(site, mold.getBlockPos(), player, 0.9, 0.5);
            assertEquals("Tin", mold.displayedMaterial().name());
            assertTrue(mold.isDisplayedMolten());
            assertEquals(3 * UNIT, crucible.process().contents().total());

            // 595 K of heat above the 505 K at which tin melts, 5 K for each tick.
            site.tick(119, mold);
            assertTrue(mold.casting().isEmpty());
            site.tick(1, mold);
            assertTrue(ItemStack.matches(tin("ingot"), mold.casting()), mold.casting().toString());

            click(site, mold.getBlockPos(), player, 0.5, 0.5);
            assertTrue(ItemStack.matches(tin("ingot"), player.getMainHandItem()));
            assertTrue(player.getHealth() < player.getMaxHealth() || player.isInvulnerableTo(player.damageSources().generic()),
                    "It is still hot");
            site.tick(1, mold);
            assertNull(mold.displayedMaterial());
        });
    }

    @Test
    void aClickInTheMiddleFindsTheCrucible(MinecraftServer server) {
        with(server, (site, mold) -> {
            crucibleWithTin(site, mold.getBlockPos().south());
            mold.setShape(INGOT);
            click(site, mold.getBlockPos(), TestPlayers.holding(site.level, new ItemStack(Items.DIRT)), 0.5, 0.5);
            assertEquals("Tin", mold.displayedMaterial().name());
        });
    }

    @Test
    void hoppersWaitUntilItIsCold(MinecraftServer server) {
        with(server, (site, mold) -> {
            CrucibleBlockEntity crucible = crucibleWithTin(site, mold.getBlockPos().south());
            mold.setShape(INGOT);
            assertTrue(crucible.pourInto(mold));
            var hopper = site.level.getCapability(Capabilities.ItemHandler.BLOCK, mold.getBlockPos(), Direction.DOWN);
            site.tick(120, mold);
            assertTrue(hopper.extractItem(0, 1, false).isEmpty());
            site.tick(100, mold);
            assertTrue(ItemStack.matches(tin("ingot"), hopper.extractItem(0, 1, false)));
        });
    }

    @Test
    void aStoneMoldMeltsUnderSteel(MinecraftServer server) {
        TestSite.on(server, site -> {
            MoldBlockEntity mold = site.place(site.center(), "mold/stone", MoldBlockEntity.class);
            mold.setShape(INGOT);
            mold.fill(MaterialCatalog.get().material("Steel"), UNIT, 2100);
            site.tick(1, mold);
            assertTrue(site.level.getBlockState(site.center()).is(Blocks.LAVA));
        });
    }

    @Test
    void keepsItsShapeAsAnItem(MinecraftServer server) {
        with(server, (site, mold) -> {
            mold.setShape(INGOT);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(mold.getBlockPos()));
            assertEquals(1, drops.size(), "No tool is needed");
            assertEquals(INGOT, MoldItem.shapeOf(drops.getFirst().getItem()));

            MoldBlockEntity placed = site.place(site.center(), "mold/ceramic", MoldBlockEntity.class);
            placed.applyComponentsFromItemStack(drops.getFirst().getItem());
            assertEquals(INGOT, placed.shape());
        });
        with(server, (site, mold) -> {
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            List<ItemEntity> drops = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(mold.getBlockPos()));
            assertFalse(drops.getFirst().getItem().has(GTDataComponents.MOLD_SHAPE), "Uncarved molds stack");
        });
    }

    @Test
    void savesAndLoadsEverything(MinecraftServer server) {
        with(server, (site, mold) -> {
            mold.setShape(INGOT);
            mold.fill(MaterialCatalog.get().material("Tin"), UNIT, 1100);
            CompoundTag saved = mold.saveWithoutMetadata(site.level.registryAccess());
            MoldBlockEntity loaded = new MoldBlockEntity(mold.getBlockPos(), mold.getBlockState());
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(saved, loaded.saveWithoutMetadata(site.level.registryAccess()));
            assertEquals(INGOT, loaded.shape());
            assertEquals(1100, loaded.temperature());
        });
    }

    private static void with(MinecraftServer server, BiConsumer<TestSite, MoldBlockEntity> test) {
        TestSite.on(server, site -> test.accept(site, site.place(site.center(), "mold/ceramic", MoldBlockEntity.class)));
    }

    /** Four units at 1100 K. Tin melts at 505 K. */
    private static CrucibleBlockEntity crucibleWithTin(TestSite site, BlockPos pos) {
        CrucibleBlockEntity crucible = site.place(pos, "crucible/ceramic", CrucibleBlockEntity.class);
        crucible.process().setTemperature(1100);
        crucible.process().add(List.of(new MaterialAmount("Tin", 4 * UNIT)), 1100);
        return crucible;
    }

    private static ServerPlayer holding(TestSite site, DeferredItem<? extends MaterialToolItem> tool) {
        return TestPlayers.holding(site.level, tool.get().create(ToolMaterials.of("Bronze", "Wood")));
    }

    static void clickSquare(TestSite site, BlockPos pos, ServerPlayer player, int x, int z) {
        click(site, pos, player, (2 + (x + 0.5) * 2.4) / 16, (2 + (z + 0.5) * 2.4) / 16);
    }

    static void click(TestSite site, BlockPos pos, ServerPlayer player, double x, double z) {
        BlockHitResult top = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x, 3 / 16.0, z), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
    }

    private static ItemStack tin(String form) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("Tin"), 1);
    }
}
