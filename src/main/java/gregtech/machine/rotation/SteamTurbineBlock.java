package gregtech.machine.rotation;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTRotation;
import gregtech.tool.Hammerable;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.List;

/** Takes in steam from behind and turns whatever is in front of it. */
public final class SteamTurbineBlock extends ConverterBlock {
    public static final EnumProperty<TurbineMotion> MOTION = EnumProperty.create("motion", TurbineMotion.class);

    public SteamTurbineBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(MOTION, TurbineMotion.STILL));
    }

    /** A new turbine of this kind, still and empty. */
    public SteamTurbineProcess createProcess() {
        var parameters = definition().parameters();
        return new SteamTurbineProcess(parameters.getLong("gt.input"), parameters.getLong("gt.output"));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOTION);
    }

    @Override
    public boolean hasShaft(BlockState state, Direction side) {
        return side == state.getValue(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamTurbineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTRotation.STEAM_TURBINE_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, turbine) -> {
                    if (tickState.getValue(MOTION) != TurbineMotion.STILL) {
                        RotatingBlockEntity.rattle(tickLevel, pos, RotatingBlockEntity.MACHINE_VOLUME);
                    }
                }
                : (tickLevel, pos, tickState, turbine) -> turbine.tick());
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof SteamTurbineBlockEntity turbine)) return 0;
        if (tool == ToolTypes.MONKEY_WRENCH) turbine.changeDirection();
        else if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        ToolTarget.tell(context, turbine.process().isCounterclockwise() ? "rotation.counterclockwise" : "rotation.clockwise");
        return tool == ToolTypes.MONKEY_WRENCH ? Hammerable.NORMAL_EFFORT : LOOKING;
    }

    /** Whoever stands on a rotor that points up is turned with it. Clients do this for themselves. */
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (state.getValue(FACING) == Direction.UP) state.getValue(MOTION).turn(entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        RotationTooltips.addTurbine(createProcess(), lines);
    }
}
