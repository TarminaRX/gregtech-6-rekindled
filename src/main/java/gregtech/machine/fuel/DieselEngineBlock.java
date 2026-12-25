package gregtech.machine.fuel;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.ConverterBlock;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTBurners;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Burns diesel, petrol, alcohol and the like, and turns what is in front of it. */
public final class DieselEngineBlock extends ConverterBlock {
    public static final BooleanProperty ACTIVE = FuelConverterBlockEntity.ACTIVE;
    private static final float VOLUME = 0.5F;

    public DieselEngineBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    /** A new one of this kind, without any fuel. */
    public DieselEngineProcess<Fluid> createProcess() {
        var parameters = definition().parameters();
        return new DieselEngineProcess<>(parameters.getLong("gt.output"), parameters.getInt("gt.eff"), Fuels.ENGINE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public boolean hasShaft(BlockState state, Direction side) {
        return side == state.getValue(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DieselEngineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTBurners.DIESEL_ENGINE_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, engine) -> {
                    if (tickState.getValue(ACTIVE)) RotatingBlockEntity.rattle(tickLevel, pos, VOLUME);
                }
                : (tickLevel, pos, tickState, engine) -> engine.tick());
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return tool == ToolTypes.MAGNIFYING_GLASS && context.getLevel().getBlockEntity(context.getClickedPos())
                instanceof DieselEngineBlockEntity engine ? engine.inspect(context) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FuelTooltips.addConverter(createProcess(), Fuels.ENGINE, EnergyType.ROTATION, lines);
    }
}
