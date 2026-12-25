package gregtech.block.tree;

import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/** A log, with bark at its ends as well or not. Axes, saws and knives peel it, which leaves a beam and the bark. A drill makes a {@link TreeHole}. */
public final class TreeLogBlock extends RotatedPillarBlock implements ToolTarget {
    static final float HARDNESS = 2;
    static final float RESISTANCE = 2;
    static final int FLAMMABILITY = 5;
    static final int FIRE_SPREAD_SPEED = 5;
    private static final long PEELING_WITH_AXE = 500;
    private static final long PEELING = 1000;
    private static final long DRILLING = 1000;

    private final TreeType type;
    private final boolean hasBarkAllAround;
    private final boolean isFireproof;

    public TreeLogBlock(TreeType type, boolean hasBarkAllAround, boolean isFireproof) {
        super(WoodProperties.of(HARDNESS, RESISTANCE, isFireproof));
        this.type = type;
        this.hasBarkAllAround = hasBarkAllAround;
        this.isFireproof = isFireproof;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.HAND_DRILL) return drill(context);
        if (!Peeling.isBlade(tool)) return 0;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        // Whatever kept it from burning was in the bark.
        BlockState beam = GTTrees.get(type).beam().get().defaultBlockState()
                .setValue(AXIS, level.getBlockState(pos).getValue(AXIS)).setValue(TreeBeamBlock.SEAMLESS, hasBarkAllAround);
        level.setBlock(pos, beam, Block.UPDATE_ALL);
        Peeling.give(context, type == TreeTypes.CINNAMON ? GTWoods.CINNAMON_BARK.toStack() : Peeling.dust("Bark"));
        return tool == ToolTypes.AXE ? PEELING_WITH_AXE : PEELING;
    }

    /** Only an ordinary log that stands upright can be tapped, and only from the side. */
    private long drill(UseOnContext context) {
        Direction side = context.getClickedFace();
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        Optional<TreeHole> hole = TreeHole.drilledInto(type);
        if (hole.isEmpty() || isFireproof || hasBarkAllAround || side.getAxis().isVertical() || state.getValue(AXIS) != Direction.Axis.Y) return 0;
        context.getLevel().setBlock(context.getClickedPos(),
                GTTrees.holeOf(hole.get()).get().defaultBlockState().setValue(ResinHoleBlock.FACING, side), Block.UPDATE_ALL);
        return DRILLING;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // Seen from the log, the leaves are above it. They do not care about fireproof ones.
        if (!isFireproof && !newState.is(this)) LeavesDecay.startAround(level, pos, type.leavesRangeSide(), 0, type.leavesRangeDown());
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : FIRE_SPREAD_SPEED;
    }
}
