package gregtech.block;

import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.registry.GTOreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ores in bedrock are as hard as bedrock itself, whatever they consist of. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class BedrockOreBlocksTest {
    @Test
    void nothingBreaksThem(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (OreKind kind : List.of(OreKind.NORMAL, OreKind.SMALL)) {
            var blocks = GTOreBlocks.all().get(OreBlockTypes.get("bedrock", kind));
            assertEquals(618, blocks.size());
            blocks.forEach((material, block) -> {
                BlockState state = block.get().defaultBlockState();
                assertEquals(-1, state.getDestroySpeed(level, BlockPos.ZERO));
                assertEquals(3_600_000, OreBlockTypes.get("bedrock", kind).explosionResistance(material));
                assertTrue(state.is(BlockTags.DRAGON_IMMUNE) && state.is(BlockTags.WITHER_IMMUNE), material.name());
                assertFalse(state.is(Tags.Blocks.ORES) || new ItemStack(block).is(Tags.Items.ORES), material.name());
                assertEquals(List.of(), Block.getDrops(state, level, BlockPos.ZERO, null, null, new ItemStack(Items.NETHERITE_PICKAXE)));
            });
        }
    }
}
