package gregtech.machine.pipeline;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * What a long distance pipeline is built of. It does nothing but connect two {@link PipelineEndBlock}s, over any distance and
 * without any loss of time.
 */
public final class PipelineBlock extends Block {
    private static final float HARDNESS_OF_IRON_BLOCK = 5;
    private static final float RESISTANCE = 20;

    private final long maxTemperature;

    /** @param maxTemperature of fluids in Kelvin, or 0 if it is for items */
    public PipelineBlock(long maxTemperature) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK)
                .strength(HARDNESS_OF_IRON_BLOCK, RESISTANCE).requiresCorrectToolForDrops());
        this.maxTemperature = maxTemperature;
    }

    public long maxTemperature() {
        return maxTemperature;
    }

    public boolean isForItems() {
        return maxTemperature == 0;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) LoadedEnds.onPipelineChanged(serverLevel, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) LoadedEnds.onPipelineChanged(serverLevel, pos);
    }
}
