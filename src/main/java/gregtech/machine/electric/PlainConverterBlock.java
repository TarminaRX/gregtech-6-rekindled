package gregtech.machine.electric;

import gregtech.machine.HeatDamage;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.RecentActivity;
import gregtech.machine.rotation.RotationConverterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;

/** A dynamo, heater, cooler, magnet or laser. They only show whether they are running. */
public final class PlainConverterBlock extends ElectricConverterBlock {
    public static final BooleanProperty ACTIVE = RotationConverterBlock.ACTIVE;

    private static final float WORST_BURN = 10;
    private static final float BURN_PER_HEAT = 0.1F;
    /** How far creatures can reach into the front of a heater, in sixteenths of a block. */
    private static final int TOUCHING_DEPTH = 2;
    private static final VoxelShape[] HEATER_SHAPES = Arrays.stream(Direction.values()).map(PlainConverterBlock::heater).toArray(VoxelShape[]::new);

    /** What touching it does, if it is a heater. */
    private final float burn;

    public PlainConverterBlock(ConverterKind kind, MachineDefinition definition) {
        super(kind, definition);
        burn = Math.min(WORST_BURN, definition.parameters().getLong("gt.output") * BURN_PER_HEAT);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    BlockState show(BlockState state, RecentActivity activity, ElectricConverterBlockEntity converter) {
        return state.setValue(ACTIVE, activity.isSometimesActive());
    }

    @Override
    boolean looksActive(BlockState state) {
        return state.getValue(ACTIVE);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return kind() == ConverterKind.HEATER ? HEATER_SHAPES[state.getValue(FACING).ordinal()] : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (kind() == ConverterKind.HEATER && !level.isClientSide && state.getValue(ACTIVE)) HeatDamage.apply(entity, burn);
    }

    private static VoxelShape heater(Direction facing) {
        int[] from = {0, 0, 0};
        int[] to = {16, 16, 16};
        int axis = facing.getAxis().ordinal();
        if (facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE) from[axis] = TOUCHING_DEPTH;
        else to[axis] -= TOUCHING_DEPTH;
        return box(from[0], from[1], from[2], to[0], to[1], to[2]);
    }
}
