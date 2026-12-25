package gregtech.tool;

import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.GTWires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the tools do apart from their recipes. Steel has a speed of 6, a quality of 2 and a durability of 512. */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolBehaviorTest {
    private static final float STEEL_SPEED = 6;

    /** Every tool mines something of its own. An empty or missing block tag would make it useless. */
    @Test
    void everyToolMinesItsBlocks(MinecraftServer server) {
        Map<DeferredItem<? extends MaterialToolItem>, Block> blocks = Map.ofEntries(
                Map.entry(GTTools.SWORD, Blocks.COBWEB), Map.entry(GTTools.PICKAXE, Blocks.IRON_ORE),
                Map.entry(GTTools.SHOVEL, Blocks.DIRT), Map.entry(GTTools.AXE, Blocks.CRAFTING_TABLE),
                Map.entry(GTTools.HOE, Blocks.PUMPKIN), Map.entry(GTTools.SAW, Blocks.ICE),
                Map.entry(GTTools.HARD_HAMMER, Blocks.STONE), Map.entry(GTTools.WRENCH, Blocks.HOPPER),
                Map.entry(GTTools.FILE, Blocks.IRON_BARS), Map.entry(GTTools.SCREWDRIVER, Blocks.LADDER),
                Map.entry(GTTools.CROWBAR, Blocks.RAIL), Map.entry(GTTools.KNIFE, Blocks.COBWEB), Map.entry(GTTools.CHISEL, Blocks.STONE_BRICKS),
                Map.entry(GTTools.MONKEY_WRENCH, Blocks.HOPPER), Map.entry(GTTools.SOFT_HAMMER, Blocks.REDSTONE_LAMP),
                Map.entry(GTTools.PLUNGER, Blocks.DRAGON_EGG), Map.entry(GTTools.PINCERS, Blocks.DRAGON_EGG), Map.entry(GTTools.SCISSORS, Blocks.WHITE_WOOL),
                Map.entry(GTTools.WIRE_CUTTER, GTWires.wires().findFirst().orElseThrow().get()));
        blocks.forEach((tool, block) -> {
            assertTrue(steel(tool).isCorrectToolForDrops(block.defaultBlockState()), tool.getId().toString());
            assertFalse(steel(tool).isCorrectToolForDrops(Blocks.BEDROCK.defaultBlockState()), tool.getId().toString());
        });
        // Nothing in the original needs a hand drill. Rolling pins only shape clay, bending cylinders pipes, and
        // magnifying glasses only look.
        assertEquals(GTTools.all().size() - 4, blocks.size());
    }

    @Test
    void someBlocksAreFasterOrSlower(MinecraftServer server) {
        assertSpeed(3 * STEEL_SPEED, GTTools.FILE, Blocks.IRON_BARS);
        assertSpeed(2 * STEEL_SPEED, GTTools.SAW, Blocks.OAK_PLANKS);
        assertSpeed(STEEL_SPEED / 2, GTTools.SAW, Blocks.OAK_LOG);
        assertSpeed(STEEL_SPEED / 4, GTTools.SAW, Blocks.PUMPKIN);
        assertSpeed(2 * STEEL_SPEED, GTTools.AXE, Blocks.OAK_LOG);
        assertSpeed(STEEL_SPEED, GTTools.AXE, Blocks.OAK_PLANKS);
        assertSpeed(0, GTTools.SCREWDRIVER, Blocks.STONE);
    }

    @Test
    void differentToolsWearDifferentlyInTheGrid(MinecraftServer server) {
        Map.of(GTTools.HARD_HAMMER, 400L, GTTools.WRENCH, 800L, GTTools.FILE, 400L, GTTools.SAW, 100L,
                GTTools.SCREWDRIVER, 400L, GTTools.CHISEL, 400L, GTTools.HAND_DRILL, 100L, GTTools.KNIFE, 100L, GTTools.WIRE_CUTTER, 400L).forEach(
                (tool, wear) -> assertEquals(wear, ToolWear.current(steel(tool).getCraftingRemainingItem()), tool.getId().toString()));
    }

    @Test
    void sawsCutLeavesAndIceInOnePiece(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertMines(site, GTTools.SAW, Blocks.OAK_LEAVES, Items.OAK_LEAVES);
            assertMines(site, GTTools.SAW, Blocks.BOOKSHELF, Items.BOOKSHELF);
            site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            assertMines(site, GTTools.SAW, Blocks.ICE, Items.ICE);
        });
        // The water that the ice leaves behind is removed in the next tick.
        assertTrue(server.submit(() -> TestLevels.overworld(server).getBlockState(new BlockPos(8, 200, 8)).isAir()).join());
    }

    @Test
    void chiselsAndBladesChangeWhatDrops(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertMines(site, GTTools.CHISEL, Blocks.STONE, Items.CHISELED_STONE_BRICKS);
            assertMines(site, GTTools.CHISEL, Blocks.STONE_BRICKS, Items.CRACKED_STONE_BRICKS);
            assertMines(site, GTTools.CHISEL, Blocks.CRACKED_STONE_BRICKS, Items.COBBLESTONE);
            assertMines(site, GTTools.KNIFE, Blocks.VINE, Items.VINE);
        });
    }

    @Test
    void axesFellWholeTrunksUnlessThePlayerSneaks(MinecraftServer server) {
        TestSite.on(server, site -> {
            growTrunk(site);
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.AXE));
            assertEquals(4, site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center())).size());
            assertTrue(site.level.getBlockState(site.center().above(3)).isAir());
            // A log has a hardness of 2, so the first costs 100 and the others 101, 102 and 103.
            assertEquals(406, ToolWear.current(player.getMainHandItem()));

            growTrunk(site);
            player.setShiftKeyDown(true);
            player.gameMode.destroyBlock(site.center());
            assertTrue(site.level.getBlockState(site.center().above()).is(Blocks.OAK_LOG));
        });
    }

    @Test
    void higherTrunksTakeLonger(MinecraftServer server) {
        TestSite.on(server, site -> {
            growTrunk(site);
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.AXE));
            PlayerEvent.BreakSpeed event = new PlayerEvent.BreakSpeed(player, Blocks.OAK_LOG.defaultBlockState(), 12, site.center());
            NeoForge.EVENT_BUS.post(event);
            assertEquals(12 / (1 + 1.1F + 1.2F + 1.3F), event.getNewSpeed(), 1e-4);
        });
    }

    @Test
    void shovelsAndHoesChangeTheGround(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertUse(site, GTTools.SHOVEL, GTBuildingBlocks.PATH.get(), 50);
            assertUse(site, GTTools.HOE, Blocks.FARMLAND, 100);
            assertUse(site, GTTools.PICKAXE, Blocks.GRASS_BLOCK, 0);
        });
    }

    @Test
    void pickaxesIgnoreArmor(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertTrue(damageToArmoredZombie(site, GTTools.PICKAXE) > damageToArmoredZombie(site, GTTools.SWORD));
            // 1 of the hand, 3 of the pickaxe and 2 of steel.
            assertEquals(6, damageToArmoredZombie(site, GTTools.PICKAXE), 1e-4);
        });
    }

    @Test
    void autoCollectingMaterialsWorkOnEveryTool(MinecraftServer server) {
        Material collecting = MaterialCatalog.get().materials().stream()
                .filter(material -> material.hasTag(MaterialTags.AUTO_COLLECTING)).findFirst().orElseThrow();
        Material wood = MaterialCatalog.get().material("Wood");
        MaterialToolItem pickaxe = GTTools.PICKAXE.get();
        assertFalse(pickaxe.collectsDrops(steel(GTTools.PICKAXE)));
        assertTrue(pickaxe.collectsDrops(pickaxe.create(new ToolMaterials(collecting, wood))));
        assertTrue(pickaxe.collectsDrops(pickaxe.create(new ToolMaterials(wood, collecting))));
    }

    @Test
    void handDrillsHaveAQuarterOfTheDurability(MinecraftServer server) {
        assertEquals(51_200 / 4, ToolWear.maximum(steel(GTTools.HAND_DRILL)));
    }

    private static float damageToArmoredZombie(TestSite site, DeferredItem<? extends MaterialToolItem> tool) {
        Zombie zombie = new Zombie(EntityType.ZOMBIE, site.level);
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(20);
        ServerPlayer player = TestPlayers.holding(site.level, steel(tool));
        float damage = 1 + tool.get().properties().attackDamage() + 2;
        zombie.hurt(site.level.damageSources().playerAttack(player), damage);
        return zombie.getMaxHealth() - zombie.getHealth();
    }

    private static void growTrunk(TestSite site) {
        for (int i = 0; i < 4; i++) site.level.setBlockAndUpdate(site.center().above(i), Blocks.OAK_LOG.defaultBlockState());
    }

    private static void assertUse(TestSite site, DeferredItem<? extends MaterialToolItem> tool, Block result, long wear) {
        site.level.setBlockAndUpdate(site.center(), Blocks.GRASS_BLOCK.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, steel(tool));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        assertTrue(site.level.getBlockState(site.center()).is(result), tool.getId().toString());
        assertEquals(wear, ToolWear.current(player.getMainHandItem()));
    }

    /** All of these tools put the drops into the inventory. */
    private static void assertMines(TestSite site, DeferredItem<? extends MaterialToolItem> tool, Block block, Item drop) {
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, steel(tool));
        player.gameMode.destroyBlock(site.center());
        assertEquals(1, player.getInventory().countItem(drop), block + " with " + tool.getId());
    }

    private static void assertSpeed(float expected, DeferredItem<? extends MaterialToolItem> tool, Block block) {
        assertEquals(expected, steel(tool).getDestroySpeed(block.defaultBlockState()), block + " with " + tool.getId());
    }

    private static ItemStack steel(DeferredItem<? extends MaterialToolItem> tool) {
        return tool.get().create(ToolMaterials.of("Steel", "Wood"));
    }
}
