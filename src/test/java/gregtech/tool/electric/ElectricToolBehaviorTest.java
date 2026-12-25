package gregtech.tool.electric;

import gregtech.TestPlayers;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.material.MaterialCatalog;
import gregtech.block.RockShape;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What electric tools do. Steel has a speed of 6, a quality of 2 and a durability of 512. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricToolBehaviorTest {
    private static final long CAPACITY = 1_000_000;

    @Test
    void levelsAndSpeeds(MinecraftServer server) {
        assertSpeed(3 * 6, "mining_drill_lv", Blocks.STONE);
        assertSpeed(6 * 6, "mining_drill_mv", Blocks.DIRT);
        assertSpeed(9 * 6, "mining_drill_hv", Blocks.IRON_BLOCK);
        assertSpeed(12 * 6, "jack_hammer_hv", Blocks.STONE);
        assertSpeed(0, "jack_hammer_hv", Blocks.DIRT);
        assertSpeed(2 * 2 * 6, "chainsaw_lv", Blocks.OAK_LOG);
        assertSpeed(4 * 6, "chainsaw_hv", Blocks.OAK_LEAVES);
        assertSpeed(3 * 6, "chainsaw_mv", Blocks.ICE);
        assertSpeed(2 * 6, "wrench_lv", Blocks.HOPPER);
        assertSpeed(4 * 6, "monkey_wrench_hv", Blocks.HOPPER);
        assertSpeed(6, "buzzsaw_lv", Blocks.IRON_BARS);
        assertSpeed(0, "buzzsaw_lv", Blocks.OAK_PLANKS);
        assertSpeed(6, "screwdriver_lv", Blocks.LADDER);
        assertSpeed(6 / 4F, "trimmer_lv", Blocks.OAK_LEAVES);
        for (ElectricToolType type : ElectricToolTypes.all()) assertSpeed(0, type.path(), Blocks.BEDROCK);
        // Steel is not good enough for obsidian, but the motor of a better drill helps.
        assertEquals(2, steelQuality());
        assertTrue(charged("mining_drill_mv").isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()));
        assertFalse(charged("mining_drill_lv").isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()));
    }

    private static int steelQuality() {
        return MaterialCatalog.get().material("Steel").toolQuality();
    }

    @Test
    void sparesOresAndBuildings(MinecraftServer server) {
        assertSpeed(12 * 6, "jack_hammer_hv", Blocks.IRON_ORE);
        for (Block ore : List.of(Blocks.IRON_ORE, Blocks.STONE_BRICKS, Blocks.GLASS)) assertSpeed(0, "jack_hammer_hv_no_ores", ore);
        for (Block rock : List.of(Blocks.STONE, Blocks.COBBLESTONE, Blocks.NETHERRACK, Blocks.SANDSTONE, Blocks.INFESTED_STONE)) assertSpeed(12 * 6, "jack_hammer_hv_no_ores", rock);
        Block marble = GTRocks.rocks().entrySet().stream().filter(rock -> rock.getKey().path().equals("marble")).findFirst().orElseThrow().getValue().get(RockShape.STONE).get();
        assertSpeed(12 * 6, "jack_hammer_hv_no_ores", marble);
        assertSpeed(12 * 6, "jack_hammer_hv_no_ores", GTRocks.rockOres().values().iterator().next().get());
    }

    @Test
    void miningCostsPowerAndCollects(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = mine(site, "mining_drill_lv", Blocks.STONE);
            assertEquals(1, player.getInventory().countItem(Items.COBBLESTONE));
            // 25 for each point of hardness, and stone has 1.5.
            assertEquals(CAPACITY - 38, stored(player));
            player = mine(site, "mining_drill_hv", Blocks.STONE);
            assertEquals(CAPACITY - 600, stored(player));
        });
    }

    @Test
    void onlyWearsNowAndThen(MinecraftServer server) {
        ElectricToolItem drill = GTElectricTools.get("mining_drill_lv");
        int worn = 0;
        for (int i = 0; i < 20_000; i++) {
            long wear = ToolWear.current(charged("mining_drill_lv").getCraftingRemainingItem());
            assertTrue(wear == 0 || wear == 100);
            if (wear > 0) worn++;
        }
        // Once in 40 times for a quality of 2.
        assertEquals(500, worn, 150);
        assertEquals(51_200, ToolWear.maximum(charged("mining_drill_lv")));
        assertEquals(4 * 51_200, ToolWear.maximum(charged("mining_drill_hv")));
        assertEquals(CAPACITY - 12_800, drill.stored(charged("mining_drill_hv").getCraftingRemainingItem()));
    }

    @Test
    void emptyOnesDoNothing(MinecraftServer server) {
        TestSite.on(server, site -> {
            ElectricToolItem wrench = GTElectricTools.get("wrench_lv");
            ItemStack empty = wrench.create(ToolMaterials.of("Steel", "Orange"), CAPACITY, 0);
            assertFalse(empty.isCorrectToolForDrops(Blocks.HOPPER.defaultBlockState()));
            assertEquals(0, empty.getDestroySpeed(Blocks.HOPPER.defaultBlockState()));
            site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            ServerPlayer player = TestPlayers.holding(site.level, empty);
            assertEquals(InteractionResult.PASS, useFirst(player, site.center(), Direction.EAST));

            Zombie zombie = new Zombie(EntityType.ZOMBIE, site.level);
            player.attack(zombie);
            assertEquals(zombie.getMaxHealth(), zombie.getHealth());
            player.setItemInHand(InteractionHand.MAIN_HAND, charged("wrench_lv"));
            player.attack(zombie);
            assertTrue(zombie.getHealth() < zombie.getMaxHealth());
            assertEquals(CAPACITY - 200, stored(player));
        });
    }

    @Test
    void takesPacketsButGivesNone(MinecraftServer server) {
        ElectricToolItem drill = GTElectricTools.get("mining_drill_mv");
        ItemStack tool = drill.create(ToolMaterials.of("Steel", "Red"), 1000, 0);
        EnergyType power = EnergyType.ELECTRICITY;
        assertEquals(0, drill.insert(tool, power, 32, 1, false));
        assertEquals(0, drill.insert(tool, power, 512, 1, false));
        assertEquals(0, drill.insert(tool, EnergyType.LIGHT, 128, 1, false));
        assertEquals(7, drill.insert(tool, power, 128, 100, true));
        assertEquals(0, drill.stored(tool));
        assertEquals(7, drill.insert(tool, power, 128, 100, false));
        assertEquals(1, drill.insert(tool, power, 128, 100, false));
        assertEquals(1024, drill.stored(tool));
        assertEquals(0, drill.insert(tool, power, 128, 100, false));
        assertEquals(0, drill.extract(tool, power, 128, 1, false));
        assertEquals(1000, drill.capacity(tool));
    }

    @Test
    void wrenchesTurnAndSwitch(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            ServerPlayer player = TestPlayers.holding(site.level, charged("wrench_lv"));
            assertEquals(InteractionResult.SUCCESS, useFirst(player, site.center(), Direction.EAST));
            assertEquals(Direction.EAST, site.level.getBlockState(site.center()).getValue(MachineBlock.FACING));
            assertEquals(CAPACITY - 100, stored(player));

            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            assertEquals(InteractionResult.PASS, useFirst(player, site.center(), Direction.EAST));
            player.setShiftKeyDown(true);
            assertEquals(InteractionResult.SUCCESS, useFirst(player, site.center(), Direction.EAST));
            assertTrue(player.getMainHandItem().is(GTElectricTools.get("monkey_wrench_lv")));
            assertEquals(CAPACITY - 100, stored(player));
            useFirst(player, site.center(), Direction.EAST);
            assertTrue(player.getMainHandItem().is(GTElectricTools.get("wrench_lv")));
            // Sneaking may mean something to a brewing stand. A chest would be turned, as in the original.
            site.level.setBlockAndUpdate(site.center(), Blocks.BREWING_STAND.defaultBlockState());
            assertEquals(InteractionResult.PASS, useFirst(player, site.center(), Direction.EAST));
        });
    }

    @Test
    void drillsTapMaples(MinecraftServer server) {
        TestSite.on(server, site -> {
            var maple = GTTrees.all().stream().filter(tree -> tree.type().name().equalsIgnoreCase("maple")).findFirst().orElseThrow();
            site.level.setBlockAndUpdate(site.center(), maple.log().get().defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, charged("hand_drill_lv"));
            assertEquals(InteractionResult.SUCCESS, useFirst(player, site.center(), Direction.NORTH));
            assertTrue(site.level.getBlockState(site.center()).is(GTTrees.MAPLE_SAP_HOLE));
            assertEquals(CAPACITY - 10, stored(player));
        });
    }

    @Test
    void chainsawsFellShearAndMassacre(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (int i = 0; i < 4; i++) site.level.setBlockAndUpdate(site.center().above(i), Blocks.OAK_LOG.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, charged("chainsaw_lv"));
            assertEquals(4, site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center())).size());
            assertTrue(site.level.getBlockState(site.center().above(3)).isAir());
            assertEquals(CAPACITY - 406, stored(player));

            for (Block whole : List.of(Blocks.OAK_LEAVES, Blocks.PACKED_ICE)) {
                site.level.setBlockAndUpdate(site.center(), whole.defaultBlockState());
                var dropped = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
                assertTrue(dropped.size() == 1 && dropped.getFirst().getItem().is(whole.asItem()), whole.toString());
            }
            Creeper creeper = new Creeper(EntityType.CREEPER, site.level);
            creeper.invulnerableTime = 18;
            charged("chainsaw_lv").getItem().hurtEnemy(charged("chainsaw_lv"), creeper, player);
            assertEquals(6, creeper.invulnerableTime);
        });
    }

    @Test
    void jackhammersCrush(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer hammer = TestPlayers.holding(site.level, GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Steel", "Wood")));
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            Item expected = site.itemsDroppedBy(() -> hammer.gameMode.destroyBlock(site.center())).getFirst().getItem().getItem();
            ServerPlayer player = TestPlayers.holding(site.level, charged("jack_hammer_hv"));
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            assertTrue(site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center())).getFirst().getItem().is(expected));
            // 200 for each point of hardness, and 200 for crushing it.
            assertEquals(CAPACITY - 500, stored(player));
        });
    }

    @Test
    void trimmersAndBranchCuttersTakeSaplings(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(1, mine(site, "trimmer_lv", Blocks.BIRCH_LEAVES).getInventory().countItem(Items.BIRCH_SAPLING));
            var maple = GTTrees.all().stream().filter(tree -> tree.type().name().equalsIgnoreCase("maple")).findFirst().orElseThrow();
            assertEquals(1, mine(site, "trimmer_lv", maple.leaves().get()).getInventory().countItem(maple.sapling().asItem()));
            assertEquals(1, mine(site, "trimmer_lv", Blocks.VINE).getInventory().countItem(Items.VINE));

            ServerPlayer player = TestPlayers.holding(site.level, GTElectricTools.BRANCH_CUTTER.get().create(ToolMaterials.of("Steel", "Steel")));
            site.level.setBlockAndUpdate(site.center(), Blocks.SPRUCE_LEAVES.defaultBlockState());
            player.gameMode.destroyBlock(site.center());
            assertEquals(1, player.getInventory().countItem(Items.SPRUCE_SAPLING));
            assertEquals(51_200 / 4, ToolWear.maximum(player.getMainHandItem()));
        });
    }

    @Test
    void putsDownWhatIsInTheInventory(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.GRASS_BLOCK.defaultBlockState());
            BlockPos above = site.center().above();
            place(site, "mining_drill_lv", new ItemStack(Items.TORCH, 2));
            assertTrue(site.level.getBlockState(above).is(Blocks.TORCH));
            site.level.removeBlock(above, false);
            place(site, "chainsaw_lv", new ItemStack(Items.OAK_SAPLING, 2));
            assertTrue(site.level.getBlockState(above).is(Blocks.OAK_SAPLING));
            site.level.removeBlock(above, false);
            place(site, "buzzsaw_lv", new ItemStack(Items.CRAFTING_TABLE, 2));
            assertTrue(site.level.getBlockState(above).is(Blocks.CRAFTING_TABLE));
            site.level.removeBlock(above, false);

            // No torch goes where lava is near, and no ore plugs the leak.
            site.level.setBlock(above.above(), Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
            place(site, "jack_hammer_hv", new ItemStack(Items.COBBLESTONE, 2), new ItemStack(Items.IRON_ORE), new ItemStack(Items.OBSIDIAN));
            assertTrue(site.level.getBlockState(above).is(Blocks.COBBLESTONE));
        });
    }

    private static void place(TestSite site, String tool, ItemStack... carried) {
        ServerPlayer player = TestPlayers.holding(site.level, charged(tool));
        for (int i = 0; i < carried.length; i++) player.getInventory().setItem(10 + i, carried[i]);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()).add(0, 0.5, 0), Direction.UP, site.center(), false);
        assertEquals(InteractionResult.SUCCESS, player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)), tool);
        assertEquals(1, player.getInventory().getItem(10).getCount());
        assertTrue(player.getMainHandItem().is(GTElectricTools.get(tool)));
    }

    private static InteractionResult useFirst(ServerPlayer player, BlockPos pos, Direction side) {
        Vec3 middle = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5));
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(middle, side, pos, false));
        return player.getMainHandItem().onItemUseFirst(context);
    }

    private static ServerPlayer mine(TestSite site, String tool, Block block) {
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, charged(tool));
        player.gameMode.destroyBlock(site.center());
        return player;
    }

    private static long stored(ServerPlayer player) {
        return ((ElectricToolItem) player.getMainHandItem().getItem()).stored(player.getMainHandItem());
    }

    private static void assertSpeed(float expected, String tool, Block block) {
        assertEquals(expected, charged(tool).getDestroySpeed(block.defaultBlockState()), block + " with " + tool);
    }

    private static ItemStack charged(String tool) {
        ElectricToolItem item = GTElectricTools.get(tool);
        return item.create(ToolMaterials.of("Steel", item.type().housing()), CAPACITY, CAPACITY);
    }
}
