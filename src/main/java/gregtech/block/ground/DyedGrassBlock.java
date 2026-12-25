package gregtech.block.ground;

import gregtech.fluid.world.WaterlikeBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DeadBushBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;

import java.util.List;

/** Grass that has one colour everywhere and stays as it is. Withered patches of it show where a spring is. */
public final class DyedGrassBlock extends Block {
    public static final String TOOLTIP = "block.gregtech.dyed_grass.tooltip";

    public DyedGrassBlock(Properties properties) {
        super(properties);
    }

    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction side, BlockState plant) {
        if (side != Direction.UP) return TriState.DEFAULT;
        Block block = plant.getBlock();
        if (block instanceof SugarCaneBlock) return touchesWater(level, pos) ? TriState.TRUE : TriState.FALSE;
        boolean growsElsewhere = block instanceof CropBlock || block instanceof StemBlock || block instanceof NetherWartBlock
                || block instanceof WaterlilyBlock || block instanceof DeadBushBlock;
        return block instanceof BushBlock && !growsElsewhere ? TriState.TRUE : TriState.DEFAULT;
    }

    private static boolean touchesWater(BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) if (WaterlikeBlock.isAnyWater(level.getBlockState(pos.relative(side)))) return true;
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(TOOLTIP).withStyle(ChatFormatting.AQUA));
    }
}
