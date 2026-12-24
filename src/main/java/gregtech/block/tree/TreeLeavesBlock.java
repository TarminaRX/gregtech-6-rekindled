package gregtech.block.tree;

import gregtech.registry.GTTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Leaves that only stay near a log of their own tree, unless a player has placed them.
 *
 * <p>The distance of vanilla means nothing here, see {@link LeavesDecay}.
 */
public final class TreeLeavesBlock extends LeavesBlock {
    private static final int FLAMMABILITY = 30;
    private static final int FIRE_SPREAD_SPEED = 60;

    private final TreeType type;

    public TreeLeavesBlock(TreeType type) {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .strength(0.2F)
                .sound(SoundType.GRASS)
                .noOcclusion()
                .isValidSpawn((state, level, pos, entity) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .ignitedByLava()
                .pushReaction(PushReaction.DESTROY));
        this.type = type;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return false;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {}

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PERSISTENT) || hasLog(level, pos)) return;
        dropResources(state, level, pos);
        level.removeBlock(pos, false);
    }

    private boolean hasLog(Level level, BlockPos pos) {
        int side = type.leavesRangeSide();
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-side, -type.leavesRangeDown(), -side), pos.offset(side, 0, side))) {
            if (GTTrees.get(type).isTrunk(level.getBlockState(near))) return true;
        }
        return false;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) LeavesDecay.startAround(level, pos, type.leavesRangeSide(), type.leavesRangeDown(), 0);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean inWater = context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER;
        return defaultBlockState().setValue(PERSISTENT, true).setValue(WATERLOGGED, inWater);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FIRE_SPREAD_SPEED;
    }
}
