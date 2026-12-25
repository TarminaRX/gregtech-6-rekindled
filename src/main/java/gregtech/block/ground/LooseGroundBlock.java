package gregtech.block.ground;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Ground that falls like sand, such as black sand. */
public class LooseGroundBlock extends FallingBlock {
    public LooseGroundBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends LooseGroundBlock> codec() {
        return simpleCodec(LooseGroundBlock::new);
    }

    @Override
    public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getMapColor(level, pos).col;
    }
}
