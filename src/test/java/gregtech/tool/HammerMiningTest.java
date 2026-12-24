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
import net.minecraft.world.level.block.state.BlockState;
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
