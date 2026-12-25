package gregtech.recipe;

import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Map;
import java.util.Optional;

/**
 * Which block a visual scanner sees in an item. The original has a list for items that only stand for a block. Most of them
 * are block items today. The others are in here.
 *
 * <p>The list there also has grown plants, but the original takes the damage value of the item instead, so all plants are
 * freshly planted ones.
 */
final class ScannedBlocks {
    private static final Map<Item, BlockState> SPECIAL = Map.ofEntries(
            Map.entry(Items.FLINT_AND_STEEL, Blocks.FIRE.defaultBlockState()),
            Map.entry(Items.SNOWBALL, Blocks.SNOW_BLOCK.defaultBlockState()),
            Map.entry(Items.WHEAT, Blocks.WHEAT.defaultBlockState()),
            Map.entry(Items.POISONOUS_POTATO, Blocks.POTATOES.defaultBlockState()),
            Map.entry(Items.MELON_SLICE, Blocks.MELON_STEM.defaultBlockState()),
            // Its damage value was 3, which is a direction for the block.
            Map.entry(Items.COCOA_BEANS, Blocks.COCOA.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST)),
            Map.entry(Items.STRING, Blocks.COBWEB.defaultBlockState()),
            Map.entry(Items.COMPARATOR, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.POWERED, true)),
            Map.entry(Items.REPEATER, Blocks.REPEATER.defaultBlockState().setValue(BlockStateProperties.POWERED, true)),
            Map.entry(Items.ENDER_PEARL, Blocks.NETHER_PORTAL.defaultBlockState()),
            Map.entry(Items.ENDER_EYE, Blocks.END_PORTAL_FRAME.defaultBlockState()),
            Map.entry(Items.WATER_BUCKET, Blocks.WATER.defaultBlockState()),
            Map.entry(Items.LAVA_BUCKET, Blocks.LAVA.defaultBlockState()));

    private ScannedBlocks() {}

    static Optional<BlockState> of(ItemStack stack) {
        BlockState special = SPECIAL.get(stack.getItem());
        if (special != null) return Optional.of(special);
        if (!(stack.getItem() instanceof BlockItem item) || wasNoBlock(item.getBlock())) return Optional.empty();
        return Optional.of(item.getBlock().defaultBlockState());
    }

    /** The original cannot scan these. */
    private static boolean wasNoBlock(Block block) {
        return block instanceof RedStoneWireBlock || block instanceof SignBlock || block instanceof AbstractSkullBlock || block instanceof CakeBlock;
    }
}
