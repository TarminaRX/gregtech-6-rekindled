package gregtech.block.plant;

import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTBushes;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class BerryBushTest {
    private static final BlockPos POS = new BlockPos(8, 101, 8);
    /** Stands in for berries, which are registered elsewhere. */
    private static final Item BERRY = Items.STRING;

    private static ServerLevel ground(MinecraftServer server, Block ground) {
        ServerLevel level = TestLevels.overworld(server);
        for (BlockPos pos : BlockPos.betweenClosed(POS.offset(-2, -1, -2), POS.offset(2, 4, 2))) {
            level.setBlock(pos, (pos.getY() < POS.getY() ? ground : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return level;
    }

    private static BerryBushBlockEntity bush(ServerLevel level, BlockPos pos) {
        return (BerryBushBlockEntity) level.getBlockEntity(pos);
    }

    private static BerryBushBlockEntity place(ServerLevel level, BlockPos pos, BushPart part, int stage) {
        level.setBlockAndUpdate(pos, GTBushes.BUSH.get().defaultBlockState().setValue(BerryBushBlock.PART, part).setValue(BerryBushBlock.STAGE, stage));
        bush(level, pos).setBerry(BERRY);
        return bush(level, pos);
    }

    /** Lets a bush live for a while. */
    private static void live(ServerLevel level, BlockPos pos, int periods) {
        ServerLevelData data = (ServerLevelData) level.getLevelData();
        long before = data.getGameTime();
        for (int period = 1; period <= periods; period++) {
            for (int phase : new int[] {64, 128}) {
                data.setGameTime(period * 128L - 128 + phase);
                if (level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush) bush.tick(level);
            }
        }
        data.setGameTime(before);
    }

    private static boolean put(ServerLevel level, ServerPlayer player, BlockPos clicked, Direction side) {
        ItemStack stack = player.getMainHandItem();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), side, clicked, false);
        return ((BlockItem) stack.getItem()).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit)).consumesAction();
    }

    @Test
    void bearsAfterThreeStagesAndIsPickedByHand(MinecraftServer server) {
        ServerLevel level = ground(server, Blocks.GRASS_BLOCK);
        place(level, POS, BushPart.MIDDLE, 0);
        ServerPlayer player = TestPlayers.holding(level, ItemStack.EMPTY);
        for (int stage = 0; stage < Berry.RIPE; stage++) {
            assertEquals(stage, level.getBlockState(POS).getValue(BerryBushBlock.STAGE));
            click(level, player);
            assertTrue(player.getInventory().isEmpty(), "unripe");
            live(level, POS, BerryBushBlockEntity.GROWTH_PER_STAGE - 1);
            assertEquals(stage, level.getBlockState(POS).getValue(BerryBushBlock.STAGE));
            live(level, POS, 1);
        }
        assertEquals(Berry.RIPE, level.getBlockState(POS).getValue(BerryBushBlock.STAGE));
        live(level, POS, BerryBushBlockEntity.GROWTH_PER_STAGE);
        assertEquals(Berry.RIPE, level.getBlockState(POS).getValue(BerryBushBlock.STAGE));

        Set<Integer> counts = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            place(level, POS, BushPart.MIDDLE, Berry.RIPE);
            player.getInventory().clearContent();
            click(level, player);
            assertEquals(0, level.getBlockState(POS).getValue(BerryBushBlock.STAGE));
            counts.add(player.getInventory().countItem(BERRY));
            click(level, player);
            assertTrue(player.getInventory().countItem(BERRY) <= 2, "picked twice");
        }
        assertEquals(Set.of(1, 2), counts);
    }

    private static void click(ServerLevel level, ServerPlayer player) {
        level.getBlockState(POS).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(POS), Direction.UP, POS, false));
    }

    @Test
    void aFullInventoryLosesNothing(MinecraftServer server) {
        ServerLevel level = ground(server, Blocks.GRASS_BLOCK);
        TestLevels.loadEntities(level, POS);
        place(level, POS, BushPart.MIDDLE, Berry.RIPE);
        ServerPlayer player = TestPlayers.holding(level, new ItemStack(Items.STONE, 64));
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) player.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
        click(level, player);
        AABB around = new AABB(POS).inflate(3);
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, around);
        int count = dropped.stream().filter(entity -> entity.getItem().is(BERRY)).mapToInt(entity -> entity.getItem().getCount()).sum();
        dropped.forEach(ItemEntity::discard);
        assertTrue(count == 1 || count == 2, count + " berries");
    }

    @Test
    void needsSoilToGrow(MinecraftServer server) {
        for (Block ground : List.of(Blocks.STONE, Blocks.DIRT, Blocks.PODZOL, GTBushes.PLANT_POT.get())) {
            ServerLevel level = ground(server, ground);
            BerryBushBlockEntity bush = place(level, POS, BushPart.MIDDLE, 0);
            live(level, POS, 10);
            assertEquals(ground == Blocks.STONE ? 0 : 10, bush.growth(), ground.toString());
            assertEquals(ground != Blocks.STONE, put(level, TestPlayers.holding(level, new ItemStack(GTBushes.BUSH.get())), POS.below().west(), Direction.UP));
        }
    }

    @Test
    void aBushAttachedToTheMiddleTakesItsBerries(MinecraftServer server) {
        ServerLevel level = ground(server, Blocks.GRASS_BLOCK);
        place(level, POS, BushPart.MIDDLE, 0);
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            BlockPos next = POS.relative(side);
            level.setBlockAndUpdate(next.below(), side == Direction.UP ? GTBushes.BUSH.get().defaultBlockState() : Blocks.AIR.defaultBlockState());
            if (side == Direction.UP) bush(level, POS).setBerry(BERRY);
            ServerPlayer player = TestPlayers.holding(level, new ItemStack(GTBushes.BUSH.get()));
            assertTrue(put(level, player, POS, side), side.toString());
            assertTrue(player.getMainHandItem().isEmpty());
            assertEquals(side.getOpposite(), level.getBlockState(next).getValue(BerryBushBlock.PART).side());
            live(level, POS, 1);
            live(level, next, 5);
            assertEquals(BERRY, bush(level, next).berry());
            assertEquals(5, bush(level, next).growth());
        }
        // Another kind only fits on soil, and so does anything that hangs on twigs.
        level.setBlockAndUpdate(POS.east(), Blocks.AIR.defaultBlockState());
        assertFalse(put(level, TestPlayers.holding(level, GTBushes.bushWith(Items.APPLE)), POS, Direction.EAST));
        assertTrue(put(level, TestPlayers.holding(level, GTBushes.bushWith(BERRY)), POS, Direction.EAST));
        level.setBlockAndUpdate(POS.east(2).below(), Blocks.AIR.defaultBlockState());
        assertFalse(put(level, TestPlayers.holding(level, GTBushes.bushWith(BERRY)), POS.east(), Direction.EAST));
    }

    @Test
    void twigsFallWithTheMiddle(MinecraftServer server) {
        ServerLevel level = ground(server, Blocks.GRASS_BLOCK);
        TestLevels.loadEntities(level, POS);
        place(level, POS, BushPart.MIDDLE, 0);
        place(level, POS.above(), BushPart.DOWN, 2);
        live(level, POS.above(), 1);
        assertTrue(level.getBlockState(POS.above()).is(GTBushes.BUSH.get()));
        level.removeBlock(POS, false);
        live(level, POS.above(), 1);
        assertTrue(level.isEmptyBlock(POS.above()));
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(3));
        assertEquals(1, dropped.size());
        assertTrue(ItemStack.matches(GTBushes.bushWith(BERRY), dropped.getFirst().getItem()), dropped.toString());
        dropped.forEach(ItemEntity::discard);
    }

    @Test
    void remembersItsBerry(MinecraftServer server) {
        ServerLevel level = ground(server, Blocks.GRASS_BLOCK);
        BerryBushBlockEntity bush = place(level, POS, BushPart.MIDDLE, 1);
        bush.setGrowth(200);
        List<ItemStack> drops = Block.getDrops(level.getBlockState(POS), level, POS, bush);
        assertEquals(1, drops.size());
        assertTrue(ItemStack.matches(GTBushes.bushWith(BERRY), drops.getFirst()));

        BlockEntity loaded = BlockEntity.loadStatic(POS, level.getBlockState(POS), bush.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        assertEquals(BERRY, ((BerryBushBlockEntity) loaded).berry());
        assertEquals(200, ((BerryBushBlockEntity) loaded).growth());

        level.setBlockAndUpdate(POS, Blocks.AIR.defaultBlockState());
        assertTrue(put(level, TestPlayers.holding(level, drops.getFirst()), POS.below(), Direction.UP));
        assertEquals(BERRY, bush(level, POS).berry());
        assertEquals(0, level.getBlockState(POS).getValue(BerryBushBlock.STAGE));
    }

    @Test
    void anEmptyBushLearnsFromABerry(MinecraftServer server) {
        ServerLevel level = ground(server, Blocks.GRASS_BLOCK);
        level.setBlockAndUpdate(POS, GTBushes.BUSH.get().defaultBlockState());
        assertNull(bush(level, POS).berry());
        ServerPlayer player = TestPlayers.holding(level, new ItemStack(BERRY, 5));
        click(level, player);
        assertEquals(BERRY, bush(level, POS).berry());
        assertEquals(5, player.getMainHandItem().getCount());

        List<String> messages = new ArrayList<>();
        ItemStack glass = GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Steel", "Steel"));
        glass.onItemUseFirst(new UseOnContext(TestPlayers.holding(level, glass, messages::add), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(POS), Direction.UP, POS, false)));
        assertEquals(1, messages.size());
    }

    @Test
    void looksLikeItsBerries() {
        assertEquals(0xEEEEEE, Berry.of(BERRY).ripe());
        assertEquals(Berry.of(BERRY).ripe(), Berry.of(Items.APPLE).ripe());
        assertTrue(Berry.wild().stream().anyMatch(berry -> berry.item() == BERRY));
        // A berry of a material has the colour of that.
        ItemStack redstone = MaterialItemLookup.stack("plantGtBerry", MaterialCatalog.get().material("Redstone"), 1);
        if (!redstone.isEmpty()) assertEquals(0x009000, Berry.of(redstone.getItem()).bush());
    }

    @Test
    void anythingGrowsOnThePlantPot(MinecraftServer server) {
        ServerLevel level = ground(server, GTBushes.PLANT_POT.get());
        for (Block plant : List.of(Blocks.WHEAT, Blocks.CACTUS, Blocks.SUGAR_CANE, Blocks.OAK_SAPLING, Blocks.DANDELION, Blocks.NETHER_WART,
                Blocks.DEAD_BUSH, Blocks.RED_MUSHROOM, Blocks.CRIMSON_FUNGUS)) {
            BlockState state = plant.defaultBlockState();
            assertTrue(state.canSurvive(level, POS), plant.toString());
        }
    }
}
