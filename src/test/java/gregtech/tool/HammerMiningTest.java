package gregtech.tool;

import gregtech.ServerWorldExtension;
import gregtech.TestPlayers;
import gregtech.block.OreBlockTypes;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mines real ore blocks with the hammer, which needs both systems to agree with each other. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class HammerMiningTest {
    private static final BlockPos POS = new BlockPos(8, 100, 8);

    @Test
    void miningCopperOreGivesCrushedCopper(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setBlockAndUpdate(POS, stoneOre("Copper"));
        ServerPlayer player = TestPlayers.holding(level, hammer("Bronze"));
        player.gameMode.destroyBlock(POS);

        List<ItemStack> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(2)).stream()
                .map(ItemEntity::getItem).toList();
        assertEquals(1, drops.size());
        ItemStack crushed = MaterialItemLookup.stack("crushed", MaterialCatalog.get().material("Copper"), 1);
        assertTrue(ItemStack.matches(crushed, drops.getFirst()), drops.toString());
    }

    @Test
    void smashesBlocksInsteadOfHarvestingThem(MinecraftServer server) {
        ServerLevel level = server.overworld();
        assertSmashed(level, Blocks.STONE.defaultBlockState(), new ItemStack(Items.COBBLESTONE));
        assertSmashed(level, Blocks.COBBLESTONE.defaultBlockState(), new ItemStack(Items.GRAVEL));
        assertSmashed(level, Blocks.NETHERRACK.defaultBlockState(), stack("rockGt", "Netherrack", 4));
        // Neither of these drops anything by itself.
        assertSmashed(level, Blocks.GLASS.defaultBlockState(), stack("dust", "Glass", 9));
        assertSmashed(level, Blocks.ICE.defaultBlockState(), stack("dust", "Ice", 1));
        // Only their recipes make these two a job for a hammer.
        assertSmashed(level, Blocks.GLOWSTONE.defaultBlockState(), new ItemStack(Items.GLOWSTONE_DUST, 4));
        assertSmashed(level, Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), new ItemStack(Items.RED_MUSHROOM));
    }

    @Test
    void doubleSlabsCountAsFullBlocks(MinecraftServer server) {
        BlockState slab = Blocks.BRICK_SLAB.defaultBlockState();
        BlockState doubleSlab = slab.setValue(SlabBlock.TYPE, SlabType.DOUBLE);
        assertSmashed(server.overworld(), slab, new ItemStack(Items.BRICK));
        assertSmashed(server.overworld(), doubleSlab, new ItemStack(Items.BRICK, 3));
    }

    /** Smashing a block is one conversion, however much comes out. */
    private static void assertSmashed(ServerLevel level, BlockState state, ItemStack expected) {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(2)).forEach(ItemEntity::discard);
        level.setBlockAndUpdate(POS, state);
        ServerPlayer player = TestPlayers.holding(level, hammer("Bronze"));
        player.gameMode.destroyBlock(POS);
        List<ItemStack> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(2)).stream()
                .map(ItemEntity::getItem).toList();
        assertEquals(1, drops.size(), state.toString());
        assertTrue(ItemStack.matches(expected, drops.getFirst()), state + " gave " + drops);
        long miningWear = (long) Math.ceil(25.0 * state.getDestroySpeed(level, POS));
        assertEquals(miningWear + 50, ToolWear.current(player.getMainHandItem()));
        level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(2)).forEach(ItemEntity::discard);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    @Test
    void oresAboveNetheriteNeedABetterHammer(MinecraftServer server) {
        BlockState adamantium = stoneOre("Adamantium");
        assertFalse(hammer("Bronze").isCorrectToolForDrops(adamantium));
        assertFalse(hammer("Netherite").isCorrectToolForDrops(adamantium));
        assertTrue(hammer("Adamantium").isCorrectToolForDrops(adamantium));
    }

    private static BlockState stoneOre(String material) {
        return GTOreBlocks.all().get(OreBlockTypes.all().getFirst())
                .get(MaterialCatalog.get().material(material)).get().defaultBlockState();
    }

    private static ItemStack hammer(String head) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return GTTools.HARD_HAMMER.get().create(new ToolMaterials(catalog.material(head), catalog.material("Wood")));
    }
}
