package gregtech.machine.rotation;

import gregtech.machine.MachineDefinition;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A block that is driven by an axle and drives something else with it. */
public abstract class RotationConverterBlock extends ConverterBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    protected RotationConverterBlock(MachineDefinition definition) {
        super(definition);
        if (!definition.parameters().getBoolean("gt.wasteenergy")) {
            throw new IllegalStateException(definition.displayName() + " saves its energy, which only electric ones do");
        }
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    /** A new one of this kind, without any energy. */
    public final ConverterProcess createProcess() {
        var parameters = definition().parameters();
        long packets = parameters.contains("gt.multiplier") ? parameters.getLong("gt.multiplier") : 1;
        return new ConverterProcess(parameters.getLong("gt.input"), parameters.getLong("gt.output"), packets);
    }

    protected abstract BlockEntityType<? extends RotationConverterBlockEntity> entityType();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public final <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, entityType(), level.isClientSide
                ? (tickLevel, pos, tickState, converter) -> {
                    if (tickState.getValue(ACTIVE)) RotatingBlockEntity.rattle(tickLevel, pos, RotatingBlockEntity.MACHINE_VOLUME);
                }
                : (tickLevel, pos, tickState, converter) -> converter.tick());
    }
}
