package gregtech.block.litter;

import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class LitterTest {
    private static final BlockPos POS = new BlockPos(8, 101, 8);

    private static ServerLevel ground(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (BlockPos pos : BlockPos.betweenClosed(POS.offset(-2, -1, -2), POS.offset(2, 2, 2))) {
            level.setBlock(pos, (pos.getY() < POS.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return level;
    }

    private static ItemStack part(String form, String material, int count) {
        ItemStack stack = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        assertFalse(stack.isEmpty(), form + material);
        return stack;
    }

    private static List<ItemStack> drops(ServerLevel level, ItemStack tool) {
        return Block.getDrops(level.getBlockState(POS), level, POS, level.getBlockEntity(POS), null, tool);
    }

    private static void click(ServerLevel level, ServerPlayer player) {
        level.getBlockState(POS).useWithoutItem(level, player, hit(POS));
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    private static boolean clickGroundWith(ServerPlayer player) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, POS.below(), hit(POS.below()))).isCanceled();
    }

    @Test
    void aClickPicksARockUp(MinecraftServer server) {
        ServerLevel level = ground(server);
        for (ItemStack rock : List.of(ItemStack.EMPTY, new ItemStack(Items.FLINT), part("oreRaw", "Copper", 1))) {
            GTPlacedRocks.generateRock(level, POS, rock);
            ServerPlayer player = TestPlayers.holding(level, ItemStack.EMPTY);
            click(level, player);
            assertTrue(level.isEmptyBlock(POS));
            ItemStack expected = rock.isEmpty() ? part("rockGt", "Stone", 1) : rock;
            assertTrue(ItemStack.matches(expected, player.getMainHandItem()), player.getMainHandItem().toString());
        }
    }

    @Test
    void fortuneGivesMoreOfNaturesRocksOnly(MinecraftServer server) {
        ServerLevel level = ground(server);
        ItemStack fortune = new ItemStack(Items.DIAMOND_PICKAXE);
        fortune.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        ItemStack rock = part("rockGt", "Coal", 1);
        GTPlacedRocks.generateRock(level, POS, rock);
        Set<Integer> counts = new HashSet<>();
        for (int i = 0; i < 200; i++) counts.add(drops(level, fortune).getFirst().getCount());
        assertEquals(Set.of(1, 2, 3, 4), counts);
        assertEquals(1, drops(level, ItemStack.EMPTY).getFirst().getCount());

        level.setBlockAndUpdate(POS, GTPlacedRocks.PLACED_ROCK.get().defaultBlockState());
        ((RockBlockEntity) level.getBlockEntity(POS)).setRock(rock.copyWithCount(17));
        for (int i = 0; i < 20; i++) assertTrue(ItemStack.matches(rock.copyWithCount(17), drops(level, fortune).getFirst()));
    }

    @Test
    void aMagnifyingGlassTellsWhatItIs(MinecraftServer server) {
        ServerLevel level = ground(server);
        List<String> messages = new ArrayList<>();
        ItemStack glass = GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Steel", "Steel"));
        ServerPlayer player = TestPlayers.holding(level, glass, messages::add);
        for (ItemStack rock : List.of(ItemStack.EMPTY, part("oreRaw", "Copper", 1), part("rockGt", "Basalt", 1), part("rockGt", "MeteoricIron", 1))) {
            GTPlacedRocks.generateRock(level, POS, rock);
            glass.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(POS)));
            assertTrue(level.getBlockState(POS).is(GTPlacedRocks.ROCK.get()));
        }
        assertEquals(4, messages.size(), messages.toString());
        assertTrue(messages.get(1).contains("Copper") && messages.get(2).contains("Basalt"), messages.toString());
        assertEquals(4, new HashSet<>(messages).size(), messages.toString());

        player.setShiftKeyDown(true);
        glass.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(POS)));
        assertTrue(level.isEmptyBlock(POS));
        assertEquals(1, player.getInventory().countItem(part("rockGt", "MeteoricIron", 1).getItem()));
    }

    @Test
    void sneakingPutsThingsDown(MinecraftServer server) {
        ServerLevel level = ground(server);
        for (ItemStack stack : List.of(new ItemStack(Items.FLINT, 3), part("oreRaw", "Tin", 3), part("rockGt", "Tin", 3), new ItemStack(Items.STICK, 3),
                part("stick", "Spruce", 3))) {
            ServerPlayer player = TestPlayers.holding(level, stack.copy());
            assertFalse(clickGroundWith(player), "Only when sneaking");
            player.setShiftKeyDown(true);
            assertTrue(clickGroundWith(player), stack.toString());
            assertEquals(2, player.getMainHandItem().getCount());
            assertFalse(level.isEmptyBlock(POS));
            // A stick forgets what wood it was, as in the original.
            ItemStack expected = part("stick", "Wood", 1);
            boolean isStick = level.getBlockState(POS).is(GTPlacedRocks.PLACED_STICK.get());
            assertTrue(ItemStack.matches(isStick ? expected : stack.copyWithCount(1), drops(level, ItemStack.EMPTY).getFirst()));
            level.removeBlock(POS, false);
        }
        for (ItemStack stack : List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COBBLESTONE), part("stick", "Steel", 1), part("stick", "WoodTreated", 1))) {
            ServerPlayer player = TestPlayers.holding(level, stack);
            player.setShiftKeyDown(true);
            assertFalse(clickGroundWith(player), stack.toString());
            assertTrue(level.isEmptyBlock(POS));
        }
    }

    @Test
    void itPopsOffWithoutGroundOrInWater(MinecraftServer server) {
        ServerLevel level = ground(server);
        TestLevels.loadEntities(level, POS);
        BlockState water = Blocks.WATER.defaultBlockState();
        for (Runnable change : List.<Runnable>of(() -> level.removeBlock(POS.below(), false), () -> level.setBlockAndUpdate(POS.east(), water),
                () -> level.setBlockAndUpdate(POS.above(), water))) {
            ground(server);
            GTPlacedRocks.generateRock(level, POS, part("oreRaw", "Tin", 1));
            change.run();
            assertFalse(level.getBlockState(POS).is(GTPlacedRocks.ROCK.get()));
            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(2));
            assertEquals(1, items.size());
            assertTrue(ItemStack.matches(part("oreRaw", "Tin", 1), items.getFirst().getItem()));
            items.getFirst().discard();
        }
        ground(server);
    }

    @Test
    void rocksSettleInsteadOfVanishing(MinecraftServer server) {
        ServerLevel level = ground(server);
        ItemStack rocks = part("rockGt", "Tin", 20);
        ItemEntity lying = new ItemEntity(level, POS.getX() + 0.5, POS.getY(), POS.getZ() + 0.5, rocks.copy());
        NeoForge.EVENT_BUS.post(new ItemExpireEvent(lying));
        assertTrue(lying.isRemoved());
        assertTrue(level.getBlockState(POS).is(GTPlacedRocks.PLACED_ROCK.get()));
        ServerPlayer player = TestPlayers.holding(level, ItemStack.EMPTY);
        click(level, player);
        assertTrue(ItemStack.matches(rocks, player.getMainHandItem()));

        ItemEntity other = new ItemEntity(level, POS.getX() + 0.5, POS.getY(), POS.getZ() + 0.5, new ItemStack(Items.IRON_INGOT));
        NeoForge.EVENT_BUS.post(new ItemExpireEvent(other));
        assertFalse(other.isRemoved());
        assertTrue(level.isEmptyBlock(POS));
    }

    @Test
    void rocksKeepWhatTheyAreWhenSaved(MinecraftServer server) {
        ServerLevel level = ground(server);
        GTPlacedRocks.generateRock(level, POS, part("oreRaw", "Tin", 1));
        var tag = level.getBlockEntity(POS).saveWithFullMetadata(level.registryAccess());
        var loaded = (RockBlockEntity) BlockEntity.loadStatic(POS, level.getBlockState(POS), tag, level.registryAccess());
        assertTrue(ItemStack.matches(part("oreRaw", "Tin", 1), loaded.rock()));
        level.removeBlock(POS, false);
    }

    @Test
    void sticksAreOfTheWoodThatGrowsThere() {
        RandomSource random = RandomSource.create(1);
        for (String[] expected : new String[][] {{"cold taiga", "Spruce"}, {"roofed forest", "DarkOak"}, {"jungle", "Junglewood"}, {"plains", "Wood"},
                {"desert", "WoodDead"}, {"swampland", "WoodMossy"}, {"ice plains", "WoodFrozen"}}) {
            int typical = 0;
            for (int i = 0; i < 160; i++) if (StickBlock.stick(Set.of(expected[0]), random, 1).is(part("stick", expected[1], 1).getItem())) typical++;
            boolean isOnly = expected[1].startsWith("Wood") && expected[1].length() > 4;
            assertTrue(isOnly ? typical == 160 : typical > 110 && typical < 150, expected[0] + " has " + typical);
        }
    }

    @Test
    void shapesFitIntoTheBlock() {
        for (BlockPos pos : BlockPos.betweenClosed(-9, 60, -9, 9, 70, 9)) {
            for (LitterShape shape : List.of(LitterShape.ofRock(pos), LitterShape.ofStick(pos))) {
                assertTrue(shape.minX() >= 0 && shape.minZ() >= 0 && shape.maxX() <= 16 && shape.maxZ() <= 16, shape.toString());
                assertTrue(shape.maxX() - shape.minX() >= 2 && shape.maxZ() - shape.minZ() >= 2 && shape.maxY() >= 1 && shape.maxY() <= 4, shape.toString());
            }
        }
    }
}
