package gregtech.wire.redstone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Shines while it has a signal. One of lumium lights up its surroundings as brightly as the signal is strong. */
public final class BareRedstoneWireBlock extends RedstoneWireBlock {
    public static final IntegerProperty POWER = BlockStateProperties.POWER;

    public BareRedstoneWireBlock(RedstoneWireType type) {
        super(type, Properties.of().lightLevel(state -> type.glows() ? state.getValue(POWER) : 0));
        registerDefaultState(defaultBlockState().setValue(POWER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWER);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return type().glows() ? 0 : super.getLightBlock(state, level, pos);
    }
}
