package gregtech.block.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A log without its bark. */
public class TreeBeamBlock extends RotatedPillarBlock {
    /** Looks the same from all sides, because it was a log with bark all around. */
    public static final BooleanProperty SEAMLESS = BooleanProperty.create("seamless");

    private final boolean isFireproof;

    public TreeBeamBlock(boolean isFireproof) {
        super(WoodProperties.of(TreeLogBlock.HARDNESS / 2, TreeLogBlock.RESISTANCE, isFireproof));
        this.isFireproof = isFireproof;
        registerDefaultState(defaultBlockState().setValue(SEAMLESS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SEAMLESS);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : TreeLogBlock.FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : TreeLogBlock.FIRE_SPREAD_SPEED;
    }
}
