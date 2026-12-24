package gregtech.machine.electric;

import gregtech.energy.ElectricPort;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.RotationConverterBlock;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Makes a little electricity under the open sky. It leaves where the panel was attached, but never on top. */
public final class SolarPanelBlock extends MachineBlock implements ElectricPort {
    public static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;
    public static final BooleanProperty ACTIVE = RotationConverterBlock.ACTIVE;

    public SolarPanelBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(ACTIVE, false));
    }

    /** What it gives in bright daylight, in EU per tick. */
    long output() {
        return definition().parameters().getLong("gt.output");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction attachedTo = context.getClickedFace().getOpposite();
        return defaultBlockState().setValue(FACING, attachedTo == Direction.UP ? Direction.DOWN : attachedTo);
    }

    @Override
    public boolean hasTerminal(BlockState state, Direction side) {
        return side == state.getValue(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTElectric.SOLAR_PANEL_ENTITY.get(),
                (tickLevel, pos, tickState, panel) -> panel.tick());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, movedByPiston);
        if (level.getBlockEntity(pos) instanceof SolarPanelBlockEntity panel) panel.lookUp();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ElectricTooltips.addSolarPanel(output(), lines);
    }
}
