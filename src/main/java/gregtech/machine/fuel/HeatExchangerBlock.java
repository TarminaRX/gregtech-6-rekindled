package gregtech.machine.fuel;

import gregtech.energy.EnergyType;
import gregtech.machine.HeatDamage;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.registry.GTBurners;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Takes the heat out of hot fluids. Its outlet can be on any side but the top, which is hot. */
public final class HeatExchangerBlock extends MachineBlock implements ToolTarget {
    public static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;
    public static final BooleanProperty ACTIVE = FuelConverterBlockEntity.ACTIVE;

    public HeatExchangerBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    /** A new one of this kind, without any fluid. */
    public HeatExchangerProcess<Fluid> createProcess() {
        var parameters = definition().parameters();
        return new HeatExchangerProcess<>(parameters.getLong("gt.output"), parameters.getInt("gt.eff"), Fuels.HOT);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = facingTowardsPlayer(context);
        return defaultBlockState().setValue(FACING, side == Direction.UP ? context.getHorizontalDirection().getOpposite() : side);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeatExchangerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTBurners.HEAT_EXCHANGER_ENTITY.get(),
                (tickLevel, pos, tickState, exchanger) -> exchanger.tick());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BurningBoxBlock.COLLISION_SHAPE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && state.getValue(ACTIVE)) {
            HeatDamage.apply(entity, Math.min(10, definition().parameters().getLong("gt.output") / 10F));
        }
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return tool == ToolTypes.MAGNIFYING_GLASS && context.getLevel().getBlockEntity(context.getClickedPos())
                instanceof HeatExchangerBlockEntity exchanger ? exchanger.inspect(context) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FuelTooltips.addConverter(createProcess(), Fuels.HOT, EnergyType.HEAT, lines);
    }
}
