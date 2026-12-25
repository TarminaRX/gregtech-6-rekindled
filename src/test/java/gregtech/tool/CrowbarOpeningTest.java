package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTStorageBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Breaking crates and storage blocks with a crowbar. */
@ExtendWith(EphemeralTestServerProvider.class)
class CrowbarOpeningTest {
    private static final Material COPPER = MaterialCatalog.get().material("Copper");

    /** Everything a player has and what lies around after breaking a block, but the tool. */
    private static Map<Item, Integer> breakBlock(TestSite site, Block block, ItemStack tool) {
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, tool);
        Map<Item, Integer> all = new HashMap<>();
        // What goes into the inventory is never seen in the world.
        site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center())).forEach(item -> all.merge(item.getItem().getItem(), item.getItem().getCount(), Integer::sum));
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && !(stack.getItem() instanceof MaterialToolItem)) all.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return all;
    }

    private static ItemStack crowbar() {
        return GTTools.CROWBAR.get().create(ToolMaterials.of("Steel", "Steel"));
    }

    private static Item item(String form, Material material) {
        return MaterialItemLookup.stack(form, material, 1).getItem();
    }

    private static Block storage(String form, Material material) {
        MaterialForm found = MaterialCatalog.get().form(form);
        return GTStorageBlocks.find(found, material).orElseThrow().get();
    }

    @Test
    void opensCratesAndKeepsThem(MinecraftServer server) {
        TestSite.on(server, site -> {
            Item crate = GTStorageBlocks.EMPTY_CRATE.asItem();
            assertEquals(Map.of(item("ingot", COPPER), 16, crate, 1), breakBlock(site, storage("crateGtIngot", COPPER), crowbar()));
            assertEquals(Map.of(item("ingot", COPPER), 64, crate, 1), breakBlock(site, storage("crateGt64Ingot", COPPER), crowbar()));
            assertEquals(Map.of(item("dust", COPPER), 16, crate, 1), breakBlock(site, storage("crateGtDust", COPPER), crowbar()));
            // Other tools take them as they are.
            Block block = storage("crateGtIngot", COPPER);
            assertEquals(Map.of(block.asItem(), 1), breakBlock(site, block, GTTools.AXE.get().create(ToolMaterials.of("Steel", "Wood"))));
        });
    }

    @Test
    void takesStorageBlocksApart(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(Map.of(item("ingot", COPPER), 9), breakBlock(site, storage("blockIngot", COPPER), crowbar()));
            assertEquals(Map.of(item("plate", COPPER), 9), breakBlock(site, storage("blockPlate", COPPER), crowbar()));
            assertEquals(Map.of(Items.IRON_INGOT, 9), breakBlock(site, Blocks.IRON_BLOCK, crowbar()));
            assertEquals(Map.of(Items.REDSTONE, 9), breakBlock(site, Blocks.REDSTONE_BLOCK, crowbar()));
        });
    }

    /** Every storage block and crate, compared with what an unboxinator makes of it. */
    @Test
    void allOfThemCanBeBroken(MinecraftServer server) {
        ItemStack crowbar = GTTools.CROWBAR.get().create(ToolMaterials.of("Infinity", "Infinity"));
        long blocks = GTStorageBlocks.stream().filter(block -> !crowbar.isCorrectToolForDrops(block.get().defaultBlockState())).count();
        assertEquals(0, blocks);
    }

    @Test
    void turnsRails(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            site.level.setBlockAndUpdate(site.center(), Blocks.RAIL.defaultBlockState());
            RailShape before = site.level.getBlockState(site.center()).getValue(RailBlock.SHAPE);
            for (int i = 1; i <= RailShape.values().length; i++) {
                turn(site);
                RailShape expected = RailShape.values()[(before.ordinal() + i) % RailShape.values().length];
                assertEquals(expected, site.level.getBlockState(site.center()).getValue(RailBlock.SHAPE));
            }
            site.level.setBlockAndUpdate(site.center(), Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.POWERED, false));
            for (int i = 0; i < 6; i++) turn(site);
            assertEquals(RailShape.NORTH_SOUTH, site.level.getBlockState(site.center()).getValue(PoweredRailBlock.SHAPE));
        });
    }

    private static void turn(TestSite site) {
        ItemStack crowbar = crowbar();
        ServerPlayer player = TestPlayers.holding(site.level, crowbar);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
        player.gameMode.useItemOn(player, site.level, crowbar, InteractionHand.MAIN_HAND, hit);
        assertTrue(ToolWear.current(crowbar) == 20, "Costs a fifth of its usual use");
    }
}
